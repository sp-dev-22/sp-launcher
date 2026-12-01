package com.example.data.model

/**
 * Auto-Reply Bot models (v1.24.0): the menu is gone. A bot is now just a
 * name + an app (channel) + memory.
 *
 * - One app can have MANY bots: e.g. Messages can have a "Study Bot" for
 *   Pushpendra and a second "Auto Reply" bot for someone else, each with its
 *   own contacts, prompt and memory. The first enabled bot whose contacts
 *   match the sender answers — and only that one (see BotEngine).
 * - A bot's power is its MEMORY, not a menu: the user can add anything to a
 *   bot's memory ("Pushpendra ko Hindi me Sangya padhni hai"), and every
 *   memory line goes into the bot's system prompt. The bot answers free text
 *   conversationally from that memory — no 1/2/3 menu, no quiz bank.
 * - [BotMemoryItem.phone] is blank for a bot-level memory (applies to every
 *   contact of that bot); otherwise it is the contact the line is about.
 *
 * Profiles, memory and logs live in [LauncherPreferences] as JSON strings;
 * nothing here touches the network or Android types.
 */
data class BotProfile(
    val id: String,
    /** User-given name, e.g. "Study Bot" or "Auto Reply". Shown in the list. */
    val title: String,
    /** "sms" (Messages / SMS) or "whatsapp" (WhatsApp). See [BotChannel]. */
    val channel: String = BotChannel.SMS,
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
    /** Contacts the bot is paused for (STOP / "Bhai se baat"). */
    val pausedContacts: List<String> = emptyList(),
    val createdAtMillis: Long = 0L
) {
    companion object {
        /** The SMS study bot for Pushpendra (keypad phone, free-text Hindi). */
        fun smsDefault(): BotProfile = BotProfile(
            id = "sms",
            title = "Study Bot",
            channel = BotChannel.SMS,
            systemPrompt = "Tum ek dostana Hindi teacher ho. Class 6 ke bacche ko saral Hindi me samjhao. Jawab hamesha chhota rakho, ek baat ek baar me.",
            aboutUser = "Naam: Pushpendra, Board: RBSE, Class: 6, Medium: Hindi. Jawab hamesha chhote, saral Hindi me do.",
            trigger = "any"
        )

        /** The user's personal WhatsApp auto-reply bot (keyword-gated). */
        fun whatsappDefault(): BotProfile = BotProfile(
            id = "whatsapp",
            title = "Auto Reply",
            channel = BotChannel.WHATSAPP,
            systemPrompt = "Tum Somdatt ka personal auto-reply bot ho. Vinamr, chhota aur saaf jawab do, Hindi ya Hinglish me, jaise Somdatt bolta hai. Lamba jawab kabhi mat do.",
            aboutUser = "Naam: Somdatt Prajapat. Ye mera personal auto-reply bot hai.",
            trigger = "keyword",
            keyword = "BOT"
        )

        /** A blank new bot: the user names it and picks its app. */
        fun newBot(channel: String = BotChannel.SMS): BotProfile = BotProfile(
            id = java.util.UUID.randomUUID().toString(),
            title = "Naya Bot",
            channel = channel,
            systemPrompt = "Tum ek dostana, chhota aur saaf jawab dene wala bot ho. Hindi ya Hinglish me jawab do.",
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

    /** (channel, label) pairs for the app picker in the bot editor. */
    val OPTIONS = listOf(
        SMS to "Messages (SMS)",
        WHATSAPP to "WhatsApp"
    )

    fun label(channel: String): String =
        OPTIONS.firstOrNull { it.first == channel }?.second ?: "Messages (SMS)"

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
 * [phone] blank = bot-level memory, written by the user ("Pushpendra ko
 * Hindi me Sangya padhni hai") — it goes into EVERY reply of this bot.
 * [phone] set = a line about one contact (auto-written by the bot, or added
 * by the user for that contact). [addedByUser] marks lines the user typed
 * themselves, so the bot never overwrites them and the UI can show them
 * apart from the bot's own notes.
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
    const val WIDGET_BANNERS = "banners"
    const val WIDGET_COUNTDOWNS = "countdowns"
    const val WIDGET_TASKS = "tasks"
    const val WIDGET_STUDY = "study"
    const val WIDGET_ALERTS = "alerts"
    const val WIDGET_CHECKLIST = "checklist"
    const val WIDGET_POPUPS = "popups"
    const val WIDGET_GOALS = "goals"
}
