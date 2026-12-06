package com.example.jadwal.data

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import com.example.jadwal.domain.ImportLimits
import java.io.IOException

/**
 * Reads the one payload an [Intent] carries, in the source's precedence order:
 * `data` URI → `data`/`payload`/`profile` extras → shared text → streamed
 * `data` file → `EXTRA_STREAM` (sketch §5.1). Streams are capped so a hostile
 * share cannot exhaust the heap.
 */
object FileIntake {
    private const val PROFILE_SCHEME = "jadwal://profile?data="

    fun read(intent: Intent, resolver: ContentResolver): String? {
        val data = intent.data

        if (data != null && data.scheme in URL_SCHEMES) return data.toString().takeIf(ImportLimits::accepts)

        val extra = intent.getStringExtra("data")
            ?: intent.getStringExtra("payload")
            ?: intent.getStringExtra("profile")
            ?: intent.extras?.getString("data")
        if (!extra.isNullOrBlank()) {
            if (!ImportLimits.accepts(extra)) return null
            val value = extra.trim()
            return if (value.startsWith("jadwal:") ||
                value.startsWith("http://") ||
                value.startsWith("https://") ||
                value.startsWith("JADWAL_PROFILE:")
            ) {
                value
            } else {
                PROFILE_SCHEME + value
            }
        }

        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf(ImportLimits::accepts)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        }

        if (data != null && (data.scheme == "content" || data.scheme == "file")) {
            readStream(data, resolver)?.let { return it }
        }

        if (intent.action == Intent.ACTION_SEND || intent.action == Intent.ACTION_VIEW) {
            val stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            if (stream != null) readStream(stream, resolver)?.let { return it }
        }

        return null
    }

    fun readStream(uri: Uri, resolver: ContentResolver): String? = try {
        resolver.openInputStream(uri)?.use { input ->
            ImportLimits.readBytes(input)?.toString(Charsets.UTF_8)?.trim()?.takeIf { it.isNotEmpty() }
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    private val URL_SCHEMES = setOf("jadwal", "https", "http")
}
