package com.example

import com.example.data.model.AlertItem
import com.example.util.Countdowns
import com.example.util.DateText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

/**
 * The countdown arithmetic and date reading (v1.21.0), checked without an
 * emulator — [Countdowns] and [DateText] are Android-free on purpose.
 *
 * v1.29.0: countdowns are alerts with a target date, so the sort test uses
 * [AlertItem]s and the days/label tests use the millis overloads.
 */
class CountdownsTest {

    private fun millisOf(year: Int, month: Int, day: Int, hour: Int = 12): Long {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, month - 1, day, hour, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun alert(title: String, targetMillis: Long?) =
        AlertItem(title = title, content = "", targetDateMillis = targetMillis)

    @Test
    fun daysLeft_countsWholeDays() {
        val now = millisOf(2026, 11, 30)
        assertEquals(0L, Countdowns.daysLeft(millisOf(2026, 11, 30), now))
        assertEquals(1L, Countdowns.daysLeft(millisOf(2026, 12, 1), now))
        assertEquals(12L, Countdowns.daysLeft(millisOf(2026, 12, 12), now))
        assertEquals(-1L, Countdowns.daysLeft(millisOf(2026, 11, 29), now))
    }

    @Test
    fun label_readsNaturally() {
        assertEquals("Aaj hai", Countdowns.label(0))
        assertEquals("Kal", Countdowns.label(1))
        assertEquals("12 din baaki", Countdowns.label(12))
        assertEquals("Kal beet gaya", Countdowns.label(-1))
        assertEquals("3 din pehle beet gaya", Countdowns.label(-3))
    }

    @Test
    fun sortForHome_putsTheNearestFirstAndFinishedLast() {
        val now = millisOf(2026, 11, 30)
        val list = listOf(
            alert("Old", millisOf(2026, 11, 1)),
            alert("Far", millisOf(2027, 3, 15)),
            alert("Near", millisOf(2026, 12, 2)),
            alert("No date", null)
        )
        val sorted = Countdowns.sortForHome(list, now).map { it.title }
        assertEquals(listOf("Near", "Far", "Old", "No date"), sorted)
    }

    @Test
    fun parseLocalDate_readsTheThreeOrdersPeopleType() {
        val expected = millisOf(2027, 3, 15, 0)
        assertEquals(expected, DateText.parseLocalDate("15/03/2027"))
        assertEquals(expected, DateText.parseLocalDate("15-03-2027"))
        assertEquals(expected, DateText.parseLocalDate("2027-03-15"))
        assertEquals(expected, DateText.parseLocalDate(" 15.3.2027 "))
    }

    @Test
    fun parseLocalDate_rejectsImpossibleDatesAndGarbage() {
        assertNull(DateText.parseLocalDate("31/02/2027"))
        assertNull(DateText.parseLocalDate("hello"))
        assertNull(DateText.parseLocalDate(""))
        assertNull(DateText.parseLocalDate("15/13/2027"))
        assertNull(DateText.parseLocalDate("15/03/1820"))
    }

    @Test
    fun short_roundTripsThroughParse() {
        val millis = millisOf(2027, 3, 15, 0)
        assertEquals(millis, DateText.parseLocalDate(DateText.short(millis)))
    }
}
