package com.example.data.model

/**
 * Auto-Reply Bot models (v1.29.0): ONE unified bot, no per-app bots.
 *
 * - There is a single bot ([BotProfile.whatsappDefault], id "whatsapp")
 *   that answers on BOTH WhatsApp and Messages — [BotProfile.channels]
 *   holds the apps it answers on (both on by default), picked with
 *   multi-select checkboxes in the editor. The old per-channel bots
 *   ("sms" Study Bot / "whatsapp" Auto Reply) are gone; the stored
 *   "sms" profile rows are purged on upgrade (see LauncherPreferences).
 * - A bot's power is its MEMORY, not a menu: the user can add anything to
 *   a bot's memory, and every memory line goes into the bot's system
 *   prompt. The bot answers free text conversationally from that memory —
 *   no 1/2/3 menu, no quiz bank.
 * - [BotMemoryItem.phone] is blank for a bot-level memory (applies to every
 *   contact of that bot); otherwise it is the contact the line is about.
 * - v1.30.0 auto-save: when [BotProfile.autoSaveImportant] is on, the
 *   engine spots important things in chat ("yaad rakhna, kal 10 baje test
 *   hai") and saves them to memory at once, plus an Alert whose reminder
 *   fires 1 minute later — no approval step any more (the v1.29.0 Pending
 *   list is gone; see [BotEngine]).
 *
 * Profiles, memory and logs live in [LauncherPreferences] as JSON strings;
 * nothing here touches the network or Android types.
 */
data class BotProfile(
    val id: String,
    /** User-given name, e.g. "Auto Reply". Shown in the list. */
    val title: String,
    /**
     * The apps this bot answers on — any subset of [BotChannel.SMS] and
     * [BotChannel.WHATSAPP]; both on by default. v1.29.0: this replaced the
     * old single `channel: String`. Old stored profiles that only carry a
     * "channel" string migrate to a one-element set on load.
     */
    val channels: Set<String> = setOf(BotChannel.SMS, BotChannel.WHATSAPP),
    val enabled: Boolean = false,
    val apiKey: String = "",
    val model: String = "",
    val systemPrompt: String,
    val aboutUser: String,
    /** "any" | "keyword" | "first" — when the bot answers at all. */
    val trigger: String = "any",
    /** Only used when [trigger] is "keyword": the word the message must contain. */
    val keyword: String = "",
    val dailyLimit: Int = 50,
    /** Empty = nobody is whitelisted yet — add contacts before turning the bot on. */
    val contacts: List<String> = emptyList(),
    /** Contacts the bot is paused for (STOP). */
    val pausedContacts: List<String> = emptyList(),
    /**
     * v1.30.0: when true, the engine auto-saves important things it spots
     * in chat to memory and creates an Alert with a 1-minute-later
     * reminder — no approval step (the v1.29.0 Pending list is gone).
     * When false, the bot only answers; nothing is auto-saved.
     */
    val autoSaveImportant: Boolean = true,
    val createdAtMillis: Long = 0L
) {
    /**
     * Transitional v1.29.0 helper: the first channel, for call sites that
     * still think in "one channel" terms. Remove once every call site uses
     * [channels] (the engine already threads the incoming channel).
     */
    @Deprecated("Use channels — the bot answers on several apps now", ReplaceWith("channels.firstOrNull() ?: BotChannel.SMS"))
    val channel: String get() = channels.firstOrNull() ?: BotChannel.SMS

    /** True when this bot answers on [channel] ("sms" or "whatsapp"). */
    fun serves(channel: String): Boolean = channel in channels

    companion object {
        /** The id of the single unified bot (kept from the old WhatsApp bot, so its stored contacts, prompt and memory stay valid). */
        const val UNIFIED_ID = "whatsapp"

        /**
         * v1.31.0: the default system prompt. It carries the intro rule the
         * user asked for — introduce yourself only the very first time you
         * talk to a contact, never repeat the intro in later messages. The
         * engine also never writes an intro into its own answer (see
         * BotEngine), so the intro goes out exactly once, in the first
         * message, and never again.
         */
        const val DEFAULT_SYSTEM_PROMPT =
            "Tum Somdatt ka personal auto-reply bot ho. Vinamr, chhota aur saaf jawab do, Hindi ya Hinglish me, jaise Somdatt bolta hai. Lamba jawab kabhi mat do. Pehli baar kisi contact se baat karte waqt apna parichay do; uske baad kabhi dobara apna parichay mat do — har message me intro repeat mat karo."

        /** The default prompt for a blank new bot — same intro rule. */
        const val NEW_BOT_SYSTEM_PROMPT =
            "Tum ek dostana, chhota aur saaf jawab dene wala bot ho. Hindi ya Hinglish me jawab do. Pehli baar kisi contact se baat karte waqt apna parichay do; uske baad kabhi dobara apna parichay mat do."

        /** Pre-v1.31.0 defaults, kept only so a stored prompt can be recognised and upgraded. */
        private const val OLD_DEFAULT_SYSTEM_PROMPT =
            "Tum Somdatt ka personal auto-reply bot ho. Vinamr, chhota aur saaf jawab do, Hindi ya Hinglish me, jaise Somdatt bolta hai. Lamba jawab kabhi mat do."
        private const val OLD_NEW_BOT_SYSTEM_PROMPT =
            "Tum ek dostana, chhota aur saaf jawab dene wala bot ho. Hindi ya Hinglish me jawab do."

        /** The prompt a bot of [id] gets when it has no prompt of its own. */
        fun defaultSystemPromptFor(id: String): String =
            if (id == UNIFIED_ID) DEFAULT_SYSTEM_PROMPT else NEW_BOT_SYSTEM_PROMPT

        /**
         * v1.31.0: a stored prompt that is blank or still the old default
         * gets the new default (with the intro rule); a prompt the user
         * edited is left exactly as it is.
         */
        fun migrateSystemPrompt(stored: String, id: String): String = when (stored.trim()) {
            "" -> defaultSystemPromptFor(id)
            OLD_DEFAULT_SYSTEM_PROMPT -> DEFAULT_SYSTEM_PROMPT
            OLD_NEW_BOT_SYSTEM_PROMPT -> NEW_BOT_SYSTEM_PROMPT
            else -> stored
        }

        /**
         * The single unified bot (v1.29.0): one bot for BOTH WhatsApp and
         * Messages. Answers every whitelisted contact's message ("any"
         * trigger — the old WhatsApp-only "BOT" keyword gate is gone, so
         * SMS contacts are answered the same way WhatsApp ones are).
         */
        fun whatsappDefault(): BotProfile = BotProfile(
            id = UNIFIED_ID,
            title = "Auto Reply",
            channels = setOf(BotChannel.SMS, BotChannel.WHATSAPP),
            systemPrompt = DEFAULT_SYSTEM_PROMPT,
            aboutUser = "Naam: Somdatt Prajapat. Ye mera personal auto-reply bot hai.",
            trigger = "any"
        )

        /** A blank new bot: the user names it and picks its apps (both on by default). */
        fun newBot(channels: Set<String> = setOf(BotChannel.SMS, BotChannel.WHATSAPP)): BotProfile = BotProfile(
            id = java.util.UUID.randomUUID().toString(),
            title = "Naya Bot",
            channels = channels,
            systemPrompt = NEW_BOT_SYSTEM_PROMPT,
            aboutUser = "",
            trigger = "any",
            createdAtMillis = System.currentTimeMillis()
        )
    }
}

/** The two apps a bot can answer on. */
object BotChannel {
    const val SMS = "sms"
    const val WHATSAPP = "whatsapp"

    /** (channel, label) pairs for the multi-select app picker in the bot editor. */
    val OPTIONS = listOf(
        SMS to "Messages (SMS)",
        WHATSAPP to "WhatsApp"
    )

    fun label(channel: String): String =
        OPTIONS.firstOrNull { it.first == channel }?.second ?: "Messages (SMS)"

    /** "Messages (SMS) + WhatsApp" — the channel line in the bot list. */
    fun labels(channels: Set<String>): String =
        OPTIONS.filter { it.first in channels }.joinToString(" + ") { it.second }
            .ifBlank { "Koi app nahi" }

    /** Notification package -> the channel its messages belong to. */
    fun channelForPackage(packageName: String): String? = when (packageName) {
        "com.whatsapp" -> WHATSAPP
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging" -> SMS
        else -> null
    }
}

/**
 * One contact's conversation state with one bot profile. Stored in
 * [LauncherPreferences] as one JSON object keyed "profileId|phone".
 *
 * v1.24.0: the bot is memory-driven, so [menu] is always "chat" now — the
 * old menu/quiz fields (subject, source, quiz*) are kept only so old stored
 * states still parse; nothing reads them any more.
 */
data class BotContactState(
    val profileId: String,
    val phone: String,
    val menu: String = "chat",
    val subject: String = "",
    val source: String = "",
    val quizSubject: String = "",
    val quizIndex: Int = 0,
    val quizScore: Int = 0,
    /** 1-based index of the current quiz question's correct option. */
    val quizAnswer: Int = 0,
    val quizAsked: Boolean = false,
    /** Local day ("yyyy-MM-dd") [dayCount] belongs to. */
    val dayKey: String = "",
    val dayCount: Int = 0,
    val lastBody: String = "",
    val lastMillis: Long = 0L,
    val seenFirst: Boolean = false
)

/**
 * One thing the bot remembers.
 *
 * [phone] blank = bot-level memory, written by the user ("Kal 10 baje test
 * hai") — it goes into EVERY reply of this bot. [phone] set = a line about
 * one contact (auto-written by the bot, or added by the user for that
 * contact). [addedByUser] marks lines the user typed themselves, so the bot
 * never overwrites them and the UI can show them apart from the bot's own
 * notes.
 */
data class BotMemoryItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val profileId: String,
    val phone: String = "",
    val text: String,
    val addedByUser: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

/** One line of the bot log: an incoming, outgoing or info message. */
data class BotLogEntry(
    val id: String = java.util.UUID.randomUUID().toString(),
    val profileId: String,
    val phone: String,
    /** "in" | "out" | "info". */
    val direction: String,
    val text: String,
    val atMillis: Long = System.currentTimeMillis()
)

/** Home-widget and launcher-alias keys (v1.23.0). */
object BotKeys {
    const val WIDGET_PROGRESS = "progress"
    const val WIDGET_TASKS = "tasks"
    const val WIDGET_STUDY = "study"
    const val WIDGET_ALERTS = "alerts"
    const val WIDGET_CHECKLIST = "checklist"
    const val WIDGET_POPUPS = "popups"
    const val WIDGET_GOALS = "goals"
}
