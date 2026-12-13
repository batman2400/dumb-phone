package com.example.dumbphone.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class LockTimerMathTest {

    @Test
    fun `computeRemainingMs returns zero when unlocked`() {
        val remaining = LockTimerMath.computeRemainingMs(
            isLocked = false,
            lockEndElapsedRealtimeMs = 100_000L,
            savedRemainingMs = 50_000L,
            savedBootCount = 3,
            currentElapsedRealtimeMs = 10_000L,
            currentBootCount = 3,
        )
        assertEquals(0L, remaining)
    }

    @Test
    fun `computeRemainingMs uses elapsedRealtime during same boot session`() {
        val remaining = LockTimerMath.computeRemainingMs(
            isLocked = true,
            lockEndElapsedRealtimeMs = 120_000L,
            savedRemainingMs = 90_000L,
            savedBootCount = 4,
            currentElapsedRealtimeMs = 45_000L,
            currentBootCount = 4,
        )
        assertEquals(75_000L, remaining)
    }

    @Test
    fun `computeRemainingMs clamps to zero once elapsedRealtime passes deadline`() {
        val remaining = LockTimerMath.computeRemainingMs(
            isLocked = true,
            lockEndElapsedRealtimeMs = 50_000L,
            savedRemainingMs = 15_000L,
            savedBootCount = 4,
            currentElapsedRealtimeMs = 60_000L,
            currentBootCount = 4,
        )
        assertEquals(0L, remaining)
    }

    @Test
    fun `computeRemainingMs preserves savedRemainingMs after device reboot`() {
        // After reboot, elapsedRealtime resets near 0 while bootCount increments from 4 -> 5.
        val remaining = LockTimerMath.computeRemainingMs(
            isLocked = true,
            lockEndElapsedRealtimeMs = 1_500_000L,
            savedRemainingMs = 600_000L,
            savedBootCount = 4,
            currentElapsedRealtimeMs = 3_000L,
            currentBootCount = 5,
        )
        assertEquals(600_000L, remaining)
    }

    @Test
    fun `shouldResetDailyCounter triggers only on forward day advance`() {
        assertFalse(LockTimerMath.shouldResetDailyCounter(todayEpochDay = 20_000L, lastResetEpochDay = 20_000L))
        assertFalse(LockTimerMath.shouldResetDailyCounter(todayEpochDay = 19_999L, lastResetEpochDay = 20_000L))
        assertTrue(LockTimerMath.shouldResetDailyCounter(todayEpochDay = 20_001L, lastResetEpochDay = 20_000L))
    }

    @Test
    fun `computeNextMidnightDelayMs targets 00_00_05 next day`() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(2026, 12, 13, 23, 59, 0, 0, zone)
        val delayMs = LockTimerMath.computeNextMidnightDelayMs(now)
        assertEquals(65_000L, delayMs)
    }

    @Test
    fun `formatCountdownHms formats rounded-up HH_MM_SS`() {
        assertEquals("00:00:00", LockTimerMath.formatCountdownHms(0L))
        assertEquals("00:00:01", LockTimerMath.formatCountdownHms(1L))
        assertEquals("01:24:39", LockTimerMath.formatCountdownHms((1 * 3600 + 24 * 60 + 39) * 1000L))
    }

    @Test
    fun `computeTempPassRemainingMs tracks active pass and invalidates on expiry or reboot`() {
        assertEquals(
            0L,
            LockTimerMath.computeTempPassRemainingMs(
                tempPassPackage = null,
                tempPassEndElapsedRealtimeMs = 500_000L,
                tempPassBootCount = 4,
                currentElapsedRealtimeMs = 100_000L,
                currentBootCount = 4,
            ),
        )
        assertEquals(
            180_000L,
            LockTimerMath.computeTempPassRemainingMs(
                tempPassPackage = "com.android.chrome",
                tempPassEndElapsedRealtimeMs = 300_000L,
                tempPassBootCount = 4,
                currentElapsedRealtimeMs = 120_000L,
                currentBootCount = 4,
            ),
        )
        assertEquals(
            0L,
            LockTimerMath.computeTempPassRemainingMs(
                tempPassPackage = "com.android.chrome",
                tempPassEndElapsedRealtimeMs = 300_000L,
                tempPassBootCount = 4,
                currentElapsedRealtimeMs = 350_000L,
                currentBootCount = 4,
            ),
        )
        assertEquals(
            0L,
            LockTimerMath.computeTempPassRemainingMs(
                tempPassPackage = "com.android.chrome",
                tempPassEndElapsedRealtimeMs = 300_000L,
                tempPassBootCount = 4,
                currentElapsedRealtimeMs = 2_000L,
                currentBootCount = 5,
            ),
        )
    }
}
