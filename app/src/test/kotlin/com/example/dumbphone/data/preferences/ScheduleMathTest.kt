package com.example.dumbphone.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleMathTest {

    private val zone = ZoneId.of("UTC")

    @Test
    fun `same-day window returns active window inside range and null outside`() {
        val start = 9 * 60 // 09:00
        val end = 17 * 60 // 17:00
        val mondayBefore = ZonedDateTime.of(2026, 12, 14, 8, 59, 0, 0, zone) // Monday
        val mondayInside = ZonedDateTime.of(2026, 12, 14, 13, 30, 0, 0, zone)
        val mondayEnd = ZonedDateTime.of(2026, 12, 14, 17, 0, 0, 0, zone)

        assertNull(ScheduleMath.computeActiveWindow(mondayBefore, true, start, end, ScheduleMath.WEEKDAYS_MASK))

        val active = ScheduleMath.computeActiveWindow(mondayInside, true, start, end, ScheduleMath.WEEKDAYS_MASK)
        assertNotNull(active)
        assertEquals("2026-12-14_540_1020", active!!.windowKey)
        assertEquals(3 * 3_600_000L + 30 * 60_000L, active.remainingMs)

        assertNull(ScheduleMath.computeActiveWindow(mondayEnd, true, start, end, ScheduleMath.WEEKDAYS_MASK))
    }

    @Test
    fun `overnight window covers both evening and post-midnight hours of enabled day`() {
        val start = 22 * 60 // 22:00
        val end = 7 * 60 // 07:00
        val fridayMask = ScheduleMath.dayBit(DayOfWeek.FRIDAY)

        val fridayNight = ZonedDateTime.of(2026, 12, 11, 23, 0, 0, 0, zone) // Friday 23:00
        val saturdayEarly = ZonedDateTime.of(2026, 12, 12, 2, 0, 0, 0, zone) // Saturday 02:00 (from Friday night)
        val saturdayNoon = ZonedDateTime.of(2026, 12, 12, 12, 0, 0, 0, zone) // Saturday 12:00

        val nightWindow = ScheduleMath.computeActiveWindow(fridayNight, true, start, end, fridayMask)
        assertNotNull(nightWindow)
        assertEquals("2026-12-11_1320_420", nightWindow!!.windowKey)
        assertEquals(8 * 3_600_000L, nightWindow.remainingMs)

        val morningWindow = ScheduleMath.computeActiveWindow(saturdayEarly, true, start, end, fridayMask)
        assertNotNull(morningWindow)
        assertEquals("2026-12-11_1320_420", morningWindow!!.windowKey)
        assertEquals(5 * 3_600_000L, morningWindow.remainingMs)

        assertNull(ScheduleMath.computeActiveWindow(saturdayNoon, true, start, end, fridayMask))
    }

    @Test
    fun `computeNextStartDelayMs skips disabled weekend days`() {
        val saturdayMorning = ZonedDateTime.of(2026, 12, 12, 8, 0, 0, 0, zone) // Saturday 08:00
        val delayMs = ScheduleMath.computeNextStartDelayMs(
            now = saturdayMorning,
            enabled = true,
            startMinutes = 9 * 60,
            endMinutes = 17 * 60,
            daysMask = ScheduleMath.WEEKDAYS_MASK,
        )
        // Next Monday 09:00 is 49 hours away + 2s buffer
        assertEquals(49 * 3_600_000L + 2_000L, delayMs)
    }

    @Test
    fun `disabled schedule or zero-length window returns null`() {
        val monday = ZonedDateTime.of(2026, 12, 14, 10, 0, 0, 0, zone)
        assertNull(ScheduleMath.computeActiveWindow(monday, false, 9 * 60, 17 * 60, ScheduleMath.ALL_DAYS_MASK))
        assertNull(ScheduleMath.computeActiveWindow(monday, true, 9 * 60, 9 * 60, ScheduleMath.ALL_DAYS_MASK))
        assertNull(ScheduleMath.computeNextStartDelayMs(monday, false, 9 * 60, 17 * 60, ScheduleMath.ALL_DAYS_MASK))
    }
}
