package com.example.jadwal.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SemVerTest {

    @Test
    fun `newer patch is newer`() {
        assertTrue(SemVer.isNewer("v2.10.5", "2.10.4"))
    }

    @Test
    fun `newer minor is newer`() {
        assertTrue(SemVer.isNewer("v2.11.0", "2.10.4"))
    }

    @Test
    fun `newer major is newer`() {
        assertTrue(SemVer.isNewer("v3.0.0", "2.10.4"))
    }

    @Test
    fun `equal versions are not newer`() {
        assertFalse(SemVer.isNewer("v2.10.4", "2.10.4"))
    }

    @Test
    fun `older versions are not newer`() {
        assertFalse(SemVer.isNewer("v2.10.3", "2.10.4"))
        assertFalse(SemVer.isNewer("v2.9.5", "2.10.4"))
    }

    @Test
    fun `missing fields are padded with zero`() {
        assertEquals(SemVer(2, 10, 0), SemVer.parse("2.10"))
        assertFalse(SemVer.isNewer("2.10", "2.10.0"))
        assertTrue(SemVer.isNewer("2.10.1", "2.10"))
    }

    @Test
    fun `fourth field is ignored`() {
        assertEquals(SemVer(2, 10, 5), SemVer.parse("2.10.5.9"))
        assertFalse(SemVer.isNewer("2.10.5.9", "2.10.5"))
    }

    @Test
    fun `suffixes are ignored`() {
        assertEquals(SemVer(2, 10, 5), SemVer.parse("v2.10.5-beta"))
        assertTrue(SemVer.isNewer("v2.10.5-beta", "2.10.4"))
        assertFalse(SemVer.isNewer("v2.10.4-rc1", "2.10.4"))
        assertFalse(SemVer.isNewer("v2.10.4", "2.10.4+67"))
        assertTrue(SemVer.isNewer("v2.10.9+70", "2.10.8"))
        assertFalse(SemVer.isNewer("v2.10.9+71", "2.10.9+70"))
    }

    @Test
    fun `non numeric fields become zero`() {
        assertEquals(SemVer(2, 0, 5), SemVer.parse("v2.x.5"))
        assertTrue(SemVer.isNewer("2.0.5", "2.0.4"))
    }

    @Test
    fun `malformed input is not newer`() {
        assertFalse(SemVer.isNewer("", "2.10.8"))
        assertFalse(SemVer.isNewer("release", "2.10.8"))
    }

    @Test
    fun `comparison is field wise`() {
        assertTrue(SemVer(2, 11, 0) > SemVer(2, 10, 9))
        assertTrue(SemVer(2, 10, 0) > SemVer(2, 9, 99))
        assertEquals(0, SemVer(2, 10, 0).compareTo(SemVer(2, 10, 0)))
    }
}
