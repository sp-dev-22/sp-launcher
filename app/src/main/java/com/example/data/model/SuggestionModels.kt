package com.example.data.model

/**
 * Smart App Suggestion (v1.27.0): the 3rd Favorites row, "SUGGESTED FOR
 * YOU", 5 slots. Rows 1 and 2 never move — only this row changes.
 *
 * Everything is offline and local-only: launch history is a per-package,
 * per-hour count stored in SharedPreferences, and it never leaves the
 * phone. No UsageStats, no new permission — only launches made through
 * this launcher itself are recorded, so apps opened elsewhere are simply
 * not counted.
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
