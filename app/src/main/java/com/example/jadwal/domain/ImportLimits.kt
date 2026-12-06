package com.example.jadwal.domain

import java.io.ByteArrayOutputStream
import java.io.InputStream

/** The same limit applies to files, pasted text and decompressed profile data. */
internal object ImportLimits {
    const val MAX_BYTES = 2 * 1024 * 1024
    const val TOO_LARGE = "This import exceeds the 2 MiB limit."

    fun accepts(text: CharSequence): Boolean {
        if (text.length > MAX_BYTES) return false
        return text.length <= MAX_BYTES / 3 || text.toString().toByteArray(Charsets.UTF_8).size <= MAX_BYTES
    }

    fun readBytes(input: InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) return out.toByteArray()
            if (count > MAX_BYTES - out.size()) return null
            out.write(buffer, 0, count)
        }
    }
}
