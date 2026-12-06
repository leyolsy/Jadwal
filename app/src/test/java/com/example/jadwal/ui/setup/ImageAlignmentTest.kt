package com.example.jadwal.ui.setup

import android.graphics.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ImageAlignmentTest {

    @Test
    fun `zero and four quarter turns return the original instance`() {
        val source = bitmap()
        assertSame(source, ImageAlignment.rotate(source, 0))
        assertSame(source, ImageAlignment.rotate(source, 4))
    }

    @Test
    fun `two turns keep dimensions while odd turns swap them`() {
        val two = ImageAlignment.rotate(bitmap(), 2)
        assertEquals(2, two.width)
        assertEquals(3, two.height)

        val one = ImageAlignment.rotate(bitmap(), 1)
        assertEquals(3, one.width)
        assertEquals(2, one.height)

        val three = ImageAlignment.rotate(bitmap(), 3)
        assertEquals(3, three.width)
        assertEquals(2, three.height)
    }

    @Test
    fun `jpeg bytes are produced for every rotation and null input stays null`() {
        val source = bitmap()
        for (turns in 1..3) {
            val bytes = ImageAlignment.rotateJpeg(source, turns)
            assertNotNull("turns=$turns", bytes)
            assertTrue("turns=$turns", bytes!!.isNotEmpty())
        }
        assertNull(ImageAlignment.rotateJpeg(null, 1))
    }

    private fun bitmap(): Bitmap = Bitmap.createBitmap(2, 3, Bitmap.Config.ARGB_8888)
}
