package com.example.data.repository

import android.annotation.SuppressLint
import android.content.Context
import com.example.data.model.AiMessage
import com.example.data.model.BotChannel
import com.example.data.model.BotContactState
import com.example.data.model.BotLogEntry
import com.example.data.model.BotMemoryItem
import com.example.data.model.BotProfile
import com.example.util.DailyFocus
import com.example.util.PhoneNumbers

/**
 * The Auto-Reply Bot engine (v1.24.0): memory-driven, no menu.
 *
 * One entry point, [processIncoming], serves every channel — the SMS
 * receiver and the notification handler — but the conversation is the same
 * everywhere: free text answered by Gemini from the bot's system prompt,
 * about-user and MEMORY (user-added lines + the bot's own notes). There is
 * no menu, no 1/2/3 dispatch and no quiz bank any more: "mujhe Hindi ka
 * quiz do" is just a question, answered from memory like any other.
 *
 * Routing (many bots per app): the receivers resolve the bot first with
 * [findBotForChannel] — the first ENABLED bot on that channel whose
 * contacts match the sender. Only that one bot answers, never two.
 *
 * Duplicate guard (the Messages double-reply fix): the SAME incoming SMS
 * reaches the bot twice — once as an SMS broadcast ([SmsBotReceiver]) and
 * once as a Messages notification ([WhatsAppBotHandler]) — and the two
 * paths see the sender differently (phone number vs contact name), so the
 * old per-sender 3-second check could not catch it. Now every reply is
 * claimed in [LauncherPreferences.claimBotReply] under TWO fingerprints:
 * sender+body and body-only per bot, each for 60s. Whichever path gets there
 * second finds the claim already taken and stays silent.
 *
 * Nothing here touches the UI or the network directly (only [AiClient]).
 * All state goes through [LauncherPreferences].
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

    private const val LIMIT_TEXT = "Aaj ki limit poori ho gayi."
    private const val STOP_TEXT = "Bot band kar diya. START bhejkar dobara chalu karo."
    private const val BHAI_TEXT = "Bhai ko bata diya hai, thodi der me baat karenge."
    /** WhatsApp only: sent once per conversation, before the first answer. */
    private const val WHATSAPP_INTRO_TEXT =
        "Namaste! Main Somdatt ka auto-bot hun, Somdatt abhi vyast hain — aapka message mil gaya hai."
    /** The resume reply after STOP/pause — conversational, never a menu. */
    private const val WHATSAPP_RESUME_TEXT =
        "Namaste! Main wapas aa gaya — Somdatt abhi vyast hain, aapka message un tak pahuncha dunga."
    private const val SMS_RESUME_TEXT =
        "Namaste! Main wapas aa gaya — apna sawaal bhejo."
    private const val NO_KEY_TEXT = "Gemini key nahi hai — Settings > Apps > Auto-Reply Bot me key dalo."
    private const val GEMINI_FAIL_TEXT = "Abhi jawab nahi mil paya, thodi der me dobara bhejo."

    data class Outcome(
        val replies: List<String>,
        val bhaiSeBaat: Boolean = false,
        /** The contact to show in the "Bhai se baat" nudge (canonical contact). */
        val bhaiContact: String? = null,
        /** The bot that answered, so the nudge resumes the right bot. */
        val profileId: String = "",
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

    // ------------------------------------------------------------- routing

    /**
     * The bot that answers an incoming message on [channel] ("sms" or
     * "whatsapp") from [sender]: the first ENABLED bot on that channel whose
     * contacts match the sender, in the order the bots are stored. Null when
     * no bot on this channel may answer this sender — so two bots on the
     * same app never both reply to one message.
     */
    fun findBotForChannel(
        prefs: LauncherPreferences,
        channel: String,
        sender: String
    ): BotProfile? {
        if (sender.isBlank()) return null
        return prefs.botProfiles.value
            .filter { it.channel == channel && it.enabled }
            .firstOrNull { canonicalContact(it, sender) != null }
    }

    /**
     * The stored contact of [profile] that [sender] matches (digits or
     * name), or null when the sender is not whitelisted. Digit matches win
     * over name matches, so a phone number and a contact name for the same
     * person resolve to the same stored contact whenever both are listed.
     * The returned string is the canonical identity: conversation state,
     * memory and the duplicate claim all key off it.
     */
    fun canonicalContact(profile: BotProfile, sender: String): String? {
        val senderDigits = PhoneNumbers.digits(sender)
        val digitMatch = profile.contacts.firstOrNull { contact ->
            val contactDigits = PhoneNumbers.digits(contact)
            senderDigits.length >= 7 && contactDigits.length >= 7 &&
                senderDigits.takeLast(10) == contactDigits.takeLast(10)
        }
        if (digitMatch != null) return digitMatch
        return profile.contacts.firstOrNull { contact ->
            val trimmed = contact.trim()
            trimmed.isNotEmpty() &&
                (trimmed.equals(sender.trim(), ignoreCase = true) ||
                    (PhoneNumbers.digits(trimmed).isEmpty() && trimmed.length >= 3 &&
                        sender.contains(trimmed, ignoreCase = true)))
        }
    }

    /** Whitelist check: the sender matches one of the profile's contacts. */
    fun isWhitelisted(profile: BotProfile, sender: String): Boolean =
        canonicalContact(profile, sender) != null

    /** The sender identity shared by both delivery paths: digits, else the name. */
    fun normalizeSender(sender: String): String {
        val digits = PhoneNumbers.digits(sender)
        return if (digits.length >= 7) digits.takeLast(10)
        else sender.trim().lowercase()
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

    /** "Bhai se baat" as free text (Hindi or Hinglish) — not a menu number. */
    private fun isBhaiSeBaat(text: String): Boolean {
        val lower = text.lowercase()
        return "bhai se baat" in lower || "भाई से बात" in lower
    }

    // ------------------------------------------------------------- entry points

    /**
     * Handles one incoming message on [channel] ("sms" or "whatsapp"):
     * resolves the bot with [findBotForChannel] and answers with it.
     * Used by the SMS receiver and the notification handler so both paths
     * run the same routing, whitelist and duplicate rules.
     */
    @SuppressLint("UnusedParameter")
    suspend fun processIncomingForChannel(
        prefs: LauncherPreferences,
        context: Context,
        channel: String,
        senderKey: String,
        body: String
    ): Outcome {
        val bot = findBotForChannel(prefs, channel, senderKey)
            ?: return Outcome(emptyList(), ignored = "no bot")
        return processIncoming(prefs, context, bot.id, senderKey, body)
    }

    /**
     * Handles one incoming message for [profileId]. [senderKey] is the
     * sender's phone number (SMS) or display name (WhatsApp); it is
     * canonicalised to the stored contact before any state is read, so the
     * SMS broadcast and the notification for the same message share one
     * conversation — and the duplicate claim stops the second reply.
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
        val senderRaw = senderKey.trim()
        if (senderRaw.isEmpty() || body.isBlank()) return Outcome(emptyList(), ignored = "empty")

        // Whitelist: only listed contacts get a reply. An empty contacts list
        // means nobody is whitelisted yet (fail closed — add contacts first).
        // The canonical contact is the identity from here on.
        val sender = canonicalContact(profile, senderRaw)
            ?: return Outcome(emptyList(), ignored = "not whitelisted")

        val trimmed = body.trim()
        val upper = trimmed.uppercase()

        // Paused (STOP / "Bhai se baat"): only START resumes the bot.
        if (isPaused(profile, senderRaw)) {
            if (upper == "START") {
                prefs.setBotPaused(profileId, sender, false)
                var state = prefs.botState(profileId, sender)
                    ?: BotContactState(profileId = profileId, phone = sender)
                state = state.copy(menu = "chat", seenFirst = true)
                prefs.saveBotState(state)
                val resume = if (profile.channel == BotChannel.WHATSAPP) WHATSAPP_RESUME_TEXT else SMS_RESUME_TEXT
                log(prefs, profileId, sender, "out", resume)
                val chunked = if (profile.channel == BotChannel.WHATSAPP) splitForChat(resume) else chunkSms(resume)
                return Outcome(chunked)
            }
            return Outcome(emptyList(), ignored = "paused")
        }

        // STOP pauses the bot for this contact, from any conversation.
        if (upper == "STOP") {
            prefs.setBotPaused(profileId, sender, true)
            log(prefs, profileId, sender, "out", STOP_TEXT)
            return Outcome(chunkSms(STOP_TEXT))
        }

        var state = prefs.botState(profileId, sender)
            ?: BotContactState(profileId = profileId, phone = sender)
        val now = System.currentTimeMillis()

        // Trigger gates (checked before the message counts against the limit).
        // "keyword" only gates the FIRST message: once the bot has answered
        // once, the conversation continues without the keyword.
        if (profile.trigger == "keyword" && !state.seenFirst) {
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

        // Duplicate claim (the Messages double-reply fix): the same message
        // arriving twice — SMS broadcast + notification, or a re-posted
        // notification — is answered once. The claim is taken BEFORE the
        // Gemini call, so the second path never even spends a reply.
        if (!prefs.claimBotReply(profileId, normalizeSender(sender), trimmed)) {
            return Outcome(emptyList(), ignored = "duplicate")
        }

        // Whether this is the contact's first message (seenFirst is set true
        // just below, so remember it now): the first WhatsApp message gets
        // the one-time intro before the answer.
        val isFirst = !state.seenFirst
        state = state.copy(
            dayCount = state.dayCount + 1,
            lastBody = trimmed,
            lastMillis = now,
            seenFirst = true
        )
        log(prefs, profileId, sender, "in", trimmed)

        // "Bhai se baat" as free text: pause the bot, nudge the user.
        if (isBhaiSeBaat(trimmed)) {
            prefs.setBotPaused(profileId, sender, true)
            prefs.saveBotState(state.copy(menu = "chat"))
            log(prefs, profileId, sender, "out", BHAI_TEXT)
            return Outcome(chunkSms(BHAI_TEXT), bhaiSeBaat = true, bhaiContact = sender, profileId = profileId)
        }

        val replies = processConversation(prefs, profile, state, trimmed, isFirst)
        prefs.saveBotState(state.copy(menu = "chat"))
        // SMS keeps 300-char chunks; WhatsApp replies are split into separate
        // ~900-char chat messages, never joined into one bubble.
        val chunked = if (profile.channel == BotChannel.WHATSAPP) {
            replies.flatMap { splitForChat(it) }
        } else {
            replies.flatMap { chunkSms(it) }
        }
        chunked.forEach { log(prefs, profileId, sender, "out", it) }
        return Outcome(chunked)
    }

    // ------------------------------------------------------------- conversation

    /**
     * One free-text turn (both channels): Gemini answers from the bot's
     * system prompt, about-user and MEMORY — the user-added lines first,
     * then the bot's own notes about this contact. No menu is ever written.
     * The short intro goes out once per WhatsApp conversation ([isFirst]);
     * SMS answers directly, so no SMS balance is spent on a greeting.
     */
    private suspend fun processConversation(
        prefs: LauncherPreferences,
        profile: BotProfile,
        state: BotContactState,
        text: String,
        isFirst: Boolean
    ): List<String> {
        val memory = memorySummary(prefs, profile.id, state.phone)
        val answer = askGemini(prefs, profile, text, memory)
        addMemoryIfNew(
            prefs, profile.id, state.phone,
            "${state.phone} ne sawaal poochha: ${text.trim().take(60)}"
        )
        val replies = mutableListOf<String>()
        if (isFirst && profile.channel == BotChannel.WHATSAPP) replies.add(WHATSAPP_INTRO_TEXT)
        replies.add(answer)
        return replies
    }

    // ------------------------------------------------------------- Gemini

    /**
     * Asks Gemini for one short conversational answer. The profile's own
     * key/model win; when blank, the global AI key/model from Settings is
     * used. The bot's MEMORY is part of the system prompt, so what the user
     * added there shapes every answer. Never throws.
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
        val maxChars = if (profile.channel == BotChannel.WHATSAPP) 1500 else 600
        val systemPrompt = profile.systemPrompt +
            "\nAbout: " + profile.aboutUser +
            "\nMemory (ye baatein yaad rakho, inhi se jawab banao): " + memorySummary +
            "\nRules: Sawaal jis bhasha me hai (Hindi/Hinglish), jawab usi bhasha me do. " +
            "Chhota, vinamr aur saaf jawab do, $maxChars characters se zyada lamba nahi. " +
            "Kabhi menu, number wali list (1. 2. 3.), ya '0 bhejo' mat likho — seedha jawab do. " +
            "Agar sawaal me quiz, notes ya kahani maangi gayi hai to wahi banao, bina menu ke."
        return when (val result = AiClient.send(apiKey, model, systemPrompt, listOf(AiMessage(fromUser = true, text = userText)))) {
            is AiClient.AiResult.Ok -> result.text.trim().take(maxChars).ifBlank { GEMINI_FAIL_TEXT }
            is AiClient.AiResult.Error -> GEMINI_FAIL_TEXT
        }
    }

    // ------------------------------------------------------------- memory / logs

    /**
     * The memory that shapes one reply: the bot's user-added lines (all of
     * them — they are the bot's knowledge) first, then the newest notes
     * about this contact. Bot-level lines have a blank phone, so they apply
     * to every contact of the bot.
     */
    private fun memorySummary(prefs: LauncherPreferences, profileId: String, phone: String): String {
        val all = prefs.botMemory.value
            .filter { it.profileId == profileId && (it.phone.isBlank() || it.phone == phone) }
        val userLines = all.filter { it.addedByUser }
        val autoLines = all.filter { !it.addedByUser }.takeLast(5)
        return (userLines + autoLines).takeLast(12).joinToString("; ") { it.text }
    }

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
}
