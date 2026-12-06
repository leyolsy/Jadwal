package com.example.jadwal.ui.timings

import com.example.jadwal.domain.TimingProfile
import com.example.jadwal.ui.components.FeedbackKind

/** Everything the timing-profile screen renders; edits stay in this list until saved. */
data class PeriodTimingsUiState(
    val loading: Boolean = true,
    val profiles: List<TimingProfile> = emptyList(),
    val selectedId: String? = null,
    val periodCount: Int = 9,
    val activeProfileId: String? = null,
    val hasUnsavedProfileChanges: Boolean = false,
    val timetableModified: Boolean = false,
    val busy: Boolean = false,
) {
    val selectedProfile: TimingProfile?
        get() = profiles.firstOrNull { it.id == selectedId } ?: profiles.firstOrNull()

    val periodNumbers: List<Int> get() = (1..periodCount).toList()
}

sealed interface PeriodTimingsEffect {
    data class Message(val text: String, val kind: FeedbackKind) : PeriodTimingsEffect
}
