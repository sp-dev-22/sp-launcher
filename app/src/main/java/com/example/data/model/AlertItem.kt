package com.example.data.model

/**
 * A home-screen Alert: a short title, some details, an optional custom tag and an
 * optional reminder.
 *
 * When [reminderMillis] is set a notification fires at that time. There are no
 * built-in/default tags any more — [category] is whatever the user types (blank
 * means "no tag").
 */
data class AlertItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val content: String,
    /** Optional custom tag. Blank means "no tag". */
    val category: String = "",
    /** Optional reminder time (epoch millis). Null means no reminder. */
    val reminderMillis: Long? = null,
    /**
     * Optional target date (v1.29.0): local midnight of the day this alert
     * counts down to — the old Countdowns feature, merged into Alerts.
     * Null means "no target date". The list shows
     * [com.example.util.Countdowns.label] for it ("Aaj hai" / "Kal" /
     * "N din baaki" / past variants).
     */
    val targetDateMillis: Long? = null,
    /** How the reminder repeats once it fires. */
    val repeat: RepeatRule = RepeatRule.NONE,
    /** Pinned notes stay at the top of the Home widget. */
    val pinned: Boolean = false,
    /** Archived notes are hidden from the Home widget but kept in the manager. */
    val archived: Boolean = false,
)
