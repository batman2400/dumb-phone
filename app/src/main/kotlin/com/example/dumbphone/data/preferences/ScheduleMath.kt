package com.example.dumbphone.data.preferences

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ActiveScheduleWindow(
    val windowKey: String,
    val endTime: ZonedDateTime,
    val remainingMs: Long,
)

/**
 * Pure, JVM-testable schedule math supporting same-day and overnight daily focus windows.
 */
object ScheduleMath {

    const val ALL_DAYS_MASK = 0b1111111 // bits 0..6 for Monday..Sunday
    const val WEEKDAYS_MASK = 0b0011111 // Monday..Friday
    const val WEEKENDS_MASK = 0b1100000 // Saturday..Sunday

    fun dayBit(dayOfWeek: DayOfWeek): Int = 1 shl (dayOfWeek.value - 1)

    fun isDayEnabled(daysMask: Int, dayOfWeek: DayOfWeek): Boolean =
        (daysMask and dayBit(dayOfWeek)) != 0

    fun toggleDay(daysMask: Int, dayOfWeek: DayOfWeek): Int {
        val bit = dayBit(dayOfWeek)
        val toggled = daysMask xor bit
        // Keep at least one day selected so an enabled schedule stays meaningful.
        return if (toggled == 0) daysMask else toggled
    }

    fun formatMinutesOfDay(minutes: Int, is24Hour: Boolean): String {
        val normalized = ((minutes % 1440) + 1440) % 1440
        val hour = normalized / 60
        val minute = normalized % 60
        return if (is24Hour) {
            String.format(Locale.US, "%02d:%02d", hour, minute)
        } else {
            val dummy = LocalDate.of(2026, 1, 1).atTime(hour, minute)
            dummy.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
        }
    }

    fun formatDaysSummary(daysMask: Int): String = when (daysMask and ALL_DAYS_MASK) {
        ALL_DAYS_MASK -> "Every day"
        WEEKDAYS_MASK -> "Weekdays"
        WEEKENDS_MASK -> "Weekends"
        0 -> "No days"
        else -> DayOfWeek.entries
            .filter { isDayEnabled(daysMask, it) }
            .joinToString(", ") { dayShortLabel(it) }
    }

    fun dayShortLabel(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Mon"
        DayOfWeek.TUESDAY -> "Tue"
        DayOfWeek.WEDNESDAY -> "Wed"
        DayOfWeek.THURSDAY -> "Thu"
        DayOfWeek.FRIDAY -> "Fri"
        DayOfWeek.SATURDAY -> "Sat"
        DayOfWeek.SUNDAY -> "Sun"
    }

    /**
     * Returns the active scheduled window containing [now], or null if outside scheduled hours.
     */
    fun computeActiveWindow(
        now: ZonedDateTime,
        enabled: Boolean,
        startMinutes: Int,
        endMinutes: Int,
        daysMask: Int,
    ): ActiveScheduleWindow? {
        if (!enabled) return null
        val maskedDays = daysMask and ALL_DAYS_MASK
        if (maskedDays == 0 || startMinutes == endMinutes) return null

        val today = now.toLocalDate()
        val zone = now.zone
        val todayStart = today.atStartOfDay(zone).plusMinutes(startMinutes.toLong())
        val todayEnd = today.atStartOfDay(zone).plusMinutes(endMinutes.toLong())

        if (startMinutes < endMinutes) {
            // Same-day window (e.g., 09:00 -> 17:00)
            if (!isDayEnabled(maskedDays, now.dayOfWeek)) return null
            if (!now.isBefore(todayStart) && now.isBefore(todayEnd)) {
                val remaining = Duration.between(now, todayEnd).toMillis().coerceAtLeast(0L)
                return ActiveScheduleWindow(
                    windowKey = "${today}_${startMinutes}_$endMinutes",
                    endTime = todayEnd,
                    remainingMs = remaining,
                )
            }
            return null
        }

        // Overnight window (e.g., 22:00 -> 07:00)
        if (isDayEnabled(maskedDays, now.dayOfWeek) && !now.isBefore(todayStart)) {
            val tomorrowEnd = today.plusDays(1).atStartOfDay(zone).plusMinutes(endMinutes.toLong())
            val remaining = Duration.between(now, tomorrowEnd).toMillis().coerceAtLeast(0L)
            return ActiveScheduleWindow(
                windowKey = "${today}_${startMinutes}_$endMinutes",
                endTime = tomorrowEnd,
                remainingMs = remaining,
            )
        }

        val yesterday = today.minusDays(1)
        if (isDayEnabled(maskedDays, yesterday.dayOfWeek) && now.isBefore(todayEnd)) {
            val remaining = Duration.between(now, todayEnd).toMillis().coerceAtLeast(0L)
            return ActiveScheduleWindow(
                windowKey = "${yesterday}_${startMinutes}_$endMinutes",
                endTime = todayEnd,
                remainingMs = remaining,
            )
        }

        return null
    }

    /**
     * Computes milliseconds until the next scheduled window start strictly after [now].
     */
    fun computeNextStartDelayMs(
        now: ZonedDateTime,
        enabled: Boolean,
        startMinutes: Int,
        endMinutes: Int,
        daysMask: Int,
    ): Long? {
        if (!enabled) return null
        val maskedDays = daysMask and ALL_DAYS_MASK
        if (maskedDays == 0 || startMinutes == endMinutes) return null

        val today = now.toLocalDate()
        val zone = now.zone

        for (offset in 0L..7L) {
            val candidateDate = today.plusDays(offset)
            val candidateStart = candidateDate.atStartOfDay(zone).plusMinutes(startMinutes.toLong())
            if (isDayEnabled(maskedDays, candidateStart.dayOfWeek) && candidateStart.isAfter(now)) {
                return Duration.between(now, candidateStart).toMillis() + 2_000L
            }
        }
        return null
    }
}
