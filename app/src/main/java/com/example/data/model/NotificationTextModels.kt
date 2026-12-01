package com.example.data.model

/**
 * Notification text variants (v1.25.0): the same notification can arrive with
 * different text at different times.
 *
 * Every notification kind has one default text (editable) plus a list of
 * alternate texts. [NotificationTextHelper] picks one by rotation — a
 * 6-hour time slot combined with the day — so the morning reminder does not
 * read like the evening one. When nothing is set for a kind, the old
 * hard-coded text is used, so nothing changes unless the user (or the AI)
 * sets a variant.
 *
 * A variant may contain "{title}" — it is replaced with the item the
 * notification is about (the task, alert or banner title), so one template
 * fits every item of that kind.
 */
data class NotificationTextSet(
    val kind: String,
    val defaultText: String = "",
    val variants: List<String> = emptyList()
)

/** The notification kinds that can carry custom texts. */
object NotificationTextKind {
    const val STUDY_REMINDER = "study_reminder"
    const val STUDY_DEADLINE = "study_deadline"
    const val STUDY_POPUP = "study_popup"
    const val ALERT_REMINDER = "alert_reminder"
    const val CHECKLIST_REMINDER = "checklist_reminder"
    const val TASK_REMINDER = "task_reminder"
    const val AI_CREATED = "ai_created"
    const val AI_BANNER = "ai_banner"
    const val BHAI = "bhai"

    /** (kind, label) pairs for the settings screen, in the order shown. */
    val ALL: List<Pair<String, String>> = listOf(
        STUDY_REMINDER to "Study Manager — reminders",
        STUDY_DEADLINE to "Study Manager — deadlines",
        STUDY_POPUP to "Study Popups",
        ALERT_REMINDER to "Alerts — reminders",
        CHECKLIST_REMINDER to "Checklist — reminders",
        TASK_REMINDER to "Tasks — reminders",
        AI_CREATED to "AI ne kuch banaya (Notes, Quiz, Flashcards, Test…)",
        AI_BANNER to "AI banners",
        BHAI to "Bhai se baat"
    )

    fun label(kind: String): String =
        ALL.firstOrNull { it.first == kind }?.second ?: kind
}
