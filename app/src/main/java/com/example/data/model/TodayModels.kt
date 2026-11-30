package com.example.data.model

/**
 * One comedy film handed out as a reward (v1.19.4).
 *
 * [index] points into [ComedyMovies.ALL] rather than copying the film, so the
 * stored history stays tiny and a fixed typo in the list still reaches old
 * entries. [dayKey] is the local day ("yyyy-MM-dd") the film was unlocked on —
 * that is what the "same film not twice in a week" rule reads.
 */
data class MovieReward(
    val index: Int,
    val dayKey: String,
    val unlockedAtMillis: Long
)

/**
 * A focus timer running on one of today's tasks (v1.19.4).
 *
 * Only the end time is stored, never a ticking counter: the countdown is
 * recomputed from the clock, so it survives the app being closed, the phone
 * sleeping, or a reboot — and an alarm at [endsAtMillis] rings when it is done.
 */
data class FocusSession(
    val taskId: String,
    val endsAtMillis: Long,
    val minutes: Int
) {
    fun remainingMillis(now: Long = System.currentTimeMillis()): Long =
        (endsAtMillis - now).coerceAtLeast(0L)

    fun isFinished(now: Long = System.currentTimeMillis()): Boolean = endsAtMillis <= now
}
