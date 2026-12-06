package com.example.jadwal.ui.setup

import android.graphics.Bitmap
import android.graphics.Matrix
import java.io.ByteArrayOutputStream

/** Pure rotation + JPEG encoding shared by the photo sheet and its Robolectric test. */
internal object ImageAlignment {

    fun sampledPhoto(open: () -> java.io.InputStream?): ByteArray? {
        val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { android.graphics.BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        val longest = maxOf(options.outWidth, options.outHeight)
        options.inSampleSize = 1
        while (longest.toLong() > 2048L * options.inSampleSize) options.inSampleSize *= 2
        options.inJustDecodeBounds = false
        val sampled = open()?.use { android.graphics.BitmapFactory.decodeStream(it, null, options) }
        return try { rotateJpeg(sampled, 0) } finally { sampled?.recycle() }
    }

    fun rotate(bitmap: Bitmap, quarterTurns: Int): Bitmap {
        val turns = quarterTurns % 4
        if (turns == 0) return bitmap
        val matrix = Matrix().apply { postRotate(turns * 90f) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun rotateJpeg(bitmap: Bitmap?, quarterTurns: Int): ByteArray? {
        if (bitmap == null) return null
        return runCatching {
            ByteArrayOutputStream().use { out ->
                rotate(bitmap, quarterTurns).compress(Bitmap.CompressFormat.JPEG, 90, out)
                out.toByteArray()
            }
        }.getOrNull()
    }
}
