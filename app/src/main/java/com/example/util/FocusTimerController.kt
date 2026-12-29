package com.example.util

import android.content.Context
import com.example.data.model.ActiveFocusSession
import com.example.data.model.FocusSession
import com.example.data.repository.LauncherPreferences

/**
 * The one place that mutates the live Focus session (v1.42.0).
 *
 * Before v1.42.0 the active session lived only in the ViewModel and died
 * with the process. Now it is persisted in [LauncherPreferences], and the
 * Focus screen, the hourglass overlay service and the launch-time restore
 * all go through here, so pause / break / resume / stop / finish can never
 * disagree about the accounting. Break and pause time never counts as
 * focus time; studied minutes land on the linked Study Manager entry
 * exactly as before.
 */
object FocusTimerController {

    fun active(context: Context): ActiveFocusSession? =
        LauncherPreferences.getInstance(context).activeFocusSession.value

    /** Starts a session. Returns false when one is already running. */
    fun start(
        context: Context,
        subject: String,
        topic: String,
        minutes: Int,
        studyTaskId: String? = null,
        presetId: String? = null
    ): Boolean {
        val prefs = LauncherPreferences.getInstance(context)
        if (prefs.activeFocusSession.value != null) return false
        val safeMinutes = minutes.coerceIn(1, 480)
        val now = System.currentTimeMillis()
        prefs.saveActiveFocusSession(
            ActiveFocusSession(
                presetId = presetId,
                studyTaskId = studyTaskId,
                subject = subject.trim(),
                topic = topic.trim(),
                totalMinutes = safeMinutes,
                startedAtMillis = now,
                endsAtMillis = now + safeMinutes * 60_000L,
                accumulatedMillis = 0L,
                segmentStartedAtMillis = now
            )
        )
        return true
    }

    fun pause(context: Context) {
        val prefs = LauncherPreferences.getInstance(context)
        val active = prefs.activeFocusSession.value ?: return
        if (!active.isRunning) return
        val now = System.currentTimeMillis()
        prefs.saveActiveFocusSession(
            active.copy(
                accumulatedMillis = active.focusElapsedMillis(now),
                segmentStartedAtMillis = 0L,
                pausedRemainingMillis = active.focusRemainingMillis(now)
            )
        )
    }

    /** Resumes a paused session (not a break — see [endBreak]). */
    fun resume(context: Context) {
        val prefs = LauncherPreferences.getInstance(context)
        val active = prefs.activeFocusSession.value ?: return
        if (!active.isPaused) return
        val now = System.currentTimeMillis()
        val remaining = active.pausedRemainingMillis ?: return
        prefs.saveActiveFocusSession(
            active.copy(
                endsAtMillis = now + remaining,
                pausedRemainingMillis = null,
                segmentStartedAtMillis = now
            )
        )
    }

    /**
     * Starts a break of [minutes] (5 = Short, 10 = Long): the focus timer
     * pauses where it is and the break countdown takes over. Calling it
     * during a break restarts the break at the new length.
     */
    fun startBreak(context: Context, minutes: Int) {
        val prefs = LauncherPreferences.getInstance(context)
        val active = prefs.activeFocusSession.value ?: return
        val now = System.currentTimeMillis()
        val safe = minutes.coerceIn(1, 60)
        prefs.saveActiveFocusSession(
            active.copy(
                accumulatedMillis = active.focusElapsedMillis(now),
                segmentStartedAtMillis = 0L,
                pausedRemainingMillis = active.focusRemainingMillis(now),
                breakEndsAtMillis = now + safe * 60_000L,
                breakTotalMinutes = safe
            )
        )
    }

    /** Ends the break early (or on time) and resumes the focus timer. */
    fun endBreak(context: Context): Boolean {
        val prefs = LauncherPreferences.getInstance(context)
        val active = prefs.activeFocusSession.value ?: return false
        if (!active.isBreak) return false
        val now = System.currentTimeMillis()
        val remaining = active.pausedRemainingMillis ?: 0L
        prefs.saveActiveFocusSession(
            active.copy(
                endsAtMillis = now + remaining,
                pausedRemainingMillis = null,
                segmentStartedAtMillis = now,
                breakEndsAtMillis = 0L,
                breakTotalMinutes = 0
            )
        )
        return true
    }

    /** Stops the session early and records the focus minutes actually spent. */
    fun stop(context: Context) {
        val prefs = LauncherPreferences.getInstance(context)
        val active = prefs.activeFocusSession.value ?: return
        val elapsedMinutes = (active.focusElapsedMillis(System.currentTimeMillis()) / 60_000L).toInt()
        prefs.saveActiveFocusSession(null)
        prefs.setHourglassOn(false)
        if (elapsedMinutes < 1) return
        record(prefs, active, elapsedMinutes, completed = false)
    }

    /**
     * Records the session as completed when its focus time has run out.
     * Returns the finished session, or null when nothing was due — safe to
     * call from several places (screen tick, service tick, launch restore);
     * only the first call records anything.
     */
    fun finishIfDue(context: Context): ActiveFocusSession? {
        val prefs = LauncherPreferences.getInstance(context)
        val active = prefs.activeFocusSession.value ?: return null
        if (!active.isRunning) return null
        if (System.currentTimeMillis() < active.endsAtMillis) return null
        prefs.saveActiveFocusSession(null)
        prefs.setHourglassOn(false)
        record(prefs, active, active.totalMinutes, completed = true)
        return active
    }

    /**
     * Launch-time restore (v1.42.0): a break that ended while the app was
     * dead resumes the focus timer from where it paused (the break is
     * over, the remaining focus time is intact); a focus timer that ran
     * out while dead is recorded as completed. Returns true when a live
     * session remains.
     */
    fun restoreOnLaunch(context: Context): Boolean {
        val prefs = LauncherPreferences.getInstance(context)
        val active = prefs.activeFocusSession.value ?: return false
        val now = System.currentTimeMillis()
        if (active.isBreak && now >= active.breakEndsAtMillis) {
            endBreak(context)
        }
        finishIfDue(context)
        return prefs.activeFocusSession.value != null
    }

    private fun record(
        prefs: LauncherPreferences,
        active: ActiveFocusSession,
        minutes: Int,
        completed: Boolean
    ) {
        prefs.addFocusSession(
            FocusSession(
                presetId = active.presetId,
                studyTaskId = active.studyTaskId,
                subject = active.subject,
                topic = active.topic,
                startedAtMillis = active.startedAtMillis,
                endedAtMillis = System.currentTimeMillis(),
                durationMinutes = minutes,
                completed = completed
            )
        )
        // The minutes land on the linked Study Manager entry, subject/topic-wise.
        active.studyTaskId?.let { prefs.addFocusMinutesToStudyClass(it, minutes) }
    }
}
