package com.example.jadwal.boot

/** What the root needs before it can paint the first real frame. */
data class BootSettings(
    val themeMode: String,
    val accentName: String,
    val periodCount: Int,
)

/** Snapshot produced off the main thread and handed to [BootViewModel]. */
data class BootSnapshot(
    val settings: BootSettings,
    val startOnHome: Boolean,
)

sealed interface BootState {
    data object Loading : BootState

    data class Ready(val settings: BootSettings, val startOnHome: Boolean) : BootState

    data class Failed(val message: String) : BootState
}
