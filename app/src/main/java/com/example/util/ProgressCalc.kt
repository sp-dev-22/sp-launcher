package com.example.util

import com.example.data.model.AlertItem
import com.example.data.model.FlashcardItem
import com.example.data.model.FocusSession
import com.example.data.model.StudyClass
import com.example.data.model.TaskItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The 7-day progress arithmetic (v1.22.0), free of Android types so it can be
 * unit tested. One day's progress is always "done / total" per category:
 *
 * - Checklist: items due that day (or completed that day). An item completed
 *   on a day counts as done for that day; its due date, when it has one, puts
 *   it in the total for that day.
 * - Study tasks: classes with a deadline that day (or completed that day).
 *   A class loses its deadline when it is completed, so a completed class only
 *   ever adds to the numerator of its completion day — the denominator for a
 *   past day can therefore be smaller than the day really had.
 * - Alerts: alerts have no done flag, so progress means "reminder fired / total
 *   reminders that day" — a reminder in the past counts as fired.
 * - Checklist (wider count): every item, not just due-dated ones — completed
 *   that day, out of the items due or completed that day, plus today's undated
 *   pending items. This is the number the Progress Bars card shows.
 * - Study popups: cards mastered that day, out of the cards due or mastered
 *   that day (a card with no next-due date counts as due today).
 * (v1.28.0: "Tasks" and "Checklist" were the same list under two names, so
 * the UI shows one "Checklist" bar now. [taskProgress] and the [ProgressDay]
 * `tasks` field are kept — they still measure that same list, and
 * `ProgressCalcTest` asserts on them — but nothing on screen reads them any
 * more; [checklistProgress] is the row the card shows.)
 *
 * Days are local calendar days ([DailyFocus.epochDay]); the week is today, the
 * three days before it and the three days after it.
 */
object ProgressCalc {

    /** One category's progress on one day. */
    data class DayProgress(val done: Int, val total: Int) {
        val fraction: Float get() = if (total <= 0) 0f else done.toFloat() / total.toFloat()
    }

    /** All five categories for one day, plus Focus (v1.25.0). */
    data class ProgressDay(
        val epochDay: Long,
        /** -3..+3, 0 = today. */
        val offset: Int,
        /** A millis inside this day (local noon), for formatting the date. */
        val sampleMillis: Long,
        val tasks: DayProgress,
        val study: DayProgress,
        val alerts: DayProgress,
        val checklist: DayProgress,
        val popups: DayProgress,
        /** Focus sessions: completed that day / started that day. */
        val focus: DayProgress = DayProgress(0, 0),
        /** Focus minutes actually spent that day (completed sessions only). */
        val focusMinutes: Int = 0
    ) {
        /** "Aaj", "Kal", "2 din pehle", "3 din baad" — the chip the pager shows. */
        val label: String get() = dayLabel(offset, epochDay)
    }

    fun dayLabel(offset: Int, epochDay: Long): String = when (offset) {
        0 -> "Today"
        -1 -> "Yesterday"
        1 -> "Tomorrow"
        in -3..-1 -> "${-offset} days ago"
        in 2..3 -> "in $offset days"
        else -> SimpleDateFormat("d MMM", Locale.getDefault())
            .format(Date(epochDay * 86_400_000L))
    }

    /**
     * The seven days around [now]: -3, -2, -1, today, +1, +2, +3.
     * [allClasses] is every [StudyClass] in the Study Manager tree, flattened.
     */
    fun computeWeek(
        tasks: List<TaskItem>,
        allClasses: List<StudyClass>,
        alerts: List<AlertItem>,
        cards: List<FlashcardItem>,
        now: Long = System.currentTimeMillis(),
        sessions: List<FocusSession> = emptyList()
    ): List<ProgressDay> {
        val today = DailyFocus.epochDay(now)
        return (-3..3).map { offset ->
            val day = today + offset
            val sample = java.util.Calendar.getInstance().apply {
                timeInMillis = now
                add(java.util.Calendar.DAY_OF_YEAR, offset)
            }.timeInMillis
            ProgressDay(
                epochDay = day,
                offset = offset,
                sampleMillis = sample,
                tasks = taskProgress(tasks, day),
                study = studyProgress(allClasses, day),
                alerts = alertProgress(alerts, day, now),
                checklist = checklistProgress(tasks, day),
                popups = popupProgress(cards, day),
                focus = focusProgress(sessions, day),
                focusMinutes = focusMinutes(sessions, day)
            )
        }
    }

    /** Focus sessions: completed that day, out of the sessions started that day. */
    fun focusProgress(sessions: List<FocusSession>, day: Long): DayProgress {
        var done = 0
        var total = 0
        for (session in sessions) {
            val startedDay = DailyFocus.epochDay(session.startedAtMillis)
            val endedDay = session.endedAtMillis?.let { DailyFocus.epochDay(it) }
            if (startedDay == day) total++
            if (session.completed && endedDay == day) done++
        }
        return DayProgress(done, total)
    }

    /** Focus minutes spent that day (completed sessions ending that day). */
    fun focusMinutes(sessions: List<FocusSession>, day: Long): Int {
        var minutes = 0
        for (session in sessions) {
            val endedDay = session.endedAtMillis?.let { DailyFocus.epochDay(it) }
            if (session.completed && endedDay == day) minutes += session.durationMinutes
        }
        return minutes
    }

    // ------------------------------------------------------------- per category

    fun taskProgress(tasks: List<TaskItem>, day: Long): DayProgress {
        var done = 0
        var total = 0
        for (task in tasks) {
            val dueDay = task.dueMillis?.let { DailyFocus.epochDay(it) }
            val doneDay = task.completedAtMillis?.let { DailyFocus.epochDay(it) }
            val isDoneToday = doneDay == day || (task.isCompleted && dueDay == day)
            if (dueDay == day || doneDay == day) {
                total++
                if (isDoneToday) done++
            }
        }
        return DayProgress(done, total)
    }

    fun studyProgress(classes: List<StudyClass>, day: Long): DayProgress {
        var done = 0
        var total = 0
        for (clazz in classes) {
            val dueDay = clazz.deadlineMillis?.let { DailyFocus.epochDay(it) }
            val doneDay = clazz.completedAtMillis?.let { DailyFocus.epochDay(it) }
            if (dueDay == day || doneDay == day) {
                total++
                if (doneDay == day) done++
            }
        }
        return DayProgress(done, total)
    }

    fun alertProgress(alerts: List<AlertItem>, day: Long, now: Long): DayProgress {
        var done = 0
        var total = 0
        for (alert in alerts) {
            val reminder = alert.reminderMillis ?: continue
            if (DailyFocus.epochDay(reminder) == day) {
                total++
                if (reminder <= now) done++
            }
        }
        return DayProgress(done, total)
    }

    fun checklistProgress(tasks: List<TaskItem>, day: Long): DayProgress {
        val today = DailyFocus.epochDay(System.currentTimeMillis())
        var done = 0
        var total = 0
        for (task in tasks) {
            val dueDay = task.dueMillis?.let { DailyFocus.epochDay(it) }
            val doneDay = task.completedAtMillis?.let { DailyFocus.epochDay(it) }
            // Today's undated pending tasks belong to today's checklist too.
            val countsToday = day == today && !task.isCompleted && task.dueMillis == null
            if (dueDay == day || doneDay == day || countsToday) {
                total++
                if (doneDay == day || (task.isCompleted && dueDay == day)) done++
            }
        }
        return DayProgress(done, total)
    }

    fun popupProgress(cards: List<FlashcardItem>, day: Long): DayProgress {
        val today = DailyFocus.epochDay(System.currentTimeMillis())
        var done = 0
        var total = 0
        for (card in cards) {
            val dueDay = card.nextDueMillis?.let { DailyFocus.epochDay(it) }
            val masteredDay = card.masteredAtMillis?.let { DailyFocus.epochDay(it) }
            // No next-due date and not mastered yet: due today.
            val countsToday = day == today && card.nextDueMillis == null && !card.locked
            if (dueDay == day || masteredDay == day || countsToday) {
                total++
                if (masteredDay == day) done++
            }
        }
        return DayProgress(done, total)
    }
}
