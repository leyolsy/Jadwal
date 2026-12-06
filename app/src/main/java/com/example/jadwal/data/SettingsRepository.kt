package com.example.jadwal.data

import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.DutySchedule
import com.example.jadwal.notifications.NotificationScheduler
import com.example.jadwal.ui.theme.Accent
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * Theme, accent, stored period count, and duty-off schedule. The root reads the
 * first two as a [StateFlow] so a theme change repaints without re-reading disk.
 */
class SettingsRepository(
    private val store: SettingsStore,
    private val scope: CoroutineScope,
    private val scheduler: NotificationScheduler? = null,
    private val widgetRefresher: WidgetRefresher? = null,
) {
    data class Snapshot(val themeMode: String, val accentName: String, val periodCount: Int)

    private val _themeMode = MutableStateFlow(DEFAULT_THEME)
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _accent = MutableStateFlow(Accent.DEFAULT)
    val accent: StateFlow<Accent> = _accent.asStateFlow()

    private val _periodCount = MutableStateFlow(DEFAULT_PERIOD_COUNT)
    val periodCount: StateFlow<Int> = _periodCount.asStateFlow()

    private val _dutySchedule = MutableStateFlow(DutySchedule())
    val dutySchedule: StateFlow<DutySchedule> = _dutySchedule.asStateFlow()

    private var observing = false

    /** Blocking boot read; callers run this off the main thread. */
    suspend fun load() {
        val snapshot = store.read()
        _themeMode.value = snapshot.themeMode
        _accent.value = Accent.fromKey(snapshot.accentName)
        _periodCount.value = snapshot.periodCount
        _dutySchedule.value = snapshot.dutySchedule
    }

    fun startObserving() {
        if (observing) return
        observing = true
        store.themeMode.onEach { _themeMode.value = it }.launchIn(scope)
        store.accentName.onEach { _accent.value = Accent.fromKey(it) }.launchIn(scope)
        store.periodCount.onEach { _periodCount.value = it }.launchIn(scope)
        store.dutySchedule.onEach { _dutySchedule.value = it }.launchIn(scope)
    }

    fun snapshot(): Snapshot = Snapshot(
        themeMode = _themeMode.value,
        accentName = _accent.value.key,
        periodCount = _periodCount.value,
    )

    suspend fun setThemeMode(mode: String) {
        require(mode in THEME_MODES) { "Unknown theme mode: $mode" }
        store.setThemeMode(mode)
        _themeMode.value = mode
    }

    suspend fun setAccent(accent: Accent) {
        store.setAccentName(accent.key)
        _accent.value = accent
    }

    suspend fun setPeriodCount(count: Int) {
        require(count in MIN_PERIODS..MAX_PERIODS) { "Period count outside $MIN_PERIODS..$MAX_PERIODS" }
        store.setPeriodCount(count)
        _periodCount.value = count
    }

    suspend fun toggleDayStatus(date: LocalDate, today: LocalDate = LocalDate.now()) {
        updateDutySchedule(_dutySchedule.value.toggleDayStatus(date, today))
    }

    suspend fun toggleOffDate(date: LocalDate, today: LocalDate = LocalDate.now()) {
        updateDutySchedule(_dutySchedule.value.toggleDate(date, today))
    }

    suspend fun toggleWeeklyOffDay(day: DayKey, today: LocalDate = LocalDate.now()) {
        updateDutySchedule(_dutySchedule.value.toggleWeeklyDay(day, today))
    }

    suspend fun clearDutySchedule() {
        updateDutySchedule(DutySchedule())
    }

    private suspend fun updateDutySchedule(next: DutySchedule) {
        store.setDutySchedule(next)
        _dutySchedule.value = next
        runCatching { scheduler?.reconcile() }
        runCatching { widgetRefresher?.refresh() }
    }

    suspend fun isClipboardDismissed(text: String): Boolean = store.isClipboardDismissed(text)

    suspend fun markClipboardDismissed(text: String) {
        store.markClipboardDismissed(text)
    }

    companion object {
        const val DEFAULT_THEME = "system"
        const val DEFAULT_PERIOD_COUNT = 9
        const val MIN_PERIODS = 1
        const val MAX_PERIODS = 15
        private val THEME_MODES = setOf("system", "light", "dark")
    }
}
