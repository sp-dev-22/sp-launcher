package com.example.data.model

/**
 * Auto-Reply Bot models (v1.23.0): one bot profile per channel (SMS / WhatsApp),
 * the SMS study menu, per-contact conversation state, bot memory and logs.
 *
 * Profiles, the menu, memory and logs live in [LauncherPreferences] as JSON
 * strings; nothing here touches the network or Android types.
 */
data class BotProfile(
    val id: String,
    val title: String,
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
    val pausedContacts: List<String> = emptyList()
) {
    companion object {
        /** The SMS study bot for Pushpendra (keypad phone, menu replies 1/2/3). */
        fun smsDefault(): BotProfile = BotProfile(
            id = "sms",
            title = "Study Bot (SMS)",
            systemPrompt = "Tum ek dostana Hindi teacher ho. Class 6 ke bacche ko saral Hindi me samjhao. Jawab hamesha chhota rakho, ek baat ek baar me.",
            aboutUser = "Naam: Pushpendra, Board: RBSE, Class: 6, Medium: Hindi. Jawab hamesha chhote, saral Hindi me do.",
            trigger = "any"
        )

        /** The user's personal WhatsApp auto-reply bot (keyword-gated). */
        fun whatsappDefault(): BotProfile = BotProfile(
            id = "whatsapp",
            title = "Personal Auto-Reply Bot (WhatsApp)",
            systemPrompt = "Tum Somdatt ka personal auto-reply bot ho. Vinamr, chhota aur saaf jawab do, Hindi ya Hinglish me, jaise Somdatt bolta hai. Lamba jawab kabhi mat do.",
            aboutUser = "Naam: Somdatt Prajapat. Ye mera personal auto-reply bot hai.",
            trigger = "keyword",
            keyword = "BOT"
        )
    }
}

/** One subject in the SMS study menu, with its note sources. */
data class BotMenuSubject(
    val name: String,
    val sources: List<String>
)

/** The SMS study menu (editable from Settings > Auto-Reply Bot). */
data class BotMenu(
    val subjects: List<BotMenuSubject>
) {
    companion object {
        /** Class 6, RBSE, Hindi medium — the subjects Pushpendra studies. */
        fun default(): BotMenu = BotMenu(
            listOf(
                BotMenuSubject("Hindi", listOf("Pathya Pustak", "Hindi Vyakaran")),
                BotMenuSubject("Sanskrit", listOf("Pathya Pustak", "Vyakaran")),
                BotMenuSubject("English", listOf("Pathya Pustak", "Notes")),
                BotMenuSubject("Social Science", listOf("Pathya Pustak", "Notes")),
                BotMenuSubject("Math", listOf("Pathya Pustak", "Notes")),
                BotMenuSubject("Science", listOf("Pathya Pustak", "Notes"))
            )
        )
    }
}

/**
 * One contact's conversation state with one bot profile. Stored in
 * [LauncherPreferences] as one JSON object keyed "profileId|phone".
 *
 * [menu] is one of: main, notes_subject, notes_source, notes_topic,
 * quiz_subject, quiz_ask, question, fun.
 */
data class BotContactState(
    val profileId: String,
    val phone: String,
    val menu: String = "main",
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

/** One thing the bot remembers about a contact ("Pushpendra ne Hindi notes padha"). */
data class BotMemoryItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val profileId: String,
    val phone: String,
    val text: String,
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
