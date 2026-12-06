package com.example.jadwal.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DutyScheduleTest {

    private val wed = LocalDate.of(2026, 11, 25)
    private val thu = LocalDate.of(2026, 11, 26)
    private val fri = LocalDate.of(2026, 11, 27)
    private val tue = LocalDate.of(2026, 11, 24)

    @Test
    fun `friday is never marked off duty separately from rest day`() {
        val schedule = DutySchedule().toggleDayStatus(fri, wed)
        assertFalse(schedule.isOffDuty(fri))
        assertTrue(schedule.offDates.isEmpty())
    }

    @Test
    fun `toggleDayStatus toggles date and clears weekly off day`() {
        val withDate = DutySchedule().toggleDayStatus(wed, wed)
        assertTrue(withDate.isOffDuty(wed))
        assertFalse(withDate.toggleDayStatus(wed, wed).isOffDuty(wed))

        val withWeekly = DutySchedule(weeklyOffDays = setOf(DayKey.THURSDAY))
        assertTrue(withWeekly.isOffDuty(thu))
        val resumed = withWeekly.toggleDayStatus(thu, wed)
        assertFalse(resumed.isOffDuty(thu))
        assertFalse(resumed.isWeeklyOff(DayKey.THURSDAY))
    }

    @Test
    fun `pruned drops past dates and summary describes active off schedule`() {
        val schedule = DutySchedule(
            offDates = setOf(tue, wed, thu),
            weeklyOffDays = setOf(DayKey.SATURDAY),
        ).pruned(wed)

        assertEquals(setOf(wed, thu), schedule.offDates)
        assertEquals("2 off, 1 weekly", schedule.summary(wed))
        assertEquals("On duty", DutySchedule().summary(wed))
    }
}
