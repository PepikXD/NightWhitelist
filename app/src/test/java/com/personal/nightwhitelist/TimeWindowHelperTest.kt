package com.personal.nightwhitelist

import com.personal.nightwhitelist.util.TimeWindowHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class TimeWindowHelperTest {

    @Test
    fun overnightWindow_matchesAcrossMidnight() {
        val start = LocalTime.of(22, 0)
        val end = LocalTime.of(7, 0)

        assertTrue(TimeWindowHelper.isOvernightWindow(start, end))
        assertFalse(TimeWindowHelper.isWithinWindow(LocalTime.of(21, 59), start, end))
        assertTrue(TimeWindowHelper.isWithinWindow(LocalTime.of(22, 0), start, end))
        assertTrue(TimeWindowHelper.isWithinWindow(LocalTime.of(23, 59), start, end))
        assertTrue(TimeWindowHelper.isWithinWindow(LocalTime.of(0, 0), start, end))
        assertTrue(TimeWindowHelper.isWithinWindow(LocalTime.of(3, 30), start, end))
        assertTrue(TimeWindowHelper.isWithinWindow(LocalTime.of(6, 59), start, end))
        assertFalse(TimeWindowHelper.isWithinWindow(LocalTime.of(7, 0), start, end))
        assertFalse(TimeWindowHelper.isWithinWindow(LocalTime.of(14, 0), start, end))
    }

    @Test
    fun sameDayWindow_matchesWithinBounds() {
        val start = LocalTime.of(9, 0)
        val end = LocalTime.of(17, 0)

        assertFalse(TimeWindowHelper.isOvernightWindow(start, end))
        assertFalse(TimeWindowHelper.isWithinWindow(LocalTime.of(8, 59), start, end))
        assertTrue(TimeWindowHelper.isWithinWindow(LocalTime.of(9, 0), start, end))
        assertTrue(TimeWindowHelper.isWithinWindow(LocalTime.of(12, 30), start, end))
        assertTrue(TimeWindowHelper.isWithinWindow(LocalTime.of(16, 59), start, end))
        assertFalse(TimeWindowHelper.isWithinWindow(LocalTime.of(17, 0), start, end))
        assertFalse(TimeWindowHelper.isWithinWindow(LocalTime.of(0, 0), start, end))
    }

    @Test
    fun equalStartAndEnd_treatedAsAlwaysActive() {
        val boundary = LocalTime.of(0, 0)

        assertFalse(TimeWindowHelper.isOvernightWindow(boundary, boundary))
        assertTrue(TimeWindowHelper.isWithinWindow(LocalTime.of(0, 0), boundary, boundary))
        assertTrue(TimeWindowHelper.isWithinWindow(LocalTime.of(15, 45), boundary, boundary))
        assertTrue(TimeWindowHelper.isWithinWindow(LocalTime.of(23, 59), boundary, boundary))
    }

    @Test
    fun formatTime_uses24HourFormat() {
        assertEquals("22:00", TimeWindowHelper.formatTime(22, 0))
        assertEquals("07:05", TimeWindowHelper.formatTime(7, 5))
        assertEquals("00:00", TimeWindowHelper.formatTime(LocalTime.MIDNIGHT))
    }
}
