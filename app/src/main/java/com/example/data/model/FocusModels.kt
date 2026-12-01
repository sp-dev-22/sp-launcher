package com.example.data.model

import java.util.UUID

/**
 * Focus (v1.25.0): timed study sessions, started from a preset, from a new
 * study task, from any Study Manager task, or from the AI chat.
 *
 * A preset is just a saved starting point — a name, a length and an optional
 * subject/topic. A session records what actually happened: when it started,
 * when it ended (or was stopped), how many minutes it ran, and which Study
 * Manager entry it belongs to, so the minutes land on that entry
 * ([StudyClass.studiedMinutes]) and Progress can show them per day and per
 * subject/topic.
 */
data class FocusPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val durationMinutes: Int,
    val subject: String = "",
    val topic: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        /** The four presets a fresh install starts with. */
        fun defaults(): List<FocusPreset> = listOf(
            FocusPreset(name = "Quick Focus", durationMinutes = 15),
            FocusPreset(name = "Pomodoro", durationMinutes = 25),
            FocusPreset(name = "Deep Focus", durationMinutes = 45),
            FocusPreset(name = "Long Study", durationMinutes = 60)
        )
    }
}

data class FocusSession(
    val id: String = UUID.randomUUID().toString(),
    /** The preset it started from, or null for a one-off session. */
    val presetId: String? = null,
    /** The Study Manager class it belongs to, or null for a free session. */
    val studyTaskId: String? = null,
    val subject: String = "",
    val topic: String = "",
    val startedAtMillis: Long = System.currentTimeMillis(),
    /** Null while the session is still running. */
    val endedAtMillis: Long? = null,
    /** Minutes actually spent (planned length when completed, elapsed when stopped). */
    val durationMinutes: Int = 0,
    /** True only when the timer ran to zero; stopping early records a partial session. */
    val completed: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

/**
 * A session that is running right now (v1.25.0). Lives in the ViewModel, not
 * in storage: if the app is killed mid-session the timer is gone, and the
 * session is simply not recorded — a half-finished session the user never
 * stopped is not progress.
 */
data class ActiveFocusSession(
    val presetId: String? = null,
    val studyTaskId: String? = null,
    val subject: String = "",
    val topic: String = "",
    val totalMinutes: Int,
    val startedAtMillis: Long = System.currentTimeMillis(),
    /** When the timer hits zero (recomputed on resume after a pause). */
    val endsAtMillis: Long,
    /** Set while paused: the seconds left when the user paused. */
    val pausedRemainingMillis: Long? = null
) {
    val isPaused: Boolean get() = pausedRemainingMillis != null
}
