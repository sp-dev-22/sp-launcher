package com.example.data.model

/**
 * Smart App Suggestion (v1.27.0, real UsageStats from v1.28.0): the 3rd
 * Favorites row, "SUGGESTED FOR YOU", 5 slots. Rows 1 and 2 never move —
 * only this row changes.
 *
 * v1.27.0 scored only launches made through this launcher itself
 * (per-package, per-hour counts in SharedPreferences) — apps opened
 * anywhere else were never counted, so the row looked dead. v1.28.0
 * scores real usage instead: [android.app.usage.UsageStatsManager]
 * foreground time over the last 7 days (needs the Usage Access system
 * permission, granted in system settings — the launcher asks for it from
 * Settings > Smart Suggestions). Everything stays offline and local-only:
 * usage stats are read on the phone and never leave it.
 *
 * The v1.27.0 launch-history counts are still stored (and still travel in
 * the user's own backup) but no longer drive Auto scoring.
 */

/** How the suggestion row picks its 5 apps. Auto is the default. */
enum class SuggestionMode { AUTO, MANUAL }

/**
 * One manual time window: between [startMinutes] and [endMinutes]
 * (minutes since midnight, start < end, same day) suggest these
 * [packages], in this order. At most 5 packages — the row has 5 slots.
 */
data class ManualSuggestionWindow(
    val id: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val packages: List<String>
)

/** One launch-history bucket: [packageName] opened [count] times in [hour] (0-23). */
data class SuggestionLaunchCount(
    val packageName: String,
    val hour: Int,
    val count: Int
)

/** One slot of the suggestion row: the app, plus whether it is a hidden app (frozen). */
data class SuggestionItem(
    val app: AppInfo,
    val hidden: Boolean
)
