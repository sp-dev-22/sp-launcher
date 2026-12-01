package com.example.data.model

/**
 * A countdown to one fixed day — an exam, a result, an interview (v1.21.0).
 *
 * [targetMillis] is local midnight of the target day, so "12 din baaki" means
 * twelve calendar days, never a fraction of one.
 */
data class CountdownItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val targetMillis: Long,
    val note: String = "",
    val colorIndex: Int = 0,
    /** True when the AI chat created it, so the list can say where it came from. */
    val createdByAi: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

/**
 * One banner (v1.21.0): a short message that can sit on Home, live in the banner
 * list, or arrive as a notification. The AI chat writes them; the user can too.
 */
data class AiBanner(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val body: String = "",
    /** One of [AiBannerColors.KEYS]: blue, pink, green, orange, purple, grey. */
    val colorKey: String = AiBannerColors.DEFAULT,
    val createdByAi: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

/** The six banner colours, kept as plain keys so a stored banner survives a repaint. */
object AiBannerColors {
    const val DEFAULT = "blue"
    val KEYS = listOf("blue", "pink", "green", "orange", "purple", "grey")

    /** A readable label for the colour picker. */
    fun label(key: String): String = when (key) {
        "pink" -> "Pink"
        "green" -> "Green"
        "orange" -> "Orange"
        "purple" -> "Purple"
        "grey" -> "Grey"
        else -> "Blue"
    }

    /** Resolves anything the AI wrote ("teal", "red"...) to one of the six keys. */
    fun fromKey(raw: String?): String {
        val key = (raw ?: "").trim().lowercase()
        return if (key in KEYS) key else DEFAULT
    }
}

/**
 * What the AI may be sent without being asked, per chat session (v1.22.0).
 * Everything defaults to the safe, useful set: countdowns, tasks and study due.
 * Nothing here ever includes contacts, files or the API key — those are never
 * sent to Gemini.
 */
data class AiAutoShare(
    val countdowns: Boolean = true,
    val tasks: Boolean = true,
    val study: Boolean = true,
    val alerts: Boolean = false,
    val banners: Boolean = false,
    val goals: Boolean = false,
    val popups: Boolean = false
) {
    companion object {
        /** The data types the AI can also ask for by name (see AiActions). */
        val TYPES = listOf("countdowns", "tasks", "study", "alerts", "banners", "goals", "popups", "today")
    }

    fun isOn(type: String): Boolean = when (type) {
        "countdowns" -> countdowns
        "tasks" -> tasks
        "study" -> study
        "alerts" -> alerts
        "banners" -> banners
        "goals" -> goals
        "popups" -> popups
        else -> false
    }

    fun with(type: String, on: Boolean): AiAutoShare = when (type) {
        "countdowns" -> copy(countdowns = on)
        "tasks" -> copy(tasks = on)
        "study" -> copy(study = on)
        "alerts" -> copy(alerts = on)
        "banners" -> copy(banners = on)
        "goals" -> copy(goals = on)
        "popups" -> copy(popups = on)
        else -> this
    }
}

/**
 * One AI chat session (v1.22.0). A session is its own conversation with its own
 * model and its own auto-share choices, so a study-plan chat and a motivation
 * chat never mix their history or their data.
 */
data class AiChatSession(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    /** Blank means "use the global model from AI settings". */
    val model: String = "",
    val autoShare: AiAutoShare = AiAutoShare(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/** One file the user attached to a chat turn (v1.22.0): text files only. */
data class AiAttachment(
    val name: String,
    /** The file's text, truncated when stored (see MAX_ATTACHMENT_CHARS). */
    val text: String
) {
    companion object {
        /** Long files are cut here — Gemini gets the head, the user keeps the file. */
        const val MAX_ATTACHMENT_CHARS = 12_000
    }
}

/** One turn of the AI chat. The whole conversation is stored locally. */
data class AiMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val fromUser: Boolean,
    val text: String,
    val atMillis: Long = System.currentTimeMillis(),
    /** What this reply changed in the app ("2 countdown, 1 banner"), if anything. */
    val actionsNote: String? = null,
    /** Which session this turn belongs to (v1.22.0). Blank = the old single chat. */
    val sessionId: String = "",
    /** Files attached to this turn (v1.22.0). Empty for plain text turns. */
    val attachments: List<AiAttachment> = emptyList(),
    /** AI-made content (notes/quiz/flashcards/test) attached to this turn (v1.25.0). */
    val contentIds: List<String> = emptyList()
)

/**
 * One thing the AI made in a chat (v1.25.0): notes, a quiz, flashcards or a
 * test. It is rendered as a widget card inside the chat (title, item count,
 * Open button) and runs on its own full screen — [AiNotesScreen],
 * [AiQuizScreen], [AiFlashcardsScreen] or [AiTestScreen]. Stored in
 * [LauncherPreferences] like everything else, so it survives a restart.
 */
data class AiContentItem(
    /** Notes: the heading (or the whole line when there is no body). */
    val text: String,
    /** Quiz / test: the answer options, in order. */
    val options: List<String> = emptyList(),
    /** Flashcards: the back of the card. Notes: the body under the heading. */
    val answer: String = "",
    /** Quiz / test: the 0-based index of the correct option (-1 = unknown). */
    val answerIndex: Int = -1
)

data class AiContentBlock(
    val id: String = java.util.UUID.randomUUID().toString(),
    /** One of [AiContentType]. */
    val type: String,
    val title: String,
    val items: List<AiContentItem> = emptyList(),
    /** Tests only: the time limit in minutes (0 = no limit). */
    val durationMinutes: Int = 0,
    val sessionId: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val itemCount: Int get() = items.size
}

/** The four kinds of AI-made content. */
object AiContentType {
    const val NOTES = "notes"
    const val QUIZ = "quiz"
    const val FLASHCARDS = "flashcards"
    const val TEST = "test"

    val ALL = listOf(NOTES, QUIZ, FLASHCARDS, TEST)

    fun label(type: String): String = when (type) {
        NOTES -> "Notes"
        QUIZ -> "Quiz"
        FLASHCARDS -> "Flashcards"
        TEST -> "Test"
        else -> "Content"
    }
}

/**
 * One fact the AI should remember about the user (v1.22.0). The user writes,
 * edits and deletes these from the AI Memory screen; they are pasted into the
 * system prompt of every chat, so the AI knows them without being told twice.
 * Example: "RRB NTPC ki taiyari kar raha hoon, Maths weak hai."
 */
data class AiMemoryItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val text: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)
