package com.example

import com.example.data.model.MovieReward
import com.example.util.DailyFocus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import kotlin.random.Random

/**
 * The "Aaj ka Task" rules, checked without an emulator. [DailyFocus] is
 * deliberately Android-free so these run as plain JVM tests.
 */
class DailyFocusTest {

    private fun millisOf(year: Int, month: Int, day: Int, hour: Int = 12): Long {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, month - 1, day, hour, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    @Test
    fun dayKey_isTheLocalCalendarDay() {
        assertEquals("2026-11-30", DailyFocus.dayKey(millisOf(2026, 11, 30)))
        assertEquals("2026-01-01", DailyFocus.dayKey(millisOf(2026, 1, 1, 0)))
    }

    @Test
    fun dayKeyToEpochDay_readsBackWhatDayKeyWrote() {
        val key = DailyFocus.dayKey(millisOf(2026, 11, 30))
        val epochDay = DailyFocus.dayKeyToEpochDay(key) ?: -1L
        assertEquals(DailyFocus.epochDay(millisOf(2026, 11, 30)), epochDay)
    }

    @Test
    fun dayKeyToEpochDay_rejectsJunk() {
        assertNull(DailyFocus.dayKeyToEpochDay(""))
        assertNull(DailyFocus.dayKeyToEpochDay(null))
        assertNull(DailyFocus.dayKeyToEpochDay("2026-13-01"))
        assertNull(DailyFocus.dayKeyToEpochDay("not-a-day"))
    }

    @Test
    fun daysBetween_countsWholeCalendarDays() {
        assertEquals(1L, DailyFocus.daysBetween("2026-11-29", "2026-11-30") ?: -1L)
        assertEquals(7L, DailyFocus.daysBetween("2026-11-23", "2026-11-30") ?: -1L)
        assertNull(DailyFocus.daysBetween(null, "2026-11-30"))
    }

    @Test
    fun nextStreak_startsAtOneOnTheFirstFinishedDay() {
        assertEquals(1, DailyFocus.nextStreak(null, 0, "2026-11-30"))
        assertEquals(1, DailyFocus.nextStreak("", 0, "2026-11-30"))
    }

    @Test
    fun nextStreak_growsOnAConsecutiveDay() {
        assertEquals(5, DailyFocus.nextStreak("2026-11-29", 4, "2026-11-30"))
    }

    @Test
    fun nextStreak_restartsAfterAGap() {
        assertEquals(1, DailyFocus.nextStreak("2026-11-27", 9, "2026-11-30"))
    }

    @Test
    fun nextStreak_doesNotDoubleCountTheSameDay() {
        assertEquals(4, DailyFocus.nextStreak("2026-11-30", 4, "2026-11-30"))
    }

    @Test
    fun effectiveStreak_survivesUntilAWholeDayIsMissed() {
        assertEquals(6, DailyFocus.effectiveStreak("2026-11-30", 6, "2026-11-30"))
        // Yesterday still counts: today is not over yet.
        assertEquals(6, DailyFocus.effectiveStreak("2026-11-29", 6, "2026-11-30"))
        // Two days ago: the streak has broken.
        assertEquals(0, DailyFocus.effectiveStreak("2026-11-28", 6, "2026-11-30"))
        assertEquals(0, DailyFocus.effectiveStreak(null, 6, "2026-11-30"))
    }

    @Test
    fun pickMovieIndex_neverRepeatsAFilmWithinTheWeek() {
        val today = "2026-11-30"
        val history = listOf(
            MovieReward(index = 3, dayKey = "2026-11-29", unlockedAtMillis = 1L),
            MovieReward(index = 7, dayKey = "2026-11-26", unlockedAtMillis = 2L)
        )
        // Both films are inside the seven-day rest window, so neither may come back.
        repeat(50) {
            val index = DailyFocus.pickMovieIndex(10, history, today, Random(it))
            assertNotEquals(3, index)
            assertNotEquals(7, index)
            assertTrue(index in 0 until 10)
        }
    }

    @Test
    fun pickMovieIndex_allowsAFilmThatRestedAWeek() {
        val today = "2026-11-30"
        // Only film 0 exists, and its last use was exactly seven days ago.
        val history = listOf(MovieReward(index = 0, dayKey = "2026-11-23", unlockedAtMillis = 1L))
        repeat(20) {
            assertEquals(0, DailyFocus.pickMovieIndex(1, history, today, Random(it)))
        }
    }

    @Test
    fun pickMovieIndex_fallsBackToTheLongestRestedFilm() {
        val today = "2026-11-30"
        // Two films, both used yesterday — every choice is blocked, so the oldest use wins.
        val history = listOf(
            MovieReward(index = 0, dayKey = "2026-11-29", unlockedAtMillis = 1L),
            MovieReward(index = 1, dayKey = "2026-11-28", unlockedAtMillis = 2L)
        )
        assertEquals(1, DailyFocus.pickMovieIndex(2, history, today, Random(1)))
    }

    @Test
    fun pickMovieIndex_isSafeWithAnEmptyList() {
        assertEquals(0, DailyFocus.pickMovieIndex(0, emptyList(), "2026-11-30"))
    }

    @Test
    fun nextOccurrence_isTodayWhenStillAhead() {
        val now = millisOf(2026, 11, 30, 7)
        val next = DailyFocus.nextOccurrence(8 * 60 + 30, now)
        val cal = Calendar.getInstance().apply { timeInMillis = next }
        assertEquals(30, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))
    }

    @Test
    fun nextOccurrence_rollsToTomorrowWhenAlreadyPassed() {
        val now = millisOf(2026, 11, 30, 21)
        val next = DailyFocus.nextOccurrence(19 * 60, now)
        val cal = Calendar.getInstance().apply { timeInMillis = next }
        assertEquals(1, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(19, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, cal.get(Calendar.MINUTE))
    }

    @Test
    fun formatRemaining_readsLikeAClock() {
        assertEquals("00:00", DailyFocus.formatRemaining(0L))
        assertEquals("00:09", DailyFocus.formatRemaining(9_000L))
        assertEquals("12:34", DailyFocus.formatRemaining(754_000L))
        assertEquals("1:00:00", DailyFocus.formatRemaining(3_600_000L))
        // A negative value (clock skew) never shows a minus sign.
        assertEquals("00:00", DailyFocus.formatRemaining(-5_000L))
    }

    @Test
    fun progressLine_isTheOneLineHomeShows() {
        assertEquals("Today 2/3 done", DailyFocus.progressLine(2, 3))
        assertEquals("No checklist item picked for today", DailyFocus.progressLine(0, 0))
    }
}
