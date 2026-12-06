package com.example.jadwal.data

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The share capabilities used by the profile and timetable screens. Files go to
 * the app's external downloads directory, the only path the FileProvider exposes.
 */
class ShareService(private val context: Context) {

    fun shareText(text: String, title: String = "Share Timing Profile"): Boolean = try {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(send, title)
        context.startActivity(chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Exception) {
        false
    }

    fun shareFile(
        fileName: String,
        content: String,
        title: String = "Share Timetable",
        mimeType: String = "*/*",
        targetPackage: String? = null,
    ): Boolean = try {
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return false
        val file = File(directory, sanitize(fileName))
        file.writeText(content, Charsets.UTF_8)
        dispatch(file, fileName, title, mimeType, targetPackage)
    } catch (_: Exception) {
        false
    }

    /** Binary sibling of [shareFile] for the aligned timetable photo. */
    fun shareImage(
        fileName: String,
        bytes: ByteArray,
        title: String,
        text: String?,
        targetPackage: String? = null,
    ): Boolean = try {
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return false
        val file = File(directory, sanitize(fileName))
        file.writeBytes(bytes)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (text != null) putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_TITLE, title)
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!targetPackage.isNullOrBlank()) setPackage(targetPackage)
        }
        launch(send, title)
    } catch (_: Exception) {
        false
    }

    /**
     * Writes into public Downloads through MediaStore on API 29+; older devices
     * use the app's external Downloads directory because no storage permission
     * is declared (plan §8.2).
     */
    suspend fun saveToDownloads(fileName: String, content: String): String? =
        withContext(Dispatchers.IO) {
            try {
                val name = sanitize(fileName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val resolver = context.contentResolver
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                        put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                        put(
                            MediaStore.MediaColumns.RELATIVE_PATH,
                            Environment.DIRECTORY_DOWNLOADS,
                        )
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext null
                    try {
                        val stream = resolver.openOutputStream(uri)
                            ?: throw java.io.IOException("Cannot open the Downloads file")
                        stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                        values.clear()
                        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                        check(resolver.update(uri, values, null, null) == 1)
                        "Downloads/$name"
                    } catch (_: Exception) {
                        resolver.delete(uri, null, null)
                        null
                    }
                } else {
                    val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                        ?: return@withContext null
                    val file = File(directory, name)
                    file.writeText(content, Charsets.UTF_8)
                    file.absolutePath
                }
            } catch (_: Exception) {
                null
            }
        }

    private fun dispatch(
        file: File,
        fileName: String,
        title: String,
        mimeType: String,
        targetPackage: String?,
    ): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val effectiveMime = when {
            fileName.endsWith(".json", ignoreCase = true) -> "application/json"
            fileName.endsWith(".jadwal", ignoreCase = true) -> "*/*"
            else -> mimeType
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = effectiveMime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, title)
            putExtra(Intent.EXTRA_SUBJECT, title)
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!targetPackage.isNullOrBlank()) setPackage(targetPackage)
        }
        return launch(send, title)
    }

    private fun launch(send: Intent, title: String): Boolean {
        val intent = if (send.`package` == null) {
            Intent.createChooser(send, title)
        } else {
            send
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    /** Keeps the provider under its own directory even if the caller passes a path. */
    private fun sanitize(fileName: String): String {
        val name = fileName.substringAfterLast('/').substringAfterLast('\\').trim()
        return name.ifEmpty { "timetable.jadwal" }
    }
}
