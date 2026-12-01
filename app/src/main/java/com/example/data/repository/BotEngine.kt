package com.example.data.repository

import android.annotation.SuppressLint
import android.content.Context
import com.example.data.model.AiMessage
import com.example.data.model.BotContactState
import com.example.data.model.BotLogEntry
import com.example.data.model.BotMemoryItem
import com.example.data.model.BotProfile
import com.example.util.DailyFocus
import com.example.util.PhoneNumbers

/**
 * The Auto-Reply Bot engine (v1.23.0, workflows split in v1.23.2): pure menu
 * logic plus Gemini calls.
 *
 * One entry point, [processIncoming], serves both channels — the SMS receiver
 * and the WhatsApp notification handler — but the workflows are strictly
 * separate: SMS runs the Study menu (Notes/Quiz/Question/Fun/Bhai se baat)
 * for Pushpendra, while WhatsApp is a free conversational personal auto-reply
 * that never sees a menu. Replies come back already chunked ([chunkSms]) for
 * SMS and split into separate chat messages ([splitForChat]) for WhatsApp.
 *
 * Nothing here touches the UI, the network directly (only [AiClient]), or any
 * new dependency. All state goes through [LauncherPreferences].
 */
object BotEngine {

    /** One SMS part holds at most this many characters. */
    private const val MAX_CHUNK = 300

    /** A reply is never sent as more than this many parts. */
    private const val MAX_CHUNKS = 3

    /** One WhatsApp chat message holds at most this many characters. */
    private const val MAX_CHAT_CHUNK = 900

    /** A WhatsApp reply is never sent as more than this many messages. */
    private const val MAX_CHAT_CHUNKS = 4

    /** Marker stored as [BotContactState.lastBody] once the daily-limit reply went out. */
    private const val LIMIT_SENTINEL = "__limit__"

    private const val MAIN_MENU_TEXT =
        "Namaste! Kis me madad chahiye? 1.Notes 2.Quiz 3.Question 4.Fun 5.Bhai se baat (Menu: 0, Peeche: 9)"

    private const val LIMIT_TEXT = "Aaj ki limit poori ho gayi."
    private const val STOP_TEXT = "Bot band kar diya. START bhejkar dobara chalu karo."
    private const val BHAI_TEXT = "Bhai ko bata diya hai, thodi der me baat karenge. Menu ke liye 0 bhejo."
    /** WhatsApp only: sent once per conversation, before the first answer. */
    private const val WHATSAPP_INTRO_TEXT =
        "Namaste! Main Somdatt ka auto-bot hun, Somdatt abhi vyast hain — aapka message mil gaya hai."

    /** WhatsApp only: the START-resume reply — conversational, never a menu. */
    private const val WHATSAPP_RESUME_TEXT =
        "Namaste! Main wapas aa gaya — Somdatt abhi vyast hain, aapka message un tak pahuncha dunga."
    private const val NO_KEY_TEXT = "Gemini key nahi hai — Settings > Auto-Reply Bot me key dalo."
    private const val GEMINI_FAIL_TEXT = "Abhi jawab nahi mil paya, thodi der me dobara bhejo."

    data class Outcome(
        val replies: List<String>,
        val bhaiSeBaat: Boolean = false,
        val ignored: String? = null
    )

    // ------------------------------------------------------------- chunking

    /**
     * Splits [text] into at most [MAX_CHUNKS] parts of at most [MAX_CHUNK]
     * characters, cutting at a sentence end or a space where one fits. Anything
     * past the third part is dropped with an ellipsis.
     */
    fun chunkSms(text: String): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return emptyList()
        if (clean.length <= MAX_CHUNK) return listOf(clean)
        val suffix = "…"
        val chunks = mutableListOf<String>()
        var rest = clean
        while (rest.length > MAX_CHUNK && chunks.size < MAX_CHUNKS - 1) {
            val window = rest.substring(0, MAX_CHUNK)
            val cut = sentenceCut(window, MAX_CHUNK)
            chunks.add(rest.substring(0, cut).trim())
            rest = rest.substring(cut).trim()
        }
        if (rest.length > MAX_CHUNK) {
            val keep = (MAX_CHUNK - suffix.length).coerceAtLeast(0)
            chunks.add(rest.substring(0, keep).trim() + suffix)
        } else if (rest.isNotEmpty()) {
            chunks.add(rest)
        }
        return chunks
    }

    /**
     * Splits [text] into at most [MAX_CHAT_CHUNKS] WhatsApp messages of at
     * most [MAX_CHAT_CHUNK] characters, cutting at a sentence end where one
     * fits, so each message is a complete sentence/point group — never cut
     * mid-sentence when a sentence end is available. Anything past the last
     * message is dropped with an ellipsis. WhatsApp path only; SMS keeps
     * [chunkSms].
     */
    fun splitForChat(text: String): List<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return emptyList()
        if (clean.length <= MAX_CHAT_CHUNK) return listOf(clean)
        val parts = mutableListOf<String>()
        var rest = clean
        while (rest.length > MAX_CHAT_CHUNK && parts.size < MAX_CHAT_CHUNKS - 1) {
            val window = rest.substring(0, MAX_CHAT_CHUNK)
            val cut = sentenceCut(window, MAX_CHAT_CHUNK)
            parts.add(rest.substring(0, cut).trim())
            rest = rest.substring(cut).trim()
        }
        if (rest.length > MAX_CHAT_CHUNK) {
            val cut = sentenceCut(rest.substring(0, MAX_CHAT_CHUNK), MAX_CHAT_CHUNK)
            parts.add(rest.substring(0, cut).trim() + "…")
        } else if (rest.isNotEmpty()) {
            parts.add(rest)
        }
        return parts
    }

    /**
     * Where to cut [window] (at most [max] chars): a sentence end (". ", "। ",
     * "! ", "? " or a newline) past the halfway mark wins; else the last
     * space past halfway; else the hard limit. Returns an index in 1..[max].
     */
    private fun sentenceCut(window: String, max: Int): Int {
        val sentenceEnd = maxOf(
            window.lastIndexOf(". "),
            window.lastIndexOf("। "),
            window.lastIndexOf("! "),
            window.lastIndexOf("? "),
            window.lastIndexOf("\n")
        )
        return when {
            sentenceEnd > max / 2 -> sentenceEnd + 1
            else -> {
                val space = window.lastIndexOf(' ')
                if (space > max / 2) space else max
            }
        }
    }

    // ------------------------------------------------------------- entry point

    /**
     * Handles one incoming message for [profileId] ("sms" or "whatsapp").
     * [senderKey] is the sender's phone number (SMS) or display name (WhatsApp);
     * it is also the key the per-contact state is stored under.
     */
    @SuppressLint("UnusedParameter")
    suspend fun processIncoming(
        prefs: LauncherPreferences,
        context: Context,
        profileId: String,
        senderKey: String,
        body: String
    ): Outcome {
        val profile = prefs.botProfile(profileId)
        if (!profile.enabled) return Outcome(emptyList(), ignored = "off")
        val sender = senderKey.trim()
        if (sender.isEmpty() || body.isBlank()) return Outcome(emptyList(), ignored = "empty")

        // Whitelist: only listed contacts get a reply. An empty contacts list
        // means nobody is whitelisted yet (fail closed — add contacts first).
        if (!isWhitelisted(profile, sender)) {
            return Outcome(emptyList(), ignored = "not whitelisted")
        }

        val trimmed = body.trim()
        val upper = trimmed.uppercase()

        // Paused (STOP / "Bhai se baat"): only START resumes the bot.
        // WhatsApp resumes conversationally — it never gets the study menu.
        if (isPaused(profile, sender)) {
            if (upper == "START") {
                prefs.setBotPaused(profileId, sender, false)
                var state = prefs.botState(profileId, sender)
                    ?: BotContactState(profileId = profileId, phone = sender)
                if (profileId == "whatsapp") {
                    state = state.copy(menu = "chat", seenFirst = true)
                    prefs.saveBotState(state)
                    log(prefs, profileId, sender, "out", WHATSAPP_RESUME_TEXT)
                    return Outcome(splitForChat(WHATSAPP_RESUME_TEXT))
                }
                state = state.copy(menu = "main", seenFirst = true)
                prefs.saveBotState(state)
                log(prefs, profileId, sender, "out", MAIN_MENU_TEXT)
                return Outcome(chunkSms(MAIN_MENU_TEXT))
            }
            return Outcome(emptyList(), ignored = "paused")
        }

        // STOP pauses the bot for this contact, from any menu.
        if (upper == "STOP") {
            prefs.setBotPaused(profileId, sender, true)
            log(prefs, profileId, sender, "out", STOP_TEXT)
            return Outcome(chunkSms(STOP_TEXT))
        }

        var state = prefs.botState(profileId, sender)
            ?: BotContactState(profileId = profileId, phone = sender)
        val now = System.currentTimeMillis()

        // Trigger gates (checked before the message counts against the limit).
        if (profile.trigger == "keyword" && state.menu == "main" && !state.seenFirst) {
            val keyword = profile.keyword.trim()
            if (keyword.isNotEmpty() && !trimmed.contains(keyword, ignoreCase = true)) {
                return Outcome(emptyList(), ignored = "no keyword")
            }
        }
        if (profile.trigger == "first" && state.seenFirst) {
            return Outcome(emptyList(), ignored = "first only")
        }

        // Daily limit: a new day resets the count; the limit reply goes out once.
        val today = DailyFocus.dayKey(now)
        if (state.dayKey != today) state = state.copy(dayKey = today, dayCount = 0)
        if (state.dayCount >= profile.dailyLimit) {
            if (state.lastBody == LIMIT_SENTINEL) {
                return Outcome(emptyList(), ignored = "limit")
            }
            state = state.copy(lastBody = LIMIT_SENTINEL, lastMillis = now)
            prefs.saveBotState(state)
            log(prefs, profileId, sender, "out", LIMIT_TEXT)
            return Outcome(chunkSms(LIMIT_TEXT))
        }

        // Duplicate / loop guard: the same body twice within 3 seconds.
        if (trimmed == state.lastBody && now - state.lastMillis < 3_000) {
            return Outcome(emptyList(), ignored = "duplicate")
        }

        // Whether this is the contact's first message (seenFirst is set true
        // just below, so remember it now): the first message gets the menu
        // (SMS) or the one-time intro (WhatsApp).
        val isFirst = !state.seenFirst
        state = state.copy(
            dayCount = state.dayCount + 1,
            lastBody = trimmed,
            lastMillis = now,
            seenFirst = true
        )
        log(prefs, profileId, sender, "in", trimmed)

        // Strict workflow split (v1.23.2): WhatsApp is a free conversation and
        // never reaches the study-menu dispatch; SMS runs the menu only.
        val digit = normaliseDigits(trimmed).toIntOrNull()
        val (replies, nextState, bhaiSeBaat) = if (profileId == "whatsapp") {
            processWhatsAppConversation(prefs, profile, state, trimmed, isFirst)
        } else {
            dispatch(prefs, profile, state, trimmed, digit, isFirst)
        }
        prefs.saveBotState(nextState)
        // SMS keeps 300-char chunks; WhatsApp replies are split into separate
        // ~900-char chat messages, never joined into one bubble.
        val chunked = if (profileId == "whatsapp") {
            replies.flatMap { splitForChat(it) }
        } else {
            replies.flatMap { chunkSms(it) }
        }
        chunked.forEach { log(prefs, profileId, sender, "out", it) }
        return Outcome(chunked, bhaiSeBaat = bhaiSeBaat)
    }

    // ------------------------------------------------------------- WhatsApp conversation

    /**
     * WhatsApp only (v1.23.2): a free personal conversation — no study menu,
     * no Notes/Quiz/Bhai se baat, no [MAIN_MENU_TEXT] ever. "0" and "MENU"
     * arrive here as plain text and are answered like any other message.
     * The short intro goes out once per conversation ([isFirst]); after that
     * Gemini answers in the sender's language from the profile's system
     * prompt, about-user and memory. Returns the replies as separate
     * messages (intro, then answer) — [processIncoming] splits the answer
     * further with [splitForChat].
     */
    private suspend fun processWhatsAppConversation(
        prefs: LauncherPreferences,
        profile: BotProfile,
        state: BotContactState,
        text: String,
        isFirst: Boolean
    ): Triple<List<String>, BotContactState, Boolean> {
        val memory = memorySummary(prefs, profile.id, state.phone)
        val answer = askGeminiChat(prefs, profile, text, memory)
        addMemoryIfNew(
            prefs, profile.id, state.phone,
            "${displayName(profile, state.phone)} se WhatsApp par baat: ${text.trim().take(60)}"
        )
        val replies = mutableListOf<String>()
        if (isFirst) replies.add(WHATSAPP_INTRO_TEXT)
        replies.add(answer)
        return Triple(replies, state.copy(menu = "chat"), false)
    }

    // ------------------------------------------------------------- menu dispatch

    /**
     * Runs one menu step (SMS only — WhatsApp never reaches this). Returns the
     * reply texts, the state to store, and whether this was a "Bhai se baat"
     * request (the caller notifies the user). [isFirst] is true for the
     * contact's first message, which gets the menu instead of a question
     * answer. Since v1.23.2 the conversation continues after Notes/Question/
     * Fun instead of resetting to the main menu.
     */
    private suspend fun dispatch(
        prefs: LauncherPreferences,
        profile: BotProfile,
        state: BotContactState,
        text: String,
        digit: Int?,
        isFirst: Boolean
    ): Triple<List<String>, BotContactState, Boolean> {
        val subjects = prefs.botMenu.value.subjects

        // "0" always returns to the main menu, from any menu.
        if (digit == 0) {
            return Triple(
                listOf(MAIN_MENU_TEXT),
                state.copy(menu = "main", subject = "", source = ""),
                false
            )
        }

        // "MENU" (any case) always shows the main menu, from any menu.
        if (text.trim().equals("MENU", ignoreCase = true)) {
            return Triple(
                listOf(MAIN_MENU_TEXT),
                state.copy(menu = "main", subject = "", source = ""),
                false
            )
        }

        // "9" goes back one level.
        if (digit == 9) {
            val back = backMenu(state.menu)
            val backState = state.copy(menu = back)
            return Triple(listOf(menuText(prefs, backState)), backState, false)
        }

        return when (state.menu) {
            "main" -> when (digit) {
                1 -> Triple(
                    listOf(subjectListText(subjects, "Kis vishay ke notes chahiye?")),
                    state.copy(menu = "notes_subject"),
                    false
                )
                2 -> Triple(
                    listOf(subjectListText(subjects, "Kis vishay ka quiz ho?")),
                    state.copy(menu = "quiz_subject"),
                    false
                )
                3 -> Triple(
                    listOf("Apna sawaal chhote me bhejo. (Menu: 0)"),
                    state.copy(menu = "question"),
                    false
                )
                4 -> Triple(
                    listOf("Kya chahiye? 1.Kahani 2.Joke 3.Paheli 4.Rochak Tathya"),
                    state.copy(menu = "fun"),
                    false
                )
                5 -> {
                    prefs.setBotPaused(profile.id, state.phone, true)
                    Triple(listOf(BHAI_TEXT), state.copy(menu = "main"), true)
                }
                else -> if (digit == null) {
                    // Free text on the main menu is a question, not a menu
                    // repeat (v1.23.2) — except the very first message, which
                    // gets the menu so the contact learns the options.
                    if (isFirst) {
                        Triple(listOf(MAIN_MENU_TEXT), state.copy(menu = "main"), false)
                    } else {
                        val memory = memorySummary(prefs, profile.id, state.phone)
                        val answer = askGemini(prefs, profile, "Sawaal: $text", memory)
                        addMemoryIfNew(
                            prefs, profile.id, state.phone,
                            "${displayName(profile, state.phone)} ne sawaal poochha: ${text.trim().take(60)}"
                        )
                        Triple(
                            listOf(answer, "Aur koi sawaal? Bhejo. (Menu: 0)"),
                            state.copy(menu = "question"),
                            false
                        )
                    }
                } else {
                    // A digit with no menu option (6, 7, 8, ...) — re-show the menu.
                    Triple(listOf(MAIN_MENU_TEXT), state.copy(menu = "main"), false)
                }
            }

            "notes_subject" -> {
                val subject = subjects.getOrNull((digit ?: 0) - 1)
                if (subject == null) {
                    Triple(listOf(subjectListText(subjects, "Kis vishay ke notes chahiye?")), state, false)
                } else {
                    val sources = subject.sources.mapIndexed { i, s -> "${i + 1}.$s" }.joinToString(" ")
                    Triple(
                        listOf("${subject.name} notes kahan se chahiye? $sources"),
                        state.copy(menu = "notes_source", subject = subject.name),
                        false
                    )
                }
            }

            "notes_source" -> {
                val subject = subjects.firstOrNull { it.name == state.subject }
                val source = subject?.sources?.getOrNull((digit ?: 0) - 1)
                if (source == null) {
                    val sources = subject?.sources
                        ?.mapIndexed { i, s -> "${i + 1}.$s" }?.joinToString(" ") ?: ""
                    Triple(
                        listOf("${state.subject} notes kahan se chahiye? $sources"),
                        state,
                        false
                    )
                } else {
                    Triple(
                        listOf("Topic ka naam bhejo, jaise 'Sangya' ya 'Paath 1'. (Menu: 0)"),
                        state.copy(menu = "notes_topic", source = source),
                        false
                    )
                }
            }

            "notes_topic" -> {
                val topic = text.trim()
                val memory = memorySummary(prefs, profile.id, state.phone)
                val notes = askGemini(
                    prefs, profile,
                    "Notes banao. Vishay: ${state.subject}, Source: ${state.source}, Topic: $topic.",
                    memory
                )
                addMemoryIfNew(
                    prefs, profile.id, state.phone,
                    "${displayName(profile, state.phone)} ne ${state.subject} notes: $topic padha"
                )
                // Stay in notes_topic with the same subject/source (v1.23.2):
                // the next message is another topic, not the main menu.
                Triple(
                    listOf(notes, "Aur koi topic? Topic ka naam bhejo."),
                    state.copy(menu = "notes_topic"),
                    false
                )
            }

            "quiz_subject" -> {
                val subject = subjects.getOrNull((digit ?: 0) - 1)
                if (subject == null) {
                    Triple(listOf(subjectListText(subjects, "Kis vishay ka quiz ho?")), state, false)
                } else {
                    val questions = quizQuestions(subject.name)
                    val first = questions[0]
                    Triple(
                        listOf(formatQuestion(subject.name, 0, questions.size, first)),
                        state.copy(
                            menu = "quiz_ask",
                            quizSubject = subject.name,
                            quizIndex = 0,
                            quizScore = 0,
                            quizAnswer = first.third,
                            quizAsked = true
                        ),
                        false
                    )
                }
            }

            "quiz_ask" -> answerQuiz(prefs, profile, state, digit)

            "question" -> {
                val memory = memorySummary(prefs, profile.id, state.phone)
                val answer = askGemini(prefs, profile, "Sawaal: $text", memory)
                addMemoryIfNew(
                    prefs, profile.id, state.phone,
                    "${displayName(profile, state.phone)} ne sawaal poochha: ${text.trim().take(60)}"
                )
                // Stay in question mode (v1.23.2): the next message is
                // another question, not the main menu.
                Triple(listOf(answer, "Aur koi sawaal? Bhejo."), state.copy(menu = "question"), false)
            }

            "fun" -> {
                val kind = when (digit) {
                    1 -> "Ek chhoti kahani sunao"
                    2 -> "Ek chhota saaf joke sunao"
                    3 -> "Ek chhoti paheli batao, jawab ke saath"
                    4 -> "Ek rochak tathya batao"
                    else -> null
                }
                if (kind == null) {
                    Triple(
                        listOf("Kya chahiye? 1.Kahani 2.Joke 3.Paheli 4.Rochak Tathya"),
                        state,
                        false
                    )
                } else {
                    val memory = memorySummary(prefs, profile.id, state.phone)
                    val reply = askGemini(prefs, profile, "$kind.", memory)
                    // Stay in fun mode (v1.23.2): the next message picks
                    // another one, not the main menu.
                    Triple(
                        listOf(reply, "Aur kya chahiye? 1.Kahani 2.Joke 3.Paheli 4.Rochak Tathya"),
                        state.copy(menu = "fun"),
                        false
                    )
                }
            }

            else -> Triple(listOf(MAIN_MENU_TEXT), state.copy(menu = "main"), false)
        }
    }

    /** Answers one quiz turn: feedback, then the next question or the score. */
    private fun answerQuiz(
        prefs: LauncherPreferences,
        profile: BotProfile,
        state: BotContactState,
        digit: Int?
    ): Triple<List<String>, BotContactState, Boolean> {
        val questions = quizQuestions(state.quizSubject)
        if (!state.quizAsked || state.quizSubject.isBlank() || questions.isEmpty()) {
            return Triple(
                listOf(subjectListText(prefs.botMenu.value.subjects, "Kis vishay ka quiz ho?")),
                state.copy(menu = "quiz_subject"),
                false
            )
        }
        val index = state.quizIndex.coerceIn(0, questions.lastIndex)
        if (digit == null || digit !in 1..4) {
            // Non-digit text (or an out-of-range digit): re-show the current
            // question with a hint, without resetting the quiz (v1.23.2).
            return Triple(
                listOf(formatQuestion(state.quizSubject, index, questions.size, questions[index]) + "\n1-4 me jawab bhejo."),
                state,
                false
            )
        }
        val question = questions[index]
        val correct = digit == question.third
        val score = state.quizScore + if (correct) 1 else 0
        val feedback = if (correct) {
            "Sahi jawab! Score: $score/${questions.size}."
        } else {
            "Galat. Sahi jawab: ${question.third}. ${question.second[question.third - 1]} Score: $score/${questions.size}."
        }
        return if (index + 1 < questions.size) {
            val next = questions[index + 1]
            Triple(
                listOf(feedback, formatQuestion(state.quizSubject, index + 1, questions.size, next)),
                state.copy(quizIndex = index + 1, quizScore = score, quizAnswer = next.third),
                false
            )
        } else {
            addMemoryIfNew(
                prefs, profile.id, state.phone,
                "${displayName(profile, state.phone)} ne Quiz ${state.quizSubject}: score $score/${questions.size} liya"
            )
            Triple(
                listOf(feedback, "Quiz khatam! Score: $score/${questions.size}. Dobara: 2, Menu: 0"),
                state.copy(menu = "main", quizIndex = 0, quizScore = 0, quizAnswer = 0, quizAsked = false),
                false
            )
        }
    }

    // ------------------------------------------------------------- menu text

    private fun backMenu(menu: String): String = when (menu) {
        "notes_source" -> "notes_subject"
        "notes_topic" -> "notes_source"
        "quiz_ask" -> "quiz_subject"
        else -> "main"
    }

    private fun subjectListText(subjects: List<com.example.data.model.BotMenuSubject>, lead: String): String {
        val items = subjects.mapIndexed { i, s -> "${i + 1}.${s.name}" }.joinToString(" ")
        return "$lead $items"
    }

    private fun menuText(prefs: LauncherPreferences, state: BotContactState): String {
        val subjects = prefs.botMenu.value.subjects
        return when (state.menu) {
            "notes_subject" -> subjectListText(subjects, "Kis vishay ke notes chahiye?")
            "quiz_subject" -> subjectListText(subjects, "Kis vishay ka quiz ho?")
            "notes_source" -> {
                val subject = subjects.firstOrNull { it.name == state.subject }
                val sources = subject?.sources
                    ?.mapIndexed { i, s -> "${i + 1}.$s" }?.joinToString(" ") ?: ""
                "${state.subject} notes kahan se chahiye? $sources"
            }
            "notes_topic" -> "Topic ka naam bhejo, jaise 'Sangya' ya 'Paath 1'. (Menu: 0)"
            "question" -> "Apna sawaal chhote me bhejo. (Menu: 0)"
            "fun" -> "Kya chahiye? 1.Kahani 2.Joke 3.Paheli 4.Rochak Tathya"
            "quiz_ask" -> {
                val questions = quizQuestions(state.quizSubject)
                val index = state.quizIndex.coerceIn(0, questions.lastIndex)
                formatQuestion(state.quizSubject, index, questions.size, questions[index])
            }
            else -> MAIN_MENU_TEXT
        }
    }

    private fun formatQuestion(
        subject: String,
        index: Int,
        total: Int,
        q: Triple<String, List<String>, Int>
    ): String {
        val options = q.second.mapIndexed { i, o -> "${i + 1}. $o" }.joinToString("\n")
        return "$subject Quiz — Sawaal ${index + 1}/$total: ${q.first}\n$options"
    }

    // ------------------------------------------------------------- Gemini

    /**
     * Asks Gemini for one short conversational answer (WhatsApp only, v1.23.2).
     * Unlike the study [askGemini], this is not a Class 6 teacher: it answers
     * in the sender's own language, briefly and politely, as Somdatt's
     * personal auto-reply bot — and never writes a menu, a numbered list or
     * "0 bhejo". Never throws.
     */
    private suspend fun askGeminiChat(
        prefs: LauncherPreferences,
        profile: BotProfile,
        userText: String,
        memorySummary: String
    ): String {
        val apiKey = profile.apiKey.ifBlank { prefs.aiApiKey.value }
        val model = profile.model.ifBlank { prefs.aiModel.value }
        if (apiKey.isBlank()) return NO_KEY_TEXT
        val systemPrompt = profile.systemPrompt +
            "\nAbout: " + profile.aboutUser +
            "\nMemory: " + memorySummary +
            "\nRules: Sawaal jis bhasha me hai (Hindi/Hinglish), jawab usi bhasha me do. Chhota, vinamr aur saaf jawab do, 600 characters se zyada lamba nahi. Kabhi menu, number wali list, ya '0 bhejo' mat likho."
        return when (val result = AiClient.send(apiKey, model, systemPrompt, listOf(AiMessage(fromUser = true, text = userText)))) {
            is AiClient.AiResult.Ok -> result.text.trim().take(1500).ifBlank { GEMINI_FAIL_TEXT }
            is AiClient.AiResult.Error -> GEMINI_FAIL_TEXT
        }
    }

    /**
     * Asks Gemini for one short answer. The profile's own key/model win; when
     * blank, the global AI key/model from Settings is used. Never throws.
     */
    private suspend fun askGemini(
        prefs: LauncherPreferences,
        profile: BotProfile,
        userText: String,
        memorySummary: String
    ): String {
        val apiKey = profile.apiKey.ifBlank { prefs.aiApiKey.value }
        val model = profile.model.ifBlank { prefs.aiModel.value }
        if (apiKey.isBlank()) return NO_KEY_TEXT
        val systemPrompt = profile.systemPrompt +
            "\nAbout: " + profile.aboutUser +
            "\nMemory: " + memorySummary +
            "\nRules: Hindi me, chhote saral shabdo me (Class 6), jawab 300 characters se chhota rakho, koi lamba paragraph nahi."
        return when (val result = AiClient.send(apiKey, model, systemPrompt, listOf(AiMessage(fromUser = true, text = userText)))) {
            is AiClient.AiResult.Ok -> result.text.trim().take(600).ifBlank { GEMINI_FAIL_TEXT }
            is AiClient.AiResult.Error -> GEMINI_FAIL_TEXT
        }
    }

    // ------------------------------------------------------------- memory / logs

    private fun memorySummary(prefs: LauncherPreferences, profileId: String, phone: String): String =
        prefs.botMemory.value
            .filter { it.profileId == profileId && it.phone == phone }
            .takeLast(5)
            .joinToString("; ") { it.text }

    /** Adds a memory line unless it repeats the contact's last one. */
    private fun addMemoryIfNew(prefs: LauncherPreferences, profileId: String, phone: String, line: String) {
        val last = prefs.botMemory.value.lastOrNull { it.profileId == profileId && it.phone == phone }
        if (last?.text == line) return
        prefs.addBotMemory(BotMemoryItem(profileId = profileId, phone = phone, text = line))
    }

    private fun log(prefs: LauncherPreferences, profileId: String, phone: String, direction: String, text: String) {
        try {
            prefs.addBotLog(BotLogEntry(profileId = profileId, phone = phone, direction = direction, text = text))
        } catch (_: Exception) {
            // Logging must never break a reply.
        }
    }

    // ------------------------------------------------------------- matching helpers

    /** Whitelist check: last-10-digits for numbers, exact name for WhatsApp names. */
    private fun isWhitelisted(profile: BotProfile, sender: String): Boolean {
        val senderDigits = PhoneNumbers.digits(sender)
        return profile.contacts.any { contact ->
            val contactDigits = PhoneNumbers.digits(contact)
            val digitMatch = senderDigits.length >= 7 && contactDigits.length >= 7 &&
                senderDigits.takeLast(10) == contactDigits.takeLast(10)
            val nameMatch = contact.trim().equals(sender, ignoreCase = true) ||
                (contactDigits.isEmpty() && sender.contains(contact.trim(), ignoreCase = true) && contact.trim().length >= 3)
            digitMatch || nameMatch
        }
    }

    /** True when [sender] is in the profile's paused list (digits or name). */
    private fun isPaused(profile: BotProfile, sender: String): Boolean {
        val senderDigits = PhoneNumbers.digits(sender)
        return profile.pausedContacts.any { paused ->
            val pausedDigits = PhoneNumbers.digits(paused)
            val digitMatch = senderDigits.length >= 7 && pausedDigits.length >= 7 &&
                senderDigits.takeLast(10) == pausedDigits.takeLast(10)
            digitMatch || paused.trim().equals(sender, ignoreCase = true)
        }
    }

    /** "Pushpendra" for the SMS bot; the sender's own name for WhatsApp. */
    private fun displayName(profile: BotProfile, phone: String): String =
        if (profile.id == "sms") "Pushpendra" else phone

    /** Devanagari digits (०-९) become ASCII digits, so keypad Hindi input works. */
    private fun normaliseDigits(text: String): String {
        val out = StringBuilder()
        for (ch in text) {
            out.append(if (ch in '०'..'९') ('0' + (ch - '०')) else ch)
        }
        return out.toString()
    }

    // ------------------------------------------------------------- quiz bank

    /**
     * Three simple questions per subject, Class 6 RBSE Hindi medium.
     * Each entry is (question, 4 options, 1-based correct option).
     */
    private fun quizQuestions(subject: String): List<Triple<String, List<String>, Int>> {
        val key = subject.trim().lowercase()
        return when {
            "sanskrit" in key -> listOf(
                Triple(
                    "'अहं' ka arth kya hai?",
                    listOf("Tum", "Main", "Veh", "Ham"), 2
                ),
                Triple(
                    "Sanskrit me 'विद्यालयः' ka arth kya hai?",
                    listOf("Khel ka maidan", "Pathshala", "Bazaar", "Ghar"), 2
                ),
                Triple(
                    "'गच्छति' kis ka roop hai?",
                    listOf("Khaana", "Jaana", "Padhna", "Sona"), 2
                )
            )
            "english" in key -> listOf(
                Triple(
                    "Choose the correct sentence:",
                    listOf("He go to school.", "He goes to school.", "He going to school.", "He gone to school."), 2
                ),
                Triple(
                    "Plural of 'child' is?",
                    listOf("Childs", "Childes", "Children", "Childrens"), 3
                ),
                Triple(
                    "'Happy' ka opposite kya hai?",
                    listOf("Sad", "Glad", "Joy", "Smile"), 1
                )
            )
            "social" in key -> listOf(
                Triple(
                    "Bharat ki rajdhani kya hai?",
                    listOf("Mumbai", "Kolkata", "New Delhi", "Jaipur"), 3
                ),
                Triple(
                    "Rajasthan ki rajdhani kya hai?",
                    listOf("Jodhpur", "Jaipur", "Udaipur", "Kota"), 2
                ),
                Triple(
                    "Bharat ke pehle Pradhan Mantri kaun the?",
                    listOf("Mahatma Gandhi", "Sardar Patel", "Jawaharlal Nehru", "Rajendra Prasad"), 3
                )
            )
            "math" in key -> listOf(
                Triple("12 + 8 = ?", listOf("18", "20", "22", "16"), 2),
                Triple("5 x 6 = ?", listOf("11", "25", "30", "35"), 3),
                Triple("100 ka aadha kitna hai?", listOf("25", "40", "60", "50"), 4)
            )
            "science" in key -> listOf(
                Triple(
                    "Paudhe khana kaise banate hain?",
                    listOf("Prashvasan", "Prakash sanshleshan", "Vashpotsarjan", "Ankur"), 2
                ),
                Triple(
                    "Pani ka rasayanik sutra kya hai?",
                    listOf("CO2", "O2", "H2O", "NaCl"), 3
                ),
                Triple(
                    "Manav shareer me haddiyan kitni hoti hain?",
                    listOf("106", "206", "306", "196"), 2
                )
            )
            else -> listOf(
                Triple(
                    "Sangya kise kehte hain?",
                    listOf("Kisi vyakti, vastu ya sthan ke naam ko", "Kisi kaam ko", "Kisi gun ko", "Kisi rang ko"), 1
                ),
                Triple(
                    "'Ram kitab padhta hai' — is vakya me kriya kaun si hai?",
                    listOf("Ram", "Kitab", "Padhta hai", "Hai"), 3
                ),
                Triple(
                    "Hindi varnamala me swar kitne hote hain?",
                    listOf("11", "13", "33", "10"), 1
                )
            )
        }
    }
}
