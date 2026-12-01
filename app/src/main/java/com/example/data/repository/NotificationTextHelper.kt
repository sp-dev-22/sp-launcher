package com.example.data.repository

import com.example.data.model.NotificationTextSet
import java.util.Calendar

/**
 * Resolves the text of one notification (v1.25.0): the stored default +
 * alternates for its kind, picked by rotation, or the old hard-coded text
 * when nothing is set for that kind.
 *
 * Rotation: the day and the 6-hour slot of the day pick the index, so the
 * same notification reads differently morning / afternoon / evening / night
 * and again the next day — deterministically, so two receivers firing in the
 * same slot agree on the text. "{title}" in a variant is replaced with the
 * item the notification is about.
 */
object NotificationTextHelper {

    /** One 6-hour slot: 0 = night, 1 = morning, 2 = afternoon, 3 = evening. */
    fun slotIndex(now: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val day = cal.get(Calendar.DAY_OF_YEAR) + cal.get(Calendar.YEAR) * 366
        val slot = cal.get(Calendar.HOUR_OF_DAY) / 6
        return day * 4 + slot
    }

    /** Resolves [kind] against the stored sets, falling back to [fallback]. */
    fun resolve(
        prefs: LauncherPreferences,
        kind: String,
        fallback: String,
        title: String = "",
        now: Long = System.currentTimeMillis()
    ): String = resolveSets(prefs.notificationTextSet(kind), fallback, title, now)

    /**
     * Tries each kind in order and uses the first one that has a text set —
     * the Checklist is the task list, so a task reminder first looks at its
     * own kind, then at the checklist kind.
     */
    fun resolveAny(
        prefs: LauncherPreferences,
        kinds: List<String>,
        fallback: String,
        title: String = "",
        now: Long = System.currentTimeMillis()
    ): String {
        for (kind in kinds) {
            val set = prefs.notificationTextSet(kind)
            if (set != null && (set.defaultText.isNotBlank() || set.variants.any { it.isNotBlank() })) {
                return resolveSets(set, fallback, title, now)
            }
        }
        return fallback
    }

    private fun resolveSets(
        set: NotificationTextSet?,
        fallback: String,
        title: String,
        now: Long
    ): String {
        if (set == null) return fallback
        val options = (listOf(set.defaultText) + set.variants)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (options.isEmpty()) return fallback
        val picked = options[(slotIndex(now) % options.size).let { if (it < 0) it + options.size else it }]
        return picked.replace("{title}", title)
    }
}
