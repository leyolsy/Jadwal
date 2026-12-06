package com.example.jadwal.ui.home

import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.DutySchedule
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimingProfile
import com.example.jadwal.domain.Weekday
import com.example.jadwal.ui.components.FeedbackKind
import com.example.jadwal.update.AppRelease
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class PeriodStatus { Upcoming, Active, Finished }

enum class HomePhase { Loading, Ready, Error }

enum class HomeMenuAction { Edit, Replace, Misc, Theme, Update }

sealed interface HomeEffect {
    data object OpenSetup : HomeEffect
    data object OpenEdit : HomeEffect
    data object OpenMisc : HomeEffect
    data object OpenTheme : HomeEffect
    data object ConfirmReplace : HomeEffect
    data class ConfirmClipboardTimetable(val teacher: String) : HomeEffect
    data class ShowUpdate(val release: AppRelease) : HomeEffect
    data class Message(val text: String, val kind: FeedbackKind) : HomeEffect
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Available(val version: String) : UpdateState
    data class UpToDate(val version: String) : UpdateState
    data object Unreachable : UpdateState
}

sealed interface ClipboardOffer {
    val raw: String

    data class Profile(val profile: TimingProfile, override val raw: String) : ClipboardOffer

    data class Timetable(
        val timetable: com.example.jadwal.domain.Timetable,
        override val raw: String,
    ) : ClipboardOffer
}

data class HomeDay(
    val key: String,
    val label: String,
    val abbreviation: String,
    val date: LocalDate,
    val isToday: Boolean,
    val isRestDay: Boolean,
    val isOffDuty: Boolean = false,
    val isWeeklyOff: Boolean = false,
)

data class HomeUiState(
    val phase: HomePhase = HomePhase.Loading,
    val teacher: String = "",
    val selectedIndex: Int = 0,
    val dayPeriods: List<Period> = emptyList(),
    val allDayPeriods: Map<String, List<Period>> = emptyMap(),
    val weekDays: List<HomeDay> = emptyList(),
    val weekRangeLabel: String = "",
    val statusText: String = "",
    val isTodayOffDuty: Boolean = false,
    val isTodayRestDay: Boolean = false,
    val dutySchedule: DutySchedule = DutySchedule(),
    val notifMissing: Boolean = false,
    val exactAlarmMissing: Boolean = false,
    val overrides: Map<DayKey, Set<Int>> = emptyMap(),
    val update: UpdateState = UpdateState.Idle,
    val availableRelease: AppRelease? = null,
    val updateBannerDismissed: Boolean = false,
    val clipboardOffer: ClipboardOffer? = null,
    val showAllDoneOverride: Boolean = false,
    val showOffDayPeriods: Boolean = false,
    val now: LocalTime = LocalTime.now(),
    val loadError: String? = null,
) {
    val selectedDay: HomeDay? get() = weekDays.getOrNull(selectedIndex)
    val selectedDayKey: String? get() = selectedDay?.key
}

/** Dart `Period.status`, but evaluated against a supplied clock. */
fun Period.statusAt(now: LocalTime): PeriodStatus {
    val nowSeconds = now.toSecondOfDay()
    val startSeconds = start.minutes * 60
    val endSeconds = end.minutes * 60
    return when {
        nowSeconds < startSeconds -> PeriodStatus.Upcoming
        nowSeconds >= endSeconds -> PeriodStatus.Finished
        else -> PeriodStatus.Active
    }
}

/** Dart `Period.progress`: only an active period has a value. */
fun Period.progressAt(now: LocalTime): Float? {
    if (statusAt(now) != PeriodStatus.Active) return null
    val total = (end.minutes - start.minutes) * 60
    if (total <= 0) return null
    val elapsed = now.toSecondOfDay() - start.minutes * 60
    return (elapsed.toFloat() / total).coerceIn(0f, 1f)
}

/** Dart `Period.minutesUntilStart`, truncated like `Duration.inMinutes`. */
fun Period.minutesUntilStart(now: LocalTime): Int? {
    val startSeconds = start.minutes * 60
    if (now.toSecondOfDay() > startSeconds) return null
    return (startSeconds - now.toSecondOfDay()) / 60
}

/** Dart `Period.minutesRemaining`: at least 1 while the period is active. */
fun Period.minutesRemaining(now: LocalTime): Int? {
    if (statusAt(now) != PeriodStatus.Active) return null
    val remaining = (end.minutes * 60 - now.toSecondOfDay()) / 60
    return if (remaining <= 0) 1 else remaining
}

fun Period.gapInMinutes(next: Period): Int = next.start.minutes - end.minutes

/** Dart `Period.formatMinutes`: 65 -> "1h 5m", 45 -> "45m", 1 -> "1m". */
fun formatMinutes(totalMinutes: Int): String =
    if (totalMinutes >= 60) {
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        if (minutes > 0) "${hours}h ${minutes}m" else "${hours}h"
    } else {
        "${totalMinutes}m"
    }

/** Dart `Period.breakLabel`: midday ≥30 is lunch, ≤25 is recess, everything else a break. */
fun breakLabel(gapMinutes: Int, previous: Period): String {
    val endHour = previous.end.minutes / 60
    val isMidday = endHour in 12..14
    return when {
        gapMinutes >= 30 && isMidday -> "${formatMinutes(gapMinutes)} Lunch Break"
        gapMinutes <= 25 -> "${formatMinutes(gapMinutes)} Recess"
        else -> "${formatMinutes(gapMinutes)} Break"
    }
}

/**
 * The app-bar subtitle, byte-for-byte from `_appBarSubtitle`. Manual overrides
 * deliberately do not count here; the source only counts clock-finished periods.
 */
fun homeStatusText(
    todayKey: DayKey?,
    todayPeriods: List<Period>,
    now: LocalTime,
    isRestDay: Boolean = false,
    isOffDuty: Boolean = false,
): String {
    if (isRestDay || todayKey == null) return "Rest Day"
    if (isOffDuty) return "Day off \u2022 Alerts paused"
    if (todayPeriods.isEmpty()) return "No periods today"

    val active = todayPeriods.firstOrNull { it.statusAt(now) == PeriodStatus.Active }
    if (active != null) {
        return "Period ${active.periodNumber} \u2022 ${active.subject}"
    }

    val finishedCount = todayPeriods.count { it.statusAt(now) == PeriodStatus.Finished }
    if (finishedCount == todayPeriods.size) return "All done for today!"

    val next = todayPeriods.filter { it.statusAt(now) == PeriodStatus.Upcoming }
        .minWithOrNull(compareBy({ it.start.minutes }, { it.periodNumber }))
    if (next != null) {
        val minutes = next.minutesUntilStart(now)
        return if (minutes != null && minutes > 0) {
            "Next: ${next.subject} in ${formatMinutes(minutes)}"
        } else {
            "Next: ${next.subject}"
        }
    }

    return "${todayPeriods.size} periods today"
}

fun isAllDoneForToday(
    periods: List<Period>,
    overrides: Set<Int>,
    isToday: Boolean,
    showAllDoneOverride: Boolean,
    now: LocalTime,
): Boolean = isToday && !showAllDoneOverride && periods.isNotEmpty() &&
    periods.all { it.statusAt(now) == PeriodStatus.Finished || it.periodNumber in overrides }

/** Calendar key for [date]; Friday is the one day without a timetable column. */
fun calendarKey(date: LocalDate): String {
    val weekday = Weekday.fromIsoNumber(date.dayOfWeek.value) ?: Weekday.FRIDAY
    return when (weekday) {
        Weekday.FRIDAY -> "friday"
        Weekday.SATURDAY -> DayKey.SATURDAY.key
        Weekday.SUNDAY -> DayKey.SUNDAY.key
        Weekday.MONDAY -> DayKey.MONDAY.key
        Weekday.TUESDAY -> DayKey.TUESDAY.key
        Weekday.WEDNESDAY -> DayKey.WEDNESDAY.key
        Weekday.THURSDAY -> DayKey.THURSDAY.key
    }
}

/** Saturday-based week containing [today], matching `_currentWeekDates`. */
fun currentWeekDays(today: LocalDate): List<HomeDay> {
    val start = today.minusDays(((today.dayOfWeek.value + 1) % 7).toLong())
    return List(7) { index ->
        val date = start.plusDays(index.toLong())
        val key = calendarKey(date)
        val weekday = Weekday.fromIsoNumber(date.dayOfWeek.value) ?: Weekday.FRIDAY
        HomeDay(
            key = key,
            label = weekday.label,
            abbreviation = weekday.abbreviation,
            date = date,
            isToday = date == today,
            isRestDay = key == "friday",
        )
    }
}

fun weekRangeLabel(days: List<HomeDay>): String {
    if (days.isEmpty()) return ""
    val start = days.first().date
    val end = days.last().date
    return when {
        start.year == end.year && start.month == end.month ->
            "${start.dayOfMonth}\u2013${end.dayOfMonth} ${
                end.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
            }"
        start.year == end.year ->
            "${start.format(shortMonthDay)} \u2013 ${end.format(shortMonthDay)}, ${end.year}"
        else ->
            "${start.format(compactDate)} \u2013 ${end.format(compactDate)}"
    }
}

private val shortMonthDay = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private val compactDate = DateTimeFormatter.ofPattern("M/d/yyyy", Locale.ENGLISH)
