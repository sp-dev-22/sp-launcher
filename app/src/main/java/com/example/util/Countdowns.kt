package com.example.util

import com.example.data.model.AlertItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * The countdown arithmetic (v1.21.0), free of Android types so it can be unit
 * tested. A countdown is a whole-day difference: the day of the target minus
 * today, in the local timezone.
 *
 * v1.29.0: the standalone Countdowns feature is merged into Alerts — a
 * countdown is now an [AlertItem] with [AlertItem.targetDateMillis] set
 * (local midnight of the target day). The old item-based overloads are
 * gone; the millis overloads below are what Alerts reuses.
 */
object Countdowns {

    /** Whole days from today to the target day: 0 = today, 3 = three days away, -2 = two days ago. */
    fun daysLeft(targetMillis: Long, now: Long = System.currentTimeMillis()): Long =
        DailyFocus.epochDay(targetMillis) - DailyFocus.epochDay(now)

    /** Whole days from today to the alert's target date, or null when it has none. */
    fun daysLeft(alert: AlertItem, now: Long = System.currentTimeMillis()): Long? =
        alert.targetDateMillis?.let { daysLeft(it, now) }

    fun isPast(targetMillis: Long, now: Long = System.currentTimeMillis()): Boolean =
        daysLeft(targetMillis, now) < 0

    /**
     * The short line the Alerts card shows: "Aaj hai", "Kal", "12 din baaki",
     * "Kal beet gaya", "3 din pehle beet gaya".
     */
    fun label(days: Long): String = when {
        days == 0L -> "Aaj hai"
        days == 1L -> "Kal"
        days > 1L -> "$days din baaki"
        days == -1L -> "Kal beet gaya"
        else -> "${-days} din pehle beet gaya"
    }

    fun label(targetMillis: Long, now: Long = System.currentTimeMillis()): String =
        label(daysLeft(targetMillis, now))

    /**
     * Nearest target date first for the Alerts list, finished ones last,
     * alerts without a target date after all dated ones.
     */
    fun sortForHome(list: List<AlertItem>, now: Long = System.currentTimeMillis()): List<AlertItem> =
        list.sortedWith(
            compareBy<AlertItem> { it.targetDateMillis == null }
                .thenBy { it.targetDateMillis?.let { t -> isPast(t, now) } ?: false }
                .thenBy { it.targetDateMillis ?: Long.MAX_VALUE }
        )
}

/** Date text the countdown screens and the AI parser both use. */
object DateText {

    private val DISPLAY = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH)

    /**
     * Reads a typed date and returns local midnight of that day.
     *
     * Accepts `dd/mm/yyyy`, `dd-mm-yyyy`, `dd.mm.yyyy` and `yyyy-mm-dd` — the three
     * orders people actually type. Returns null for anything else, including
     * impossible days such as 31/02.
     */
    fun parseLocalDate(raw: String): Long? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val parts = text.split('/', '-', '.', ' ').filter { it.isNotBlank() }
        if (parts.size < 3) return null
        val first = parts[0].toIntOrNull() ?: return null
        val second = parts[1].toIntOrNull() ?: return null
        val third = parts[2].toIntOrNull() ?: return null

        val year: Int
        val month: Int
        val day: Int
        if (parts[0].length == 4) {
            year = first; month = second; day = third
        } else {
            day = first; month = second; year = third
        }
        if (year < 1900 || year > 2200) return null
        if (month !in 1..12) return null
        if (day !in 1..31) return null

        val cal = Calendar.getInstance()
        cal.isLenient = false
        return try {
            cal.set(year, month - 1, day, 0, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        } catch (_: Exception) {
            null
        }
    }

    /** "15/03/2027" — the shape the date field asks for. */
    fun short(millis: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        return "%02d/%02d/%04d".format(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )
    }

    /** "15 Mar 2027" — for lists and cards. */
    fun pretty(millis: Long): String = DISPLAY.format(java.util.Date(millis))

    /** Local midnight today, the anchor the quick-pick chips count from. */
    fun todayMidnight(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** Local midnight [days] days from today (negative goes back). */
    fun daysFromToday(days: Int, now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = todayMidnight(now)
        cal.add(Calendar.DAY_OF_MONTH, days)
        return cal.timeInMillis
    }

    /** "dd/MM/yyyy HH:mm" for the chat timestamps. */
    fun stamp(millis: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        return "%02d/%02d %02d:%02d".format(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
    }
}
