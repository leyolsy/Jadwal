package com.example.jadwal.ui.library

import com.example.jadwal.domain.SavedTimetable
import com.example.jadwal.ui.components.FeedbackKind

/** The library list, pinned active entry included. */
data class SavedTimetablesUiState(
    val loading: Boolean = true,
    val entries: List<SavedTimetable> = emptyList(),
    val activeId: String? = null,
    val busy: Boolean = false,
) {
    val active: SavedTimetable?
        get() = entries.firstOrNull { it.id == activeId }

    val inactive: List<SavedTimetable>
        get() {
            val pinned = active ?: return entries
            return entries.filterNot { it.id == pinned.id }
        }
}

sealed interface SavedTimetablesEffect {
    data class Message(val text: String, val kind: FeedbackKind) : SavedTimetablesEffect
}
