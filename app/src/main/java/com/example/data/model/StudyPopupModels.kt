package com.example.data.model

/**
 * One study card. A card can hold a flashcard, an MCQ, or a one-liner — they are all just
 * a front and a back. When marked wrong it comes back after 1, 3, 5 and 7 days
 * (repeatStage 1..4); once those are done it is mastered ([locked] = true).
 */
data class FlashcardItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val front: String,
    val back: String,
    val locked: Boolean = false,
    /** 0 = new; 1..4 = waiting to repeat after 1/3/5/7 days; 5 = mastered. */
    val repeatStage: Int = 0,
    val nextDueMillis: Long? = null,
    /** Where the card came from (file / deck name). */
    val deck: String = "",
    /** When it was marked mastered — drives the "mastered today" count. */
    val masteredAtMillis: Long? = null
)

/** Study Popups schedule. */
data class StudyPopupSettings(
    val enabled: Boolean = false,
    /** Minutes from midnight, e.g. 9:00 -> 540. */
    val startMinutes: Int = 9 * 60,
    val stopMinutes: Int = 21 * 60,
    /** Gap between two cards, in minutes. */
    val intervalMinutes: Int = 10,
    /** Decks switched off — the popups skip these. Empty means "every deck is active". */
    val disabledDecks: List<String> = emptyList(),
    /**
     * How a due card reaches the user (v1.43.0): "notification" (the
     * original way, and the default) or "overlay" (a small transparent
     * window over other apps; falls back to a notification when the
     * over-other-apps permission is missing).
     */
    val delivery: String = DELIVERY_NOTIFICATION
) {
    companion object {
        const val DELIVERY_NOTIFICATION = "notification"
        const val DELIVERY_OVERLAY = "overlay"
    }
}

/** Small snapshot for the Home progress line. */
data class CardStats(
    val total: Int = 0,
    val mastered: Int = 0,
    val due: Int = 0,
    val masteredToday: Int = 0
)

/** Study Manager progress: completed classes out of all classes. */
data class StudyProgress(
    val completed: Int = 0,
    val total: Int = 0
) {
    val percent: Int get() = if (total == 0) 0 else (completed * 100) / total
}
