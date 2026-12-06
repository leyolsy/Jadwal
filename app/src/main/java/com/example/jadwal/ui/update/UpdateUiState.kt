package com.example.jadwal.ui.update

import com.example.jadwal.ui.components.FeedbackKind
import com.example.jadwal.update.DeviceArch
import java.io.File

enum class UpdatePhase { Idle, Downloading, Downloaded }

data class UpdateDialogState(
    val arch: DeviceArch,
    val canInstall: Boolean,
    val isDownloading: Boolean,
    val isInstalling: Boolean,
    val progress: Float,
    val receivedBytes: Long,
    val totalBytes: Long,
    val error: String?,
    val downloadedFile: File?,
    val activeArch: DeviceArch,
) {
    val phase: UpdatePhase
        get() = when {
            isDownloading -> UpdatePhase.Downloading
            downloadedFile != null -> UpdatePhase.Downloaded
            else -> UpdatePhase.Idle
        }
}

sealed interface UpdateDialogEffect {
    data object Dismiss : UpdateDialogEffect
    data class Message(val text: String, val kind: FeedbackKind) : UpdateDialogEffect
}
