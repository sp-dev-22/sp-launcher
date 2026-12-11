package com.example

import com.example.data.model.AlertItem
import com.example.data.model.FlashcardItem
import com.example.data.model.StudyClass
import com.example.data.model.TaskItem
import com.example.util.DailyFocus
import com.example.util.ProgressCalc
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

/**
 * The 7-day progress arithmetic (v1.22.0), checked without an emulator.
 */
class ProgressCalcTest {

    private fun millisOf(year: Int, month: Int, day: Int, hour: Int = 12): Long {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, month - 1, day, hour, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    @Test
    fun week_hasSevenDaysAroundToday() {
        val now = millisOf(2026, 12, 1)
        val week = ProgressCalc.computeWeek(emptyList(), emptyList(), emptyList(), emptyList(), now)
        assertEquals(7, week.size)
        assertEquals(listOf(-3, -2, -1, 0, 1, 2, 3), week.map { it.offset })
        assertEquals(DailyFocus.epochDay(now), week[3].epochDay)
        assertEquals("Today", week[3].label)
    }

    @Test
    fun tasks_countDueAndCompletedOnTheirDay() {
        val today = millisOf(2026, 12, 1)
        val yesterday = millisOf(2026, 11, 30)
        val tasks = listOf(
            TaskItem(text = "Done today", isCompleted = true, dueMillis = today, completedAtMillis = today),
            TaskItem(text = "Pending today", dueMillis = today),
            TaskItem(text = "Done yesterday", isCompleted = true, dueMillis = yesterday, completedAtMillis = yesterday)
        )
        val todayDay = DailyFocus.epochDay(today)
        val yesterdayDay = DailyFocus.epochDay(yesterday)
        assertEquals(ProgressCalc.DayProgress(1, 2), ProgressCalc.taskProgress(tasks, todayDay))
        assertEquals(ProgressCalc.DayProgress(1, 1), ProgressCalc.taskProgress(tasks, yesterdayDay))
    }

    @Test
    fun study_countsDeadlineAndCompletionDays() {
        val today = millisOf(2026, 12, 1)
        val tomorrow = millisOf(2026, 12, 2)
        val classes = listOf(
            StudyClass(name = "Done", isCompleted = true, completedAtMillis = today),
            StudyClass(name = "Due tomorrow", deadlineMillis = tomorrow)
        )
        val todayDay = DailyFocus.epochDay(today)
        val tomorrowDay = DailyFocus.epochDay(tomorrow)
        assertEquals(ProgressCalc.DayProgress(1, 1), ProgressCalc.studyProgress(classes, todayDay))
        assertEquals(ProgressCalc.DayProgress(0, 1), ProgressCalc.studyProgress(classes, tomorrowDay))
    }

    @Test
    fun alerts_countFiredReminders() {
        val now = millisOf(2026, 12, 1, 15)
        val today = millisOf(2026, 12, 1, 10)
        val future = millisOf(2026, 12, 3, 10)
        val alerts = listOf(
            AlertItem(title = "Fired", content = "", reminderMillis = today),
            AlertItem(title = "Later", content = "", reminderMillis = future)
        )
        assertEquals(
            ProgressCalc.DayProgress(1, 1),
            ProgressCalc.alertProgress(alerts, DailyFocus.epochDay(today), now)
        )
        assertEquals(
            ProgressCalc.DayProgress(0, 1),
            ProgressCalc.alertProgress(alerts, DailyFocus.epochDay(future), now)
        )
    }

    @Test
    fun popups_countMasteredAndDue() {
        val today = millisOf(2026, 12, 1)
        val cards = listOf(
            FlashcardItem(front = "Q1", back = "A1", locked = true, masteredAtMillis = today),
            FlashcardItem(front = "Q2", back = "A2", nextDueMillis = today)
        )
        val day = DailyFocus.epochDay(today)
        assertEquals(ProgressCalc.DayProgress(1, 2), ProgressCalc.popupProgress(cards, day))
    }
}
