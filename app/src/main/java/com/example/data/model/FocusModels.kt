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
 * A session that is running right now. Since v1.42.0 it is persisted in
 * LauncherPreferences (key "active_focus_session_v142"), so killing the app
 * mid-session no longer loses the timer: on the next launch the session is
 * restored, or recorded as completed if its time already ran out.
 *
 * Time accounting (v1.42.0, with breaks): [accumulatedMillis] is focus time
 * banked before the current running segment; [segmentStartedAtMillis] is
 * when the current running segment began (0 while paused or on a break).
 * Break time never counts as focus time. While on a break the focus timer
 * is paused ([pausedRemainingMillis] holds the focus time left) and
 * [breakEndsAtMillis] says when the break ends.
 */
data class ActiveFocusSession(
    val presetId: String? = null,
    val studyTaskId: String? = null,
    val subject: String = "",
    val topic: String = "",
    val totalMinutes: Int,
    val startedAtMillis: Long = System.currentTimeMillis(),
    /** When the focus timer hits zero (recomputed on resume after a pause/break). */
    val endsAtMillis: Long,
    /** Set while paused or on a break: the focus time left at that point. */
    val pausedRemainingMillis: Long? = null,
    /** Focus milliseconds banked before the current running segment. */
    val accumulatedMillis: Long = 0L,
    /** When the current running focus segment began; 0 = not running. */
    val segmentStartedAtMillis: Long = 0L,
    /** When the current break ends; 0 = not on a break. */
    val breakEndsAtMillis: Long = 0L,
    /** Length of the current break in minutes (5 or 10); 0 = no break. */
    val breakTotalMinutes: Int = 0
) {
    val isBreak: Boolean get() = breakEndsAtMillis > 0L
    val isPaused: Boolean get() = pausedRemainingMillis != null && !isBreak
    val isRunning: Boolean get() = pausedRemainingMillis == null && !isBreak

    /** Focus time left, in milliseconds, at [now]. */
    fun focusRemainingMillis(now: Long): Long = when {
        isBreak || pausedRemainingMillis != null -> (pausedRemainingMillis ?: 0L).coerceAtLeast(0L)
        else -> (endsAtMillis - now).coerceAtLeast(0L)
    }

    /** Break time left, in milliseconds, at [now] (0 when not on a break). */
    fun breakRemainingMillis(now: Long): Long =
        if (isBreak) (breakEndsAtMillis - now).coerceAtLeast(0L) else 0L

    /** Focus milliseconds actually spent so far (breaks and pauses excluded). */
    fun focusElapsedMillis(now: Long): Long {
        val segment = if (isRunning && segmentStartedAtMillis > 0L) {
            (now - segmentStartedAtMillis).coerceAtLeast(0L)
        } else 0L
        return (accumulatedMillis + segment).coerceAtMost(totalMinutes * 60_000L)
    }
}
