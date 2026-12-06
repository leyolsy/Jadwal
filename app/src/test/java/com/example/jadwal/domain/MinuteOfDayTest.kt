package com.example.jadwal.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MinuteOfDayTest {

    @Test
    fun `parses the Dart 12-hour grammar`() {
        assertEquals(MinuteOfDay.of(510), MinuteOfDay.parse("8:30 AM"))
        assertEquals(MinuteOfDay.of(510), MinuteOfDay.parse("08:30 AM"))
        assertEquals(MinuteOfDay.of(510), MinuteOfDay.parse("8:30am"))
        assertEquals(MinuteOfDay.of(840), MinuteOfDay.parse("2:00PM"))
        assertEquals(MinuteOfDay.of(840), MinuteOfDay.parse("2:00 pm"))
        assertEquals(MinuteOfDay.of(840), MinuteOfDay.parse("02:00 PM"))
        assertEquals(MinuteOfDay.of(720), MinuteOfDay.parse("12:00 PM"))
        assertEquals(MinuteOfDay.of(0), MinuteOfDay.parse("12:00 AM"))
    }

    @Test
    fun `parses the Dart 24-hour grammar`() {
        assertEquals(MinuteOfDay.of(840), MinuteOfDay.parse("14:00"))
        assertEquals(MinuteOfDay.of(510), MinuteOfDay.parse("08:30"))
        assertEquals(MinuteOfDay.of(0), MinuteOfDay.parse("0:00"))
        assertEquals(MinuteOfDay.of(720), MinuteOfDay.parse("12:00"))
        assertEquals(MinuteOfDay.of(1439), MinuteOfDay.parse("23:59"))
    }

    @Test
    fun `rejects everything outside the grammar`() {
        for (raw in listOf(
            "",
            "   ",
            "2 PM",
            "13:00 PM",
            "0:00 AM",
            "24:00",
            "2:60",
            "2:60 PM",
            "123:00",
            "8:30 XM",
            "tomorrow",
        )) {
            assertNull(raw, MinuteOfDay.parse(raw))
        }
    }

    @Test
    fun `formats canonically and wraps around midnight`() {
        assertEquals("12:00 AM", MinuteOfDay.of(0).format())
        assertEquals("8:05 AM", MinuteOfDay.of(485).format())
        assertEquals("12:00 PM", MinuteOfDay.of(720).format())
        assertEquals("2:00 PM", MinuteOfDay.of(840).format())
        assertEquals("11:59 PM", MinuteOfDay.of(1439).format())
        assertEquals("12:00 AM", MinuteOfDay.of(1440).format())
        assertEquals("1:00 AM", MinuteOfDay.of(1500).format())
    }

    @Test
    fun `every minute round trips through parse and format`() {
        for (minutes in 0 until 1440) {
            val formatted = MinuteOfDay.of(minutes).format()
            assertEquals(formatted, minutes, MinuteOfDay.parse(formatted)?.minutes)
        }
    }
}
