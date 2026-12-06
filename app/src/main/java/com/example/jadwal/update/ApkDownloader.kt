package com.example.jadwal.update

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.example.jadwal.data.SettingsStore
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.zip.ZipFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Two download paths: an in-app stream with progress, or the system
 * [DownloadManager]. The system path persists its id and resolves the finished
 * file on the next launch, so no runtime receiver is needed (§9-12).
 */
class ApkDownloader(
    private val context: Context,
    private val settingsStore: SettingsStore,
    private val connect: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) {
    private val directTransfer = Mutex()

    fun downloadDirectory(): File =
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(context.cacheDir, "updates")

    fun fileNameFor(tagName: String, arch: DeviceArch): String {
        val safeTag = tagName.trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifEmpty { "update" }
        return "jadwal-$safeTag-${arch.label}.apk"
    }

    suspend fun download(
        url: String,
        fileName: String,
        onProgress: (received: Long, total: Long, fraction: Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        directTransfer.withLock {
            val directory = downloadDirectory()
            directory.mkdirs()
            val target = File(directory, safeFileName(fileName))
            val partial = File.createTempFile("jadwal-", ".part", directory)

            var connection: HttpURLConnection? = null
            try {
                connection = connect(URL(url)).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    setRequestProperty("User-Agent", "Jadwal-Android-App")
                    setRequestProperty(
                        "Accept",
                        "application/octet-stream, application/vnd.android.package-archive, */*",
                    )
                }
                val status = connection.responseCode
                if (status != HttpURLConnection.HTTP_OK) {
                    throw IOException("Download failed (HTTP $status)")
                }

                val total = connection.contentLengthLong
                var received = 0L
                connection.inputStream.use { input ->
                    partial.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            currentCoroutineContext().ensureActive()
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            received += read
                            val fraction = if (total > 0) {
                                (received.toFloat() / total).coerceIn(0f, 1f)
                            } else {
                                -1f
                            }
                            onProgress(received, total, fraction)
                        }
                    }
                }

                if (total >= 0 && received != total) throw IOException("Download is incomplete.")
                ZipFile(partial).use {
                    if (it.getEntry("AndroidManifest.xml") == null) throw IOException("Invalid APK file.")
                }
                currentCoroutineContext().ensureActive()
                if (!partial.renameTo(target)) throw IOException("Could not finish saving the APK.")
                target
            } finally {
                partial.delete()
                connection?.disconnect()
            }
        }
    }

    suspend fun enqueueBackground(url: String, fileName: String, title: String): Boolean {
        val manager = context.getSystemService(DownloadManager::class.java) ?: return false
        val id = try {
            val safeName = safeFileName(fileName)

            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(title)
                setDescription("Downloading Jadwal update...")
                setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED,
                )
                setMimeType(APK_MIME)
                setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "${UUID.randomUUID()}-$safeName")
            }
            manager.enqueue(request)
        } catch (_: Exception) {
            return false
        }

        try {
            settingsStore.setPendingDownloadId(id)
        } catch (e: CancellationException) {
            manager.remove(id)
            throw e
        } catch (_: Exception) {
            manager.remove(id)
            return false
        }
        return true
    }

    data class CompletedDownload(val id: Long, val uri: Uri)

    suspend fun resolveCompletedDownload(): CompletedDownload? = withContext(Dispatchers.IO) {
        val id = settingsStore.readPendingDownloadId() ?: return@withContext null
        val manager = context.getSystemService(DownloadManager::class.java) ?: return@withContext null
        manager.query(DownloadManager.Query().setFilterById(id))?.use { cursor ->
            if (!cursor.moveToFirst()) {
                settingsStore.clearPendingDownloadId(id)
                return@use null
            }
            when (cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                DownloadManager.STATUS_SUCCESSFUL ->
                    manager.getUriForDownloadedFile(id)?.let { CompletedDownload(id, it) }
                DownloadManager.STATUS_FAILED -> {
                    settingsStore.clearPendingDownloadId(id)
                    null
                }
                else -> null
            }
        }
    }

    suspend fun acknowledge(download: CompletedDownload) {
        settingsStore.clearPendingDownloadId(download.id)
    }

    private fun safeFileName(fileName: String): String =
        fileName.substringAfterLast('/').substringAfterLast('\\').trim()
            .ifEmpty { "jadwal-update.apk" }

    private companion object {
        const val APK_MIME = "application/vnd.android.package-archive"
    }
}
