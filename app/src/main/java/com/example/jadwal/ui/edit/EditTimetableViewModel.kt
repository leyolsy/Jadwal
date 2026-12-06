package com.example.jadwal.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.data.SettingsRepository
import com.example.jadwal.data.TimetableRepository
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.Timetable
import com.example.jadwal.ui.components.FeedbackKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * Owns one [EditSession] draft. Repository emissions only reseed the draft while it
 * is clean, so a background write can never clobber unsaved edits.
 */
class EditTimetableViewModel(
    private val timetableRepository: TimetableRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val seededTimetable: Timetable =
        timetableRepository.timetable.value ?: Timetable.empty()
    private var teacher: String = seededTimetable.teacher
    private var session = EditSession(seededTimetable, settingsRepository.periodCount.value)

    private val _state = MutableStateFlow(
        EditTimetableUiState(
            teacher = teacher,
            periodCount = session.periodCount,
            days = session.days,
            canUndo = session.canUndo,
            canRedo = session.canRedo,
            hasChanges = session.hasChanges,
        ),
    )
    val state: StateFlow<EditTimetableUiState> = _state.asStateFlow()

    private val _effects = Channel<EditTimetableEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            combine(
                timetableRepository.timetable,
                settingsRepository.periodCount,
            ) { timetable, periodCount -> timetable to periodCount }
                .collect { (timetable, storedCount) ->
                    if (session.hasChanges || _state.value.saving) return@collect
                    val next = timetable ?: Timetable.empty()
                    val days = DayKey.entries.associateWith { day ->
                        next.days[day].orEmpty().sortedBy(Period::periodNumber)
                    }
                    val count = maxOf(
                        storedCount,
                        days.values.flatten().maxOfOrNull(Period::periodNumber) ?: 0,
                    ).coerceIn(1, EditSession.MAX_PERIODS)
                    if (days == session.days && next.teacher == teacher && count == session.periodCount) {
                        return@collect
                    }
                    teacher = next.teacher
                    session = EditSession(next, storedCount)
                    publish()
                }
        }
    }

    fun setPeriod(
        day: DayKey,
        number: Int,
        subject: String,
        classroom: String,
        start: MinuteOfDay,
        end: MinuteOfDay,
    ): Boolean {
        val result = session.setPeriod(day, number, subject, classroom, start, end)
        if (result) publish()
        return result
    }

    fun deletePeriod(day: DayKey, number: Int, record: Period? = null): Boolean {
        val result = session.deletePeriod(day, number, record)
        if (result) publish()
        return result
    }

    fun addColumn(): Boolean {
        val result = session.addColumn()
        if (result) publish()
        return result
    }

    fun removeColumn(number: Int): Boolean {
        val result = session.removeColumn(number)
        if (result) publish()
        return result
    }

    fun reorder(day: DayKey, from: Int, to: Int, record: Period? = null): ReorderOutcome {
        val outcome = session.reorder(day, from, to, record)
        if (outcome == ReorderOutcome.Moved) publish()
        return outcome
    }

    fun undo(): Boolean {
        val result = session.undo()
        if (result) publish()
        return result
    }

    fun redo(): Boolean {
        val result = session.redo()
        if (result) publish()
        return result
    }

    /** Writes the timetable and drafted period count together, then clears history. */
    fun save() {
        if (_state.value.saving) return
        if (!session.hasChanges) {
            viewModelScope.launch { _effects.send(EditTimetableEffect.Saved) }
            return
        }

        val timetable = session.toTimetable(teacher)
        val submitted = session.snapshot
        _state.value = _state.value.copy(saving = true)
        viewModelScope.launch {
            try {
                timetableRepository.save(timetable, submitted.periodCount)
                session.markSaved(submitted)
                publish(saving = false)
                if (!session.hasChanges) _effects.send(EditTimetableEffect.Saved)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.value = _state.value.copy(saving = false)
                _effects.send(
                    EditTimetableEffect.Message(
                        "Failed to save. Please try again.",
                        FeedbackKind.Error,
                    ),
                )
            }
        }
    }

    private fun publish(saving: Boolean = _state.value.saving) {
        _state.value = EditTimetableUiState(
            teacher = teacher,
            periodCount = session.periodCount,
            days = session.days,
            canUndo = session.canUndo,
            canRedo = session.canRedo,
            hasChanges = session.hasChanges,
            saving = saving,
        )
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    EditTimetableViewModel(
                        timetableRepository = container.timetableRepository,
                        settingsRepository = container.settingsRepository,
                    ) as T
            }
    }
}
