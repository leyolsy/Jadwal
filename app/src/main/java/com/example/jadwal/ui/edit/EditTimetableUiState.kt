package com.example.jadwal.ui.edit

import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.Period
import com.example.jadwal.ui.components.FeedbackKind

/** Everything the edit screen renders; the draft lives in the session, not here. */
data class EditTimetableUiState(
    val teacher: String = "",
    val periodCount: Int = 9,
    val days: Map<DayKey, List<Period>> = emptyMap(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val hasChanges: Boolean = false,
    val saving: Boolean = false,
) {
    fun period(day: DayKey, number: Int): Period? =
        days[day].orEmpty().firstOrNull { it.periodNumber == number }

    val periods: List<Int> get() = (1..periodCount).toList()
}

sealed interface EditTimetableEffect {
    data object Saved : EditTimetableEffect

    data class Message(val text: String, val kind: FeedbackKind) : EditTimetableEffect
}
