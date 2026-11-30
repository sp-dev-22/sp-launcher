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

/** One turn of the AI chat (v1.21.0). The whole conversation is stored locally. */
data class AiMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val fromUser: Boolean,
    val text: String,
    val atMillis: Long = System.currentTimeMillis(),
    /** What this reply changed in the app ("2 countdown, 1 banner"), if anything. */
    val actionsNote: String? = null
)
