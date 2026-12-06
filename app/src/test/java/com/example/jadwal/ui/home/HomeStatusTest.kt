package com.example.jadwal.ui.home

import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStatusTest {

    private val periods = listOf(
        period(1, "ENG", "8:00 AM", "8:45 AM"),
        period(2, "MATH", "8:45 AM", "9:30 AM"),
        period(3, "SCI", "10:00 AM", "10:45 AM"),
    )

    @Test
    fun restDayWins() {
        assertEquals(
            "Rest Day",
            homeStatusText(
                todayKey = null,
                todayPeriods = periods,
                now = LocalTime.of(8, 0),
                isRestDay = true,
            ),
        )
    }

    @Test
    fun offDutyPausesStatusText() {
        assertEquals(
            "Day off \u2022 Alerts paused",
            homeStatusText(
                todayKey = DayKey.WEDNESDAY,
                todayPeriods = periods,
                now = LocalTime.of(8, 50),
                isOffDuty = true,
            ),
        )
    }

    @Test
    fun emptyDayCopy() {
        assertEquals(
            "No periods today",
            homeStatusText(DayKey.SATURDAY, emptyList(), LocalTime.of(8, 0)),
        )
    }

    @Test
    fun activePeriodCopyUsesMiddleDot() {
        assertEquals(
            "Period 2 \u2022 MATH",
            homeStatusText(DayKey.SATURDAY, periods, LocalTime.of(8, 50)),
        )
    }

    @Test
    fun nextPeriodCopyFormatsHoursAndMinutes() {
        val finishedSecond = listOf(
            period(1, "ENG", "8:00 AM", "8:45 AM"),
            period(2, "MATH", "8:45 AM", "8:50 AM"),
            period(3, "SCI", "10:00 AM", "10:45 AM"),
        )
        assertEquals(
            "Next: SCI in 1h 5m",
            homeStatusText(DayKey.SATURDAY, finishedSecond, LocalTime.of(8, 55)),
        )
    }

    @Test
    fun allFinishedCopy() {
        assertEquals(
            "All done for today!",
            homeStatusText(DayKey.SATURDAY, periods, LocalTime.of(11, 0)),
        )
    }

    @Test
    fun beforeFirstPeriodShowsNextCountdown() {
        assertEquals(
            "Next: ENG in 1m",
            homeStatusText(DayKey.SATURDAY, periods, LocalTime.of(7, 59)),
        )
    }

    @Test
    fun formatMinutesMatchesSource() {
        assertEquals("45m", formatMinutes(45))
        assertEquals("1h", formatMinutes(60))
        assertEquals("1h 5m", formatMinutes(65))
    }

    @Test
    fun breakLabelsFollowGapAndMiddayRules() {
        val midday = period(1, "ENG", "11:40 AM", "12:10 PM")
        assertEquals("30m Lunch Break", breakLabel(30, midday))
        assertEquals("20m Recess", breakLabel(20, midday))
        assertEquals("27m Break", breakLabel(27, midday))
    }

    @Test
    fun dayStatusHelpersMatchDartClockRules() {
        val active = periods[1]
        assertEquals(PeriodStatus.Active, active.statusAt(LocalTime.of(9, 0)))
        assertTrue(active.progressAt(LocalTime.of(9, 0))!! in 0.3f..0.5f)
        assertEquals(
            0,
            period(4, "ART", "9:00 AM", "9:45 AM").minutesUntilStart(LocalTime.of(9, 0)),
        )
        assertTrue(active.minutesRemaining(LocalTime.of(9, 29))!! >= 1)
        assertEquals(PeriodStatus.Finished, active.statusAt(LocalTime.of(9, 31)))
    }

    @Test
    fun allDoneIgnoresOtherDaysAndOverride() {
        val allFinished = periods.map {
            it.copy(start = MinuteOfDay.parse("8:00 AM")!!, end = MinuteOfDay.parse("8:01 AM")!!)
        }
        assertTrue(
            isAllDoneForToday(
                allFinished,
                overrides = emptySet(),
                isToday = true,
                showAllDoneOverride = false,
                now = LocalTime.of(9, 0),
            ),
        )
        assertFalse(
            isAllDoneForToday(
                allFinished,
                overrides = emptySet(),
                isToday = true,
                showAllDoneOverride = true,
                now = LocalTime.of(9, 0),
            ),
        )
    }

    private fun period(number: Int, subject: String, start: String, end: String) = Period(
        periodNumber = number,
        subject = subject,
        classroom = "Room 1",
        start = MinuteOfDay.parse(start)!!,
        end = MinuteOfDay.parse(end)!!,
    )
}
