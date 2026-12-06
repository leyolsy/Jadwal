package com.example.jadwal.widget

import com.example.jadwal.domain.Period
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.TimetableValidator
import com.example.jadwal.domain.ValidationResult
import java.time.Instant
import java.time.ZoneId

internal data class WidgetSnapshot(val state: WidgetState, val nextRefresh: Instant)

sealed interface WidgetState {
    data object NoTimetable : WidgetState
    data class NoClassesToday(
        val dayName: String,
        val subtitle: String = "No classes today",
    ) : WidgetState

    data class Today(
        val dayName: String,
        val periodCount: Int,
        val currentPeriod: String?,
        val nextPeriod: String?,
        val nextStart: String?,
    ) : WidgetState

    data class Error(val message: String) : WidgetState

    companion object {
        fun from(
            rawTimetableJson: String?,
            now: Instant,
            zone: ZoneId,
            isOffDuty: Boolean = false,
        ): WidgetState = snapshot(rawTimetableJson, now, zone, isOffDuty).state

        internal fun snapshot(
            raw: String?,
            now: Instant,
            zone: ZoneId,
            isOffDuty: Boolean = false,
        ): WidgetSnapshot {
            val local = now.atZone(zone)
            val date = local.toLocalDate()
            val midnight = date.plusDays(1).atStartOfDay(zone).toInstant()
            if (raw == null) return WidgetSnapshot(NoTimetable, midnight)
            val timetable = when (val result = TimetableValidator.validateStored(raw)) {
                is ValidationResult.Success -> result.timetable
                is ValidationResult.Failure -> return WidgetSnapshot(Error("Failed to load timetable"), midnight)
            }
            val day = DayKey.entries.firstOrNull { it.weekday.isoNumber == local.dayOfWeek.value }
                ?: return WidgetSnapshot(NoClassesToday("Friday"), midnight)
            if (isOffDuty) return WidgetSnapshot(NoClassesToday(day.label, "Day off \u2022 Alerts paused"), midnight)
            val periods = timetable.periods(day)
            if (periods.isEmpty()) return WidgetSnapshot(NoClassesToday(day.label), midnight)

            val minute = local.hour * 60 + local.minute
            val order = compareBy<Period>({ it.start.minutes }, { it.periodNumber })
            val current = periods.filter { minute in it.start.minutes until it.end.minutes }.minWithOrNull(order)
            val next = periods.filter { it.start.minutes > minute }.minWithOrNull(order)
            val state = Today(day.label, periods.size, current?.subject, next?.subject, next?.start?.format())

            // A repeated hour has two actual boundaries. A clock jump can change the
            // displayed class even if a nominal boundary falls inside the missing hour.
            val rules = zone.rules
            var nextRefresh = midnight
            rules.nextTransition(now)?.instant?.let { if (it < nextRefresh) nextRefresh = it }
            for (period in periods) {
                for (boundary in listOf(period.start, period.end)) {
                    val wallTime = date.atTime(boundary.minutes / 60, boundary.minutes % 60)
                    for (offset in rules.getValidOffsets(wallTime)) {
                        val instant = wallTime.toInstant(offset)
                        if (instant > now && instant < nextRefresh) nextRefresh = instant
                    }
                }
            }
            return WidgetSnapshot(state, nextRefresh)
        }
    }
}
