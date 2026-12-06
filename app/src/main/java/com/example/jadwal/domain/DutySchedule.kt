package com.example.jadwal.domain

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Simple working / day-off schedule for a teacher.
 *
 * Friday is always a fixed rest day in Jadwal, while [weeklyOffDays] marks any
 * recurring teaching day off and [offDates] marks specific calendar dates off.
 */
data class DutySchedule(
    val offDates: Set<LocalDate> = emptySet(),
    val weeklyOffDays: Set<DayKey> = emptySet(),
) {
    fun isOffDuty(date: LocalDate): Boolean {
        if (date.dayOfWeek == DayOfWeek.FRIDAY) return false
        val dayKey = dayKeyFor(date)
        return date in offDates || (dayKey != null && dayKey in weeklyOffDays)
    }

    fun isDateOff(date: LocalDate): Boolean = date in offDates

    fun isWeeklyOff(day: DayKey): Boolean = day in weeklyOffDays

    fun pruned(today: LocalDate): DutySchedule {
        val upcoming = offDates.filterTo(LinkedHashSet()) { !it.isBefore(today) }
        return if (upcoming.size == offDates.size) this else copy(offDates = upcoming)
    }

    fun toggleDate(date: LocalDate, today: LocalDate): DutySchedule {
        if (date.dayOfWeek == DayOfWeek.FRIDAY) return pruned(today)
        val next = pruned(today).offDates.toMutableSet()
        if (!next.remove(date)) next.add(date)
        return copy(offDates = next)
    }

    fun toggleWeeklyDay(day: DayKey, today: LocalDate): DutySchedule {
        val next = weeklyOffDays.toMutableSet()
        if (!next.remove(day)) next.add(day)
        return pruned(today).copy(weeklyOffDays = next)
    }

    /** Toggles off-duty for a specific day; clears a matching weekly off-day if needed. */
    fun toggleDayStatus(date: LocalDate, today: LocalDate): DutySchedule {
        if (date.dayOfWeek == DayOfWeek.FRIDAY) return pruned(today)
        val clean = pruned(today)
        val dayKey = dayKeyFor(date)
        return when {
            date in clean.offDates -> clean.copy(offDates = clean.offDates - date)
            dayKey != null && dayKey in clean.weeklyOffDays ->
                clean.copy(weeklyOffDays = clean.weeklyOffDays - dayKey)
            else -> clean.copy(offDates = clean.offDates + date)
        }
    }

    fun summary(today: LocalDate): String {
        val activeDates = offDates.count { !it.isBefore(today) }
        val weekly = weeklyOffDays.size
        return when {
            activeDates == 0 && weekly == 0 -> "On duty"
            activeDates > 0 && weekly > 0 -> "$activeDates off, $weekly weekly"
            activeDates > 0 -> "$activeDates day" + if (activeDates == 1) " off" else "s off"
            else -> "$weekly weekly off"
        }
    }

    private fun dayKeyFor(date: LocalDate): DayKey? =
        DayKey.entries.firstOrNull { it.weekday.isoNumber == date.dayOfWeek.value }
}
