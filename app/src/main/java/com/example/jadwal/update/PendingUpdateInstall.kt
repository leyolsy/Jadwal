package com.example.jadwal.update

import android.net.Uri
import com.example.jadwal.update.ApkDownloader.CompletedDownload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Owns the installation offer across settings trips and navigation back to Home. */
internal class PendingUpdateInstall(
    private val resolve: suspend () -> CompletedDownload?,
    private val acknowledge: suspend (CompletedDownload) -> Unit,
    private val canInstall: () -> Boolean,
    private val openSettings: () -> Boolean,
    private val launchInstaller: (Uri) -> Boolean,
) {
    private val lock = Mutex()
    private val pending = MutableStateFlow<CompletedDownload?>(null)
    val offer = pending.asStateFlow()
    private var waitingForPermission: Long? = null

    enum class Result { Idle, OpenedSettings, Launched, Failed }

    suspend fun resume(): Result = lock.withLock {
        val download = resolve()
        pending.value = download
        val retryId = waitingForPermission
        waitingForPermission = null
        if (download != null && retryId == download.id && canInstall()) launch(download)
        else Result.Idle
    }

    suspend fun confirm(id: Long): Result = lock.withLock {
        val download = pending.value?.takeIf { it.id == id } ?: return@withLock Result.Idle
        if (canInstall()) return@withLock launch(download)
        if (!openSettings()) return@withLock Result.Failed
        waitingForPermission = id
        Result.OpenedSettings
    }

    suspend fun dismiss(id: Long) = lock.withLock {
        val download = pending.value?.takeIf { it.id == id } ?: return@withLock
        acknowledge(download)
        pending.value = null
        waitingForPermission = null
    }

    private suspend fun launch(download: CompletedDownload): Result {
        if (!launchInstaller(download.uri)) return Result.Failed
        acknowledge(download)
        pending.value = null
        return Result.Launched
    }
}
