package com.example.util

import com.example.data.model.MovieReward
import java.util.Calendar
import kotlin.random.Random

/**
 * The daily-routine arithmetic for "Aaj ka Task" (v1.19.4), deliberately free of
 * Android types so it can be unit tested (see `DailyFocusTest`).
 *
 * The rules, in one place:
 * - a "day" is a local calendar day, keyed as "yyyy-MM-dd";
 * - the streak grows when today's tasks are all done, and breaks — but the old
 *   best record is never lost — when a day goes by without them;
 * - a comedy reward never repeats within 7 days.
 */
object DailyFocus {

    private const val DAY_MS = 86_400_000L

    /** How many days a film must rest before it can be handed out again. */
    const val MOVIE_REST_DAYS = 7L

    /** The local calendar day [millis] falls on, as a day number. */
    fun epochDay(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        val offset = cal.get(Calendar.ZONE_OFFSET) + cal.get(Calendar.DST_OFFSET)
        return Math.floorDiv(millis + offset, DAY_MS)
    }

    /** The local day of [millis] as "yyyy-MM-dd" — the key every stored day uses. */
    fun dayKey(millis: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(year, month, day)
    }

    /** Reads a "yyyy-MM-dd" key back into a day number. Null for anything malformed. */
    fun dayKeyToEpochDay(key: String?): Long? {
        if (key.isNullOrBlank()) return null
        val parts = key.split("-")
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance()
        cal.clear()
        // Noon, so a DST change can never push the timestamp into another day.
        cal.set(year, month - 1, day, 12, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return epochDay(cal.timeInMillis)
    }

    /** Whole days from [fromKey] to [toKey]; null when either key cannot be read. */
    fun daysBetween(fromKey: String?, toKey: String): Long? {
        val from = dayKeyToEpochDay(fromKey) ?: return null
        val to = dayKeyToEpochDay(toKey) ?: return null
        return to - from
    }

    /**
     * The streak after today's tasks are all done.
     *
     * Already counted today → unchanged. Yesterday was counted → one more.
     * Anything else (a gap, or no history at all) → a fresh streak of 1.
     */
    fun nextStreak(lastCompletedDay: String?, streak: Int, today: String): Int {
        if (lastCompletedDay == today) return streak.coerceAtLeast(1)
        val gap = daysBetween(lastCompletedDay, today) ?: return 1
        return if (gap == 1L) streak.coerceAtLeast(0) + 1 else 1
    }

    /**
     * The streak to *show*. A streak survives until a whole day is missed: done
     * today or yesterday still counts, anything older has broken — and the best
     * record is kept separately, so the old high score stays visible.
     */
    fun effectiveStreak(lastCompletedDay: String?, streak: Int, today: String): Int {
        if (streak <= 0) return 0
        val gap = daysBetween(lastCompletedDay, today) ?: return 0
        return if (gap == 0L || gap == 1L) streak else 0
    }

    /**
     * Picks a film index for a reward, never one handed out in the last
     * [MOVIE_REST_DAYS] days. If every film has been used that recently (a short
     * list, or a very busy week) it falls back to the one that has rested longest,
     * so a reward always arrives.
     */
    fun pickMovieIndex(
        count: Int,
        history: List<MovieReward>,
        today: String,
        random: Random = Random.Default
    ): Int {
        if (count <= 0) return 0
        val lastUsed = HashMap<Int, Long>()
        for (reward in history) {
            if (reward.index !in 0 until count) continue
            val gap = daysBetween(reward.dayKey, today) ?: continue
            val previous = lastUsed[reward.index]
            if (previous == null || gap < previous) lastUsed[reward.index] = gap
        }
        val rested = (0 until count).filter { index ->
            val gap = lastUsed[index] ?: return@filter true
            gap >= MOVIE_REST_DAYS
        }
        if (rested.isNotEmpty()) return rested[random.nextInt(rested.size)]
        val longestRest = (0 until count).maxByOrNull { lastUsed[it] ?: Long.MAX_VALUE } ?: 0
        return longestRest
    }

    /**
     * The next time the clock shows [minutesOfDay] (minutes after local midnight),
     * as epoch millis — today if that is still ahead, otherwise tomorrow.
     */
    fun nextOccurrence(minutesOfDay: Int, now: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(Calendar.HOUR_OF_DAY, (minutesOfDay / 60).coerceIn(0, 23))
        cal.set(Calendar.MINUTE, (minutesOfDay % 60).coerceIn(0, 59))
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    /** A countdown as "12:34", or "1:02:03" once it passes an hour. */
    fun formatRemaining(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    /** "Aaj 2/3 pure" — the one line Home shows. */
    fun progressLine(done: Int, total: Int): String =
        if (total <= 0) "No checklist item picked for today" else "Today $done/$total done"
}
