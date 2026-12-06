package com.example.jadwal.widget

import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimetableJson
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStateTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val saturdayMorning: Instant = Instant.parse("2026-11-21T05:00:00Z") // 10:30 IST

    @Test
    fun `missing timetable is the setup state`() {
        assertEquals(WidgetState.NoTimetable, WidgetState.from(null, saturdayMorning, zone))
    }

    @Test
    fun `malformed timetable is an explicit error`() {
        val state = WidgetState.from("{ not json", saturdayMorning, zone)
        assertTrue(state is WidgetState.Error)
        assertEquals("Failed to load timetable", (state as WidgetState.Error).message)
    }

    @Test
    fun `friday has no timetable column`() {
        val friday = Instant.parse("2026-11-20T05:00:00Z") // 10:30 IST
        val state = WidgetState.from(TimetableJson.write(saturdayTimetable()), friday, zone)
        assertEquals(WidgetState.NoClassesToday("Friday"), state)
    }

    @Test
    fun `off duty day pauses widget schedule`() {
        val state = WidgetState.from(
            TimetableJson.write(saturdayTimetable()),
            saturdayMorning,
            zone,
            isOffDuty = true,
        )
        assertEquals(WidgetState.NoClassesToday("Saturday", "Day off \u2022 Alerts paused"), state)
    }

    @Test
    fun `empty day is no classes today`() {
        val state = WidgetState.from(TimetableJson.write(Timetable.empty()), saturdayMorning, zone)
        assertEquals(WidgetState.NoClassesToday("Saturday"), state)
    }

    @Test
    fun `today reports the active and next period`() {
        val state = WidgetState.from(TimetableJson.write(saturdayTimetable()), saturdayMorning, zone)

        val today = state as WidgetState.Today
        assertEquals("Saturday", today.dayName)
        assertEquals(3, today.periodCount)
        assertEquals("Physics", today.currentPeriod)
        assertEquals("Chemistry", today.nextPeriod)
        assertEquals("11:30 AM", today.nextStart)
    }

    @Test
    fun `before school only the next period is shown`() {
        val before = Instant.parse("2026-11-21T02:30:00Z") // 08:00 IST
        val today = WidgetState.from(TimetableJson.write(saturdayTimetable()), before, zone)

        today as WidgetState.Today
        assertNull(today.currentPeriod)
        assertEquals("Math", today.nextPeriod)
        assertEquals("9:00 AM", today.nextStart)
    }

    @Test
    fun `after the last period nothing is current or next`() {
        val after = Instant.parse("2026-11-21T07:30:00Z") // 13:00 IST
        val today = WidgetState.from(TimetableJson.write(saturdayTimetable()), after, zone)

        today as WidgetState.Today
        assertNull(today.currentPeriod)
        assertNull(today.nextPeriod)
        assertNull(today.nextStart)
    }

    private fun saturdayTimetable(): Timetable = Timetable.empty("Test").copy(
        days = DayKey.entries.associateWith { day ->
            if (day != DayKey.SATURDAY) {
                emptyList()
            } else {
                listOf(
                    period(1, "Math", "9:00 AM", "10:00 AM"),
                    period(2, "Physics", "10:00 AM", "11:00 AM"),
                    period(3, "Chemistry", "11:30 AM", "12:30 PM"),
                )
            }
        },
    )

    private fun period(number: Int, subject: String, start: String, end: String): Period = Period(
        periodNumber = number,
        subject = subject,
        classroom = "Room $number",
        start = requireNotNull(MinuteOfDay.parse(start)),
        end = requireNotNull(MinuteOfDay.parse(end)),
    )
}
