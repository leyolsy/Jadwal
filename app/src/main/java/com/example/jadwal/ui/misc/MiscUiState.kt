package com.example.jadwal.ui.misc

import com.example.jadwal.domain.DutySchedule
import com.example.jadwal.ui.components.FeedbackKind
import com.example.jadwal.ui.home.HomeDay

/** Settings-index state: counts/names, duty schedule, plus the three system-permission flags. */
data class MiscUiState(
    val periodCount: Int = 9,
    val activeProfileName: String = "Default",
    val savedCount: Int = 0,
    val activeTimetableName: String = "Active",
    val dutySchedule: DutySchedule = DutySchedule(),
    val weekDays: List<HomeDay> = emptyList(),
    val notifGranted: Boolean = false,
    val exactAlarmGranted: Boolean = false,
    val batteryOptimized: Boolean = false,
)

sealed interface MiscEffect {
    data class Message(val text: String, val kind: FeedbackKind) : MiscEffect
}
