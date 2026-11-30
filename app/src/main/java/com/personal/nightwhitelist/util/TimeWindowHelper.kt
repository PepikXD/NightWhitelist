package com.personal.nightwhitelist.util

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Evaluates whether a given [LocalTime] falls inside a user-configured schedule window,
 * supporting both overnight schedules (crossing midnight) and same-day schedules.
 */
object TimeWindowHelper {

    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    /**
     * Returns true when [now] is inside `[start, end)`.
     *
     * - If [start] == [end], the schedule is treated as an always-active 24-hour window.
     * - If [start] < [end] (same-day window, e.g., 09:00 to 17:00), [now] must satisfy `start <= now < end`.
     * - If [start] > [end] (overnight window, e.g., 22:00 to 07:00), [now] must satisfy `now >= start || now < end`.
     */
    fun isWithinWindow(now: LocalTime, start: LocalTime, end: LocalTime): Boolean {
        if (start == end) {
            return true
        }
        return if (start.isBefore(end)) {
            !now.isBefore(start) && now.isBefore(end)
        } else {
            !now.isBefore(start) || now.isBefore(end)
        }
    }

    /**
     * Returns true if the schedule starts in the evening/day and ends on the following calendar day.
     */
    fun isOvernightWindow(start: LocalTime, end: LocalTime): Boolean = start.isAfter(end)

    /**
     * Formats [time] as 24-hour `HH:mm`.
     */
    fun formatTime(time: LocalTime): String = time.format(timeFormatter)

    /**
     * Formats [hour] and [minute] as 24-hour `HH:mm`.
     */
    fun formatTime(hour: Int, minute: Int): String =
        formatTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
}
