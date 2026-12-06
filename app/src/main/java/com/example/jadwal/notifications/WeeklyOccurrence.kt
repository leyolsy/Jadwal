package com.example.jadwal.notifications

import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.DutySchedule
import com.example.jadwal.domain.MinuteOfDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/**
 * Computes the next one-shot reminder from wall-clock fields, never by adding
 * 24-hour blocks, so a DST transition keeps the same local fire time (sketch §4.5-9).
 */
object WeeklyOccurrence {
    /** Reminders fire this many minutes before the period starts. */
    const val LEAD_MINUTES = 5

    private const val MINUTES_PER_DAY = 1440
    private const val MAX_LOOKAHEAD_WEEKS = 52

    /** Stable id: day index (sat=0 … thu=5) times 100 plus the period number. */
    fun notificationId(dayIndex: Int, periodNumber: Int): Int = dayIndex * 100 + periodNumber

    /** Calendar date of the class that [reminderAt] warns about. */
    fun periodDate(day: DayKey, start: MinuteOfDay, reminderAt: ZonedDateTime): LocalDate =
        if (start.minutes < LEAD_MINUTES) reminderAt.toLocalDate().plusDays(1) else reminderAt.toLocalDate()

    /**
     * Next working reminder instant strictly after [now] for [start] on [day],
     * skipping any recurring weekly off-days or specific [DutySchedule.offDates].
     */
    fun nextWorking(
        day: DayKey,
        start: MinuteOfDay,
        now: ZonedDateTime,
        duty: DutySchedule,
    ): ZonedDateTime? {
        if (duty.isWeeklyOff(day)) return null
        var candidate = next(day, start, now)
        repeat(MAX_LOOKAHEAD_WEEKS) {
            if (!duty.isOffDuty(periodDate(day, start, candidate))) return candidate
            candidate = candidate.plusWeeks(1)
        }
        return null
    }

    /**
     * Next reminder instant strictly after [now] for [start] on [day].
     *
     * A period starting in 00:00–00:04 has its reminder on the previous calendar
     * weekday (e.g. Monday 00:03 → Sunday 23:58). If the candidate is at or before
     * [now], it rolls forward one week.
     */
    fun next(day: DayKey, start: MinuteOfDay, now: ZonedDateTime): ZonedDateTime {
        val reminderMinutes = start.minutes - LEAD_MINUTES
        val reminderMinuteOfDay = Math.floorMod(reminderMinutes, MINUTES_PER_DAY)
        val reminderTime = LocalTime.of(reminderMinuteOfDay / 60, reminderMinuteOfDay % 60)

        val periodWeekday = DayOfWeek.of(day.weekday.isoNumber)
        val targetWeekday = if (reminderMinutes < 0) periodWeekday.minus(1) else periodWeekday

        val date = now.toLocalDate().with(TemporalAdjusters.nextOrSame(targetWeekday))
        val candidate = date.atTime(reminderTime).atZone(now.zone)
        return if (candidate.isAfter(now)) candidate
        else date.plusWeeks(1).atTime(reminderTime).atZone(now.zone)
    }
}
