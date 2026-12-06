package com.example.jadwal.data

import android.util.Log
import java.time.LocalDate
import com.example.jadwal.domain.Timetable
import com.example.jadwal.notifications.NotificationScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * The only writer of the live timetable. Every mutator commits to DataStore first
 * and only then asks the alarm scheduler and widget to catch up, so a failing
 * effect can never lose a save (plan §6.5).
 */
class TimetableRepository(
    private val timetableStore: TimetableStore,
    private val overrideStore: OverrideStore,
    private val settingsRepository: SettingsRepository,
    private val scheduler: NotificationScheduler,
    private val widgetRefresher: WidgetRefresher,
    private val scope: CoroutineScope,
) {
    private val _timetable = MutableStateFlow<Timetable?>(null)
    val timetable: StateFlow<Timetable?> = _timetable.asStateFlow()

    val finishedPeriods = overrideStore.active

    /** The stored value stays authoritative; the UI may widen its render window (plan D5). */
    val periodCount: StateFlow<Int> = settingsRepository.periodCount

    private var observing = false

    /** Blocking boot read; callers run this off the main thread. */
    suspend fun load() {
        _timetable.value = timetableStore.read()
    }

    fun startObserving() {
        if (observing) return
        observing = true
        timetableStore.timetable.onEach { _timetable.value = it }.launchIn(scope)
    }

    suspend fun save(timetable: Timetable) {
        timetableStore.save(timetable)
        _timetable.value = timetable
        runEffects()
    }

    /** Saves the edit draft's timetable and period count in the store's one transaction. */
    suspend fun save(timetable: Timetable, periodCount: Int) {
        timetableStore.save(timetable, periodCount)
        _timetable.value = timetable
        settingsRepository.setPeriodCount(periodCount)
        runEffects()
    }

    /**
     * Publishes a timetable another writer already committed (profile apply,
     * library activate) and runs the scheduler/widget effects once.
     */
    suspend fun notifyTimetableWritten(timetable: Timetable) {
        _timetable.value = timetable
        runEffects()
    }

    suspend fun clear() {
        timetableStore.clear()
        _timetable.value = null
        runEffects()
    }

    suspend fun toggleFinished(date: LocalDate, savedId: String?, periodNumber: Int) =
        overrideStore.toggle(date, savedId, periodNumber)

    suspend fun setPeriodCount(count: Int) = settingsRepository.setPeriodCount(count)

    private suspend fun runEffects() {
        runCatching { scheduler.reconcile() }
            .onFailure { Log.w(TAG, "Alarm reschedule failed; timetable is still saved", it) }
        runCatching { widgetRefresher.refresh() }
            .onFailure { Log.w(TAG, "Widget refresh failed; timetable is still saved", it) }
    }

    private companion object {
        const val TAG = "TimetableRepository"
    }
}
