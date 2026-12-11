package com.example

import com.example.util.SystemAlerts
import com.example.util.SystemWidgets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.38.0 (§21/§33): update version compare + widget list round-trip. */
class SystemAlertsTest {

    @Test
    fun `newer version detection`() {
        assertTrue(SystemAlerts.isNewer("1.38.0", "1.37.0"))
        assertTrue(SystemAlerts.isNewer("1.38.1", "1.38.0"))
        assertTrue(SystemAlerts.isNewer("2.0.0", "1.99.9"))
        assertFalse(SystemAlerts.isNewer("1.38.0", "1.38.0"))
        assertFalse(SystemAlerts.isNewer("1.37.0", "1.38.0"))
    }

    @Test
    fun `system widgets json round trip and stale entries`() {
        val list = listOf(
            SystemWidgets.Added(7, "com.example.clock", "com.example.clock.Widget"),
            SystemWidgets.Added(9, "com.example.weather", "com.example.weather.Widget")
        )
        assertEquals(list, SystemWidgets.parse(SystemWidgets.serialize(list)))
        assertEquals(emptyList<SystemWidgets.Added>(), SystemWidgets.parse("not json"))
        assertEquals(emptyList<SystemWidgets.Added>(), SystemWidgets.parse("[]"))
    }
}
