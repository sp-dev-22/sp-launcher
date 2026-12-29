package com.example

import com.example.util.AppLock
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class AppLockTest {

    @Test
    fun newHashIsSaltedAndVerifies() {
        val first = AppLock.hashPin("2468")
        val second = AppLock.hashPin("2468")

        assertTrue(first.startsWith("v2:"))
        assertFalse(first == second)
        assertTrue(AppLock.pinMatches("2468", first))
        assertFalse(AppLock.pinMatches("2469", first))
        assertFalse(AppLock.needsUpgrade(first))
    }

    @Test
    fun legacySha256HashStillVerifiesAndNeedsUpgrade() {
        val legacy = MessageDigest.getInstance("SHA-256")
            .digest("2468".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        assertTrue(AppLock.pinMatches("2468", legacy))
        assertFalse(AppLock.pinMatches("2469", legacy))
        assertTrue(AppLock.needsUpgrade(legacy))
    }

    @Test
    fun malformedHashNeverMatches() {
        assertFalse(AppLock.pinMatches("2468", ""))
        assertFalse(AppLock.pinMatches("2468", "v2:not-a-number:zz:zz"))
        assertFalse(AppLock.pinMatches("2468", "not-a-hash"))
    }
}
