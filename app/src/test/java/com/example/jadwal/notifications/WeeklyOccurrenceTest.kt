package com.example.jadwal.notifications

import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyOccurrenceTest {

    private val kolkata: ZoneId = ZoneId.of("Asia/Kolkata")

    // 2026-11-11 is a Wednesday (the source test's "Tuesday" comment was wrong).
    private val now: ZonedDateTime = ZonedDateTime.of(2026, 11, 11, 10, 30, 0, 0, kolkata)

    @Test
    fun `every weekday and morning hour lands strictly after now on the right weekday`() {
        val daysByIso = DayKey.entries.associateBy { it.weekday.isoNumber }
        assertEquals("Friday has no timetable column", 6, daysByIso.size)

        for (weekday in DayOfWeek.values()) {
            val day = daysByIso[weekday.value]
            if (weekday == DayOfWeek.FRIDAY) {
                assertNull("Friday is a rest day", day)
                continue
            }
            val targetDay = requireNotNull(day) { "missing DayKey for $weekday" }

            for (hour in 7..17) {
                val result = WeeklyOccurrence.next(targetDay, minuteOf(hour), now)
                val label = "$weekday $hour:00"

                assertTrue("$label must be after now, was $result", result.isAfter(now))
                assertTrue("$label must be within a week, was $result", !result.isAfter(now.plusDays(7)))
                assertEquals("$label weekday", weekday, result.dayOfWeek)
                assertEquals("$label zone", now.zone, result.zone)

                val periodStart = result.plusMinutes(5)
                assertEquals("$label start time", LocalTime.of(hour, 0), periodStart.toLocalTime())
                assertEquals("$label start date", result.toLocalDate(), periodStart.toLocalDate())
            }
        }
    }

    @Test
    fun `a reminder earlier today rolls forward a full week`() {
        val result = WeeklyOccurrence.next(DayKey.WEDNESDAY, minuteOf(8), now)

        assertEquals(now.toLocalDate().plusWeeks(1), result.toLocalDate())
        assertEquals(LocalTime.of(7, 55), result.toLocalTime())
        assertTrue(result.isAfter(now))
    }

    @Test
    fun `a reminder exactly at now rolls forward a full week`() {
        // 10:35 start minus the 5-minute lead is exactly the current instant.
        val result = WeeklyOccurrence.next(DayKey.WEDNESDAY, minuteOf(10, 35), now)

        assertEquals(now.plusWeeks(1), result)
        assertTrue(result.isAfter(now))
    }

    @Test
    fun `starts before five past midnight shift to the previous calendar weekday`() {
        val midnight = WeeklyOccurrence.next(DayKey.TUESDAY, minuteOf(0), now)
        assertEquals(DayOfWeek.MONDAY, midnight.dayOfWeek)
        assertEquals(LocalTime.of(23, 55), midnight.toLocalTime())
        assertEquals(LocalTime.of(0, 0), midnight.plusMinutes(5).toLocalTime())

        val threePast = WeeklyOccurrence.next(DayKey.TUESDAY, minuteOf(0, 3), now)
        assertEquals(DayOfWeek.MONDAY, threePast.dayOfWeek)
        assertEquals(LocalTime.of(23, 58), threePast.toLocalTime())
        assertEquals(LocalTime.of(0, 3), threePast.plusMinutes(5).toLocalTime())

        // 00:05 is the first start whose reminder stays on the same weekday.
        val fivePast = WeeklyOccurrence.next(DayKey.TUESDAY, minuteOf(0, 5), now)
        assertEquals(DayOfWeek.TUESDAY, fivePast.dayOfWeek)
        assertEquals(LocalTime.of(0, 0), fivePast.toLocalTime())

        // Monday wraps back to Sunday across the ISO week boundary.
        val mondayMidnight = WeeklyOccurrence.next(DayKey.MONDAY, minuteOf(0), now)
        assertEquals(DayOfWeek.SUNDAY, mondayMidnight.dayOfWeek)
        assertTrue(mondayMidnight.isAfter(now))
    }

    @Test
    fun `a spring forward transition preserves the reminder wall clock`() {
        val newYork: ZoneId = ZoneId.of("America/New_York")
        val start = minuteOf(8)

        // Sunday 2026-02-22 → Sunday 2026-03-01 07:55 EST (before the 2026-03-08 shift).
        val beforeShift = WeeklyOccurrence.next(
            DayKey.SUNDAY,
            start,
            ZonedDateTime.of(2026, 2, 22, 9, 0, 0, 0, newYork),
        )
        // Sunday 2026-03-01 → Sunday 2026-03-08 07:55 EDT (transition day, after the shift).
        val afterShift = WeeklyOccurrence.next(
            DayKey.SUNDAY,
            start,
            ZonedDateTime.of(2026, 3, 1, 9, 0, 0, 0, newYork),
        )

        assertEquals(LocalTime.of(7, 55), beforeShift.toLocalTime())
        assertEquals(LocalTime.of(7, 55), afterShift.toLocalTime())
        assertEquals(LocalTime.of(8, 0), beforeShift.plusMinutes(5).toLocalTime())
        assertEquals(LocalTime.of(8, 0), afterShift.plusMinutes(5).toLocalTime())
        assertEquals(ZoneOffset.ofHours(-5), beforeShift.offset)
        assertEquals(ZoneOffset.ofHours(-4), afterShift.offset)
        assertEquals(Duration.ofDays(7).minusHours(1), Duration.between(beforeShift, afterShift))
    }

    @Test
    fun `notification ids keep the day index and period number convention`() {
        assertEquals(5, WeeklyOccurrence.LEAD_MINUTES)
        assertEquals(0, DayKey.SATURDAY.ordinal)
        assertEquals(5, DayKey.THURSDAY.ordinal)
        assertEquals(1, WeeklyOccurrence.notificationId(dayIndex = 0, periodNumber = 1))
        assertEquals(509, WeeklyOccurrence.notificationId(dayIndex = 5, periodNumber = 9))
    }

    private fun minuteOf(hour: Int, minute: Int = 0): MinuteOfDay =
        requireNotNull(MinuteOfDay.parse("$hour:${minute.toString().padStart(2, '0')}"))
}
