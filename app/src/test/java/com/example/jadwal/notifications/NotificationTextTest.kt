package com.example.jadwal.notifications

import com.example.jadwal.domain.MinuteOfDay
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationTextTest {

    @Test
    fun `title names the subject and body names the room`() {
        val content = PeriodNotificationContent.of(1, "MAT", "Room 4", MinuteOfDay.of(8 * 60))

        assertEquals("Period 1 · MAT", content.title)
        assertEquals("Starts at 8:00 AM in Room 4", content.body)
    }

    @Test
    fun `blank classroom leaves no trailing space`() {
        val content = PeriodNotificationContent.of(2, "SCI", "   ", MinuteOfDay.of(9 * 60 + 45))

        assertEquals("Starts at 9:45 AM", content.body)
    }

    @Test
    fun `empty subject falls back to the period number only`() {
        val content = PeriodNotificationContent.of(3, "", "", MinuteOfDay.of(10 * 60 + 30))

        assertEquals("Period 3", content.title)
    }

    @Test
    fun `afternoon start formats as 12-hour PM`() {
        val content = PeriodNotificationContent.of(4, "PHY", "Lab", MinuteOfDay.of(14 * 60 + 5))

        assertEquals("Starts at 2:05 PM in Lab", content.body)
    }
}
