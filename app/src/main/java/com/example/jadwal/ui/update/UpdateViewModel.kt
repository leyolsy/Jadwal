package com.example.jadwal.ui.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.ui.components.FeedbackKind
import com.example.jadwal.update.ApkDownloader
import com.example.jadwal.update.ApkInstaller
import com.example.jadwal.update.AppRelease
import com.example.jadwal.update.DeviceArch
import com.example.jadwal.update.DeviceArchDetector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class UpdateViewModel(
    private val release: AppRelease,
    private val downloader: ApkDownloader,
    private val installer: ApkInstaller,
) : ViewModel() {

    private val detectedArch = DeviceArchDetector.detect()
    private val _state = MutableStateFlow(
        UpdateDialogState(
            arch = detectedArch,
            canInstall = installer.canInstall(),
            isDownloading = false,
            isInstalling = false,
            progress = 0f,
            receivedBytes = 0,
            totalBytes = 0,
            error = null,
            downloadedFile = null,
            activeArch = detectedArch,
        ),
    )
    val state: StateFlow<UpdateDialogState> = _state.asStateFlow()

    private val _effects = Channel<UpdateDialogEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var downloadJob: Job? = null

    /** Called on every resume so a permission granted in system Settings is seen. */
    fun refreshPermission() {
        val canInstall = installer.canInstall()
        _state.value = _state.value.copy(
            canInstall = canInstall,
            error = if (canInstall && _state.value.error?.contains("Permission") == true) {
                null
            } else {
                _state.value.error
            },
        )
    }

    fun startDownload(arch: DeviceArch) {
        val url = release.downloadUrlFor(arch) ?: return
        downloadJob?.cancel()
        val fileName = downloader.fileNameFor(release.tagName, arch)
        _state.value = _state.value.copy(
            isDownloading = true,
            isInstalling = false,
            progress = 0f,
            receivedBytes = 0,
            totalBytes = 0,
            error = null,
            downloadedFile = null,
            activeArch = arch,
        )
        downloadJob = viewModelScope.launch {
            try {
                val attempt = coroutineContext.job
                val file = downloader.download(url, fileName) { received, total, fraction ->
                    _state.update { current ->
                        if (attempt.isActive) current.copy(
                            receivedBytes = received,
                            totalBytes = total,
                            progress = fraction.coerceAtLeast(0f),
                        ) else current
                    }
                }
                _state.value = _state.value.copy(isDownloading = false, downloadedFile = file)
                if (installer.canInstall()) {
                    install()
                } else {
                    _state.value = _state.value.copy(
                        canInstall = false,
                        error = PERMISSION_DOWNLOAD_ERROR,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ensureActive()
                _state.value = _state.value.copy(
                    isDownloading = false,
                    error = DOWNLOAD_ERROR,
                )
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _state.value = _state.value.copy(
            isDownloading = false,
            progress = 0f,
            receivedBytes = 0,
            totalBytes = 0,
            downloadedFile = null,
            error = null,
        )
    }

    fun startBackgroundDownload(arch: DeviceArch) {
        val url = release.downloadUrlFor(arch) ?: return
        downloadJob?.cancel()
        downloadJob = null
        _state.value = _state.value.copy(isDownloading = false)
        viewModelScope.launch {
            val fileName = downloader.fileNameFor(release.tagName, arch)
            val title = "Jadwal ${release.tagName} (${arch.label})"
            val enqueued = try {
                withContext(Dispatchers.IO) {
                    downloader.enqueueBackground(url, fileName, title)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            if (enqueued) {
                // Message first: the collector is disposed when Dismiss closes the dialog.
                _effects.send(
                    UpdateDialogEffect.Message(
                        "Downloading in background... Check notification bar.",
                        FeedbackKind.Info,
                    ),
                )
                _effects.send(UpdateDialogEffect.Dismiss)
            } else {
                _state.value = _state.value.copy(error = BACKGROUND_ERROR)
            }
        }
    }

    fun install() {
        val file = _state.value.downloadedFile ?: return
        if (!installer.canInstall()) {
            _state.value = _state.value.copy(canInstall = false, error = PERMISSION_INSTALL_ERROR)
            installer.openInstallSettings()
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isInstalling = true, error = null)
            val launched = installer.install(file)
            _state.value = _state.value.copy(
                isInstalling = false,
                error = if (launched) null else INSTALL_ERROR,
            )
        }
    }

    fun openInstallSettings() {
        installer.openInstallSettings()
    }

    fun cancelIfDownloading() {
        if (_state.value.isDownloading) cancelDownload()
    }

    companion object {
        private const val PERMISSION_DOWNLOAD_ERROR =
            "Permission required: Please enable \"Install unknown apps\" for Jadwal in " +
                "Settings to complete the update."
        private const val PERMISSION_INSTALL_ERROR =
            "Permission required: Tap \"Enable in Settings\" below, then return to install."
        private const val DOWNLOAD_ERROR =
            "Direct download interrupted. You can retry, download in background, or open " +
                "the release page."
        private const val INSTALL_ERROR =
            "Could not launch installer. You can install the downloaded file via your " +
                "Files app or download in background."
        private const val BACKGROUND_ERROR =
            "Could not start the background download. Please try the direct download instead."

        fun factory(release: AppRelease, container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    UpdateViewModel(
                        release = release,
                        downloader = container.apkDownloader,
                        installer = container.apkInstaller,
                    ) as T
            }
    }
}
