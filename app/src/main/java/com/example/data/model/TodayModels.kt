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

/* TodayModels.kt — MovieReward only.
 *
 * v1.25.0: the old FocusSession (v1.19.4 Today focus timer) lived here but
 * was never used anywhere — the Today feature stores its focus state as
 * primitives (saveFocus(taskId, endsAtMillis, minutes)) and nothing ever
 * constructed this class. It clashed with the Focus app's own FocusSession
 * (FocusModels.kt), which broke the build (Redeclaration), so it is gone.
 * Focus sessions now live only in FocusModels.kt.
 */
