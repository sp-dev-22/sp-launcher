package com.example.data.repository

import android.content.Context
import com.example.data.model.AiMessage
import com.example.data.model.BotChannel
import com.example.data.model.BotContactState
import com.example.data.model.BotLogEntry
import com.example.data.model.BotProfile
import com.example.data.model.PendingMemoryItem
import com.example.util.DailyFocus
import com.example.util.PhoneNumbers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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
 * Routing (v1.29.0 — ONE unified bot): the receivers resolve the bot with
 * [findUnifiedBot] — the single ENABLED bot whose channels include the
 * incoming channel and whose contacts match the sender. There is no
 * per-channel bot any more: the same bot answers WhatsApp and Messages.
 *
 * Smart-save (v1.29.0, offline — no Gemini): when the bot's
 * [BotProfile.suggestImportant] is on and an incoming message says
 * "yaad rakhna / note kar lo" about something dated ("kal / aaj / 10 baje /
 * test / exam / fees / recharge"), the engine files a [PendingMemoryItem]
 * (max 3 per bot, 7-day expiry, never a duplicate of existing memory).
 * NOTHING is saved without the user tapping Save / Save+Alert / Ignore on
 * the bot screen — plain chat creates nothing.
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
     * "whatsapp") from [sender]: the single ENABLED bot whose channels
     * include [channel] and whose contacts match the sender. The unified
     * bot (id [BotProfile.UNIFIED_ID]) wins when several enabled bots
     * match (e.g. a leftover pre-v1.29.0 profile); otherwise the first
     * match answers. Null when no bot may answer this sender.
     */
    fun findUnifiedBot(
        prefs: LauncherPreferences,
        channel: String,
        sender: String
    ): BotProfile? {
        if (sender.isBlank()) return null
        val candidates = prefs.botProfiles.value
            .filter { it.enabled && it.serves(channel) }
            .filter { canonicalContact(it, sender) != null }
        if (candidates.isEmpty()) return null
        return candidates.firstOrNull { it.id == BotProfile.UNIFIED_ID } ?: candidates.first()
    }

    /** Splits [text] the way [channel] wants it: SMS 300-char chunks, WhatsApp ~900-char messages. */
    fun chunkForChannel(channel: String, text: String): List<String> =
        if (channel == BotChannel.WHATSAPP) splitForChat(text) else chunkSms(text)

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

    // ------------------------------------------------------------- entry points

    /**
     * Handles one incoming message on [channel] ("sms" or "whatsapp"):
     * resolves the unified bot with [findUnifiedBot] and answers with it.
     * Used by the SMS receiver and the notification handler so both paths
     * run the same routing, whitelist and duplicate rules. Chunking, the
     * intro and the reply length all follow the INCOMING channel, not the
     * profile: SMS gets 300-char chunks, WhatsApp ~900-char messages.
     */
    suspend fun processIncomingForChannel(
        prefs: LauncherPreferences,
        context: Context,
        channel: String,
        senderKey: String,
        body: String
    ): Outcome {
        val bot = findUnifiedBot(prefs, channel, senderKey)
            ?: return Outcome(emptyList(), ignored = "no bot")
        return processIncoming(prefs, context, bot.id, channel, senderKey, body)
    }

    /**
     * Handles one incoming message for [profileId] on [channel]. [senderKey]
     * is the sender's phone number (SMS) or display name (WhatsApp); it is
     * canonicalised to the stored contact before any state is read, so the
     * SMS broadcast and the notification for the same message share one
     * conversation — and the duplicate claim stops the second reply.
     */
    suspend fun processIncoming(
        prefs: LauncherPreferences,
        context: Context,
        profileId: String,
        channel: String,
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

        // Paused (STOP): only START resumes the bot.
        if (isPaused(profile, senderRaw)) {
            if (upper == "START") {
                prefs.setBotPaused(profileId, sender, false)
                var state = prefs.botState(profileId, sender)
                    ?: BotContactState(profileId = profileId, phone = sender)
                state = state.copy(menu = "chat", seenFirst = true)
                prefs.saveBotState(state)
                val resume = if (channel == BotChannel.WHATSAPP) WHATSAPP_RESUME_TEXT else SMS_RESUME_TEXT
                log(prefs, profileId, sender, "out", resume)
                return Outcome(chunkForChannel(channel, resume))
            }
            return Outcome(emptyList(), ignored = "paused")
        }

        // STOP pauses the bot for this contact, from any conversation.
        if (upper == "STOP") {
            prefs.setBotPaused(profileId, sender, true)
            log(prefs, profileId, sender, "out", STOP_TEXT)
            return Outcome(chunkForChannel(channel, STOP_TEXT))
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
            return Outcome(chunkForChannel(channel, LIMIT_TEXT))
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

        // Smart-save (v1.29.0): an important thing in this message becomes a
        // Pending suggestion for the user to approve — never saved silently.
        maybePendSmartSave(prefs, context, profile, sender, trimmed)

        val replies = processConversation(prefs, profile, channel, state, trimmed, isFirst)
        prefs.saveBotState(state.copy(menu = "chat"))
        // Chunking follows the INCOMING channel: SMS keeps 300-char chunks;
        // WhatsApp replies are split into separate ~900-char chat messages,
        // never joined into one bubble.
        val chunked = replies.flatMap { chunkForChannel(channel, it) }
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
        channel: String,
        state: BotContactState,
        text: String,
        isFirst: Boolean
    ): List<String> {
        val memory = memorySummary(prefs, profile.id, state.phone)
        val answer = askGemini(prefs, profile, channel, text, memory)
        val replies = mutableListOf<String>()
        if (isFirst && channel == BotChannel.WHATSAPP) replies.add(WHATSAPP_INTRO_TEXT)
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
        channel: String,
        userText: String,
        memorySummary: String
    ): String {
        val apiKey = profile.apiKey.ifBlank { prefs.aiApiKey.value }
        val model = profile.model.ifBlank { prefs.aiModel.value }
        if (apiKey.isBlank()) return NO_KEY_TEXT
        val maxChars = if (channel == BotChannel.WHATSAPP) 1500 else 600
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
     * The memory that shapes one reply: the bot's user-added lines first
     * (all of them, newest last, up to 15 — they are the bot's knowledge and
     * must never be pushed out), then the newest bot notes about this
     * contact (up to 5). Bot-level lines have a blank phone, so they apply
     * to every contact of the bot.
     *
     * v1.25.0 fix: the old code took the last 12 lines of (user lines +
     * auto lines) together, so the user's oldest lines silently fell out of
     * the prompt once the list grew — and every question was auto-logged as
     * a memory line ("X ne sawaal poochha: ..."), which flooded the 200-line
     * cap and evicted the user's own lines from storage itself. Questions
     * are conversation, not memory: nothing is auto-written any more, and
     * user lines always win their prompt slots.
     */
    private fun memorySummary(prefs: LauncherPreferences, profileId: String, phone: String): String {
        val all = prefs.botMemory.value
            .filter { it.profileId == profileId && (it.phone.isBlank() || it.phone == phone) }
        val userLines = all.filter { it.addedByUser }.takeLast(15)
        val autoLines = all.filter { !it.addedByUser }.takeLast(5)
        return (userLines + autoLines).joinToString("; ") { it.text }
    }

    private fun log(prefs: LauncherPreferences, profileId: String, phone: String, direction: String, text: String) {
        try {
            prefs.addBotLog(BotLogEntry(profileId = profileId, phone = phone, direction = direction, text = text))
        } catch (_: Exception) {
            // Logging must never break a reply.
        }
    }

    // ------------------------------------------------------------- smart-save (v1.29.0, offline)

    /**
     * The Pending list the bot screen shows, newest last. The engine only
     * ADDS suggestions (see [maybePendSmartSave]); the screen removes them
     * when the user taps Save / Save+Alert / Ignore. Call [refreshPending]
     * once when the screen opens so it shows the stored list.
     */
    private val _pendingItems = MutableStateFlow<List<PendingMemoryItem>>(emptyList())
    val pendingItems: StateFlow<List<PendingMemoryItem>> = _pendingItems.asStateFlow()

    fun refreshPending(context: Context) {
        try {
            _pendingItems.value = PendingMemoryStore.load(context)
        } catch (_: Exception) {
            // A broken pending list must never break the screen.
        }
    }

    /** Drops one pending item (after Save, Save+Alert or Ignore) and refreshes the flow. */
    fun removePending(context: Context, id: String) {
        try {
            _pendingItems.value = PendingMemoryStore.remove(context, id)
        } catch (_: Exception) {
            // Already gone — nothing to do.
        }
    }

    /** Trigger phrases: the sender is telling the bot to remember something. */
    private val SMART_SAVE_TRIGGERS = listOf(
        "yaad rakhna", "yaad rakh", "note kar lo", "note karlo", "yaad rakhna hai"
    )

    /** Date/time words: the thing being remembered is dated, so it matters. */
    private val SMART_SAVE_DATE_WORDS = listOf(
        "kal", "aaj", "parso", "narso", "test", "exam", "fees", "recharge", "baje"
    )

    /** Times like "10 baje" or "10:30" — a date word on their own. */
    private val SMART_SAVE_TIME_REGEX = Regex("\\d{1,2}\\s*baje|\\d{1,2}:\\d{2}")

    /**
     * Offline smart-save detection (v1.29.0): a message that BOTH asks to
     * be remembered ("yaad rakhna / yaad rakh / note kar lo") AND names
     * something dated ("kal / aaj / 10 baje / test / exam / fees /
     * recharge") becomes a [PendingMemoryItem] — max 3 per bot, 7-day
     * expiry (both enforced by [PendingMemoryStore]), and never a
     * duplicate of existing memory. Plain chat creates nothing, and
     * nothing here writes to memory: the user approves on the bot screen.
     * Never throws.
     */
    private fun maybePendSmartSave(
        prefs: LauncherPreferences,
        context: Context,
        profile: BotProfile,
        sender: String,
        text: String
    ) {
        try {
            if (!profile.suggestImportant) return
            val pending = detectPending(profile.id, sender, text) ?: return
            val alreadyKnown = prefs.botMemory.value.any {
                it.profileId == profile.id &&
                    it.text.trim().equals(pending.suggestedText, ignoreCase = true)
            }
            if (alreadyKnown) return
            _pendingItems.value = PendingMemoryStore.add(context, pending)
        } catch (_: Exception) {
            // Smart-save must never break a reply.
        }
    }

    private fun detectPending(profileId: String, sender: String, text: String): PendingMemoryItem? {
        val lower = text.lowercase()
        val trigger = SMART_SAVE_TRIGGERS.firstOrNull { it in lower } ?: return null
        val dated = SMART_SAVE_DATE_WORDS.any { it in lower } ||
            SMART_SAVE_TIME_REGEX.containsMatchIn(lower)
        if (!dated) return null
        val suggested = cleanSuggestedText(text, trigger)
        if (suggested.isBlank()) return null
        return PendingMemoryItem(
            profileId = profileId,
            phone = sender,
            sourceText = text.trim(),
            suggestedText = suggested,
            suggestedAlertTitle = alertTitleFor(suggested)
        )
    }

    /** Strips the "yaad rakhna" trigger words out of the memory line. */
    private fun cleanSuggestedText(text: String, trigger: String): String {
        val idx = text.lowercase().indexOf(trigger)
        if (idx < 0) return text.trim()
        val without = (text.substring(0, idx) + " " + text.substring(idx + trigger.length))
        return without.trim().trimStart(',', ':', ';', '-', '—', ' ').trimEnd(',', ':', ';', '.').trim()
    }

    /** A short Alert title for the suggestion: the kind of thing it is, else the text itself. */
    private fun alertTitleFor(suggestedText: String): String {
        val lower = suggestedText.lowercase()
        return when {
            "exam" in lower -> "Exam"
            "test" in lower -> "Test"
            "fees" in lower -> "Fees"
            "recharge" in lower -> "Recharge"
            else -> suggestedText.take(40)
        }
    }
}
