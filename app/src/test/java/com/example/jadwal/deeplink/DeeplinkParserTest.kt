package com.example.jadwal.deeplink

import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.JadwalEnvelope
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimingProfile
import com.example.jadwal.domain.TimingProfileCodec
import com.example.jadwal.domain.TimingSlot
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeeplinkParserTest {

    private val profile = TimingProfile(
        id = "profile-1",
        name = "Morning",
        slots = linkedMapOf(
            1 to TimingSlot(MinuteOfDay.of(7 * 60 + 20), MinuteOfDay.of(8 * 60 + 5)),
            2 to TimingSlot(MinuteOfDay.of(8 * 60 + 5), MinuteOfDay.of(8 * 60 + 50)),
        ),
    )
    private val payload = TimingProfileCodec.encode(profile)

    private val timetable = Timetable(
        teacher = "Ms. Rao",
        days = DayKey.entries.associateWith { day ->
            if (day == DayKey.MONDAY) {
                listOf(
                    Period(
                        periodNumber = 1,
                        subject = "MATHEMATICS",
                        classroom = "CL 4",
                        start = MinuteOfDay.of(7 * 60 + 20),
                        end = MinuteOfDay.of(8 * 60 + 5),
                    ),
                )
            } else {
                emptyList()
            }
        },
    )
    private val timetableJson = """{"teacher":"Ms. Rao","timetable":{"monday":[
        {"period":1,"subject":"MATHEMATICS","classroom":"CL 4","start":"7:20 AM","end":"8:05 AM"}
    ]}}"""

    @Test
    fun `all four profile wrappers decode`() {
        val forms = listOf(
            "jadwal://profile?data=$payload",
            "https://dariokisumo.github.io/p#$payload",
            "https://dariokisumo.github.io/profile?data=$payload",
            "JADWAL_PROFILE:$payload",
            TimingProfileCodec.formatShareText(profile),
        )

        for (form in forms) {
            val inbound = DeeplinkParser.parse(form)
            assertTrue("$form did not parse as a profile", inbound is Inbound.Profile)
            val decoded = inbound as Inbound.Profile
            assertEquals("Morning", decoded.profile.name)
            assertEquals(2, decoded.profile.slots.size)
        }
    }

    @Test
    fun `bare profile json decodes`() {
        val inbound = DeeplinkParser.parse(profile.toJson().toString())

        assertTrue(inbound is Inbound.Profile)
        assertEquals("Morning", (inbound as Inbound.Profile).profile.name)
    }

    @Test
    fun `timetable json decodes with surrounding text`() {
        val inbound = DeeplinkParser.parse("Here is my timetable:\n$timetableJson\nthanks")

        assertTrue(inbound is Inbound.Timetable)
        assertEquals("Ms. Rao", (inbound as Inbound.Timetable).timetable.teacher)
        assertNull(inbound.name)
    }

    @Test
    fun `jadwal envelope keeps its name`() {
        val envelope = JadwalEnvelope(
            id = "saved-1",
            name = "Term 2",
            createdAt = LocalDateTime.of(2026, 11, 20, 8, 0),
            updatedAt = LocalDateTime.of(2026, 11, 20, 8, 0),
            timetable = timetable,
        )

        val inbound = DeeplinkParser.parse(JadwalEnvelope.write(envelope))

        assertTrue(inbound is Inbound.Timetable)
        assertEquals("Term 2", (inbound as Inbound.Timetable).name)
        assertEquals("Ms. Rao", inbound.timetable.teacher)
    }

    @Test
    fun `junk returns null`() {
        assertNull(DeeplinkParser.parse(null))
        assertNull(DeeplinkParser.parse("   "))
        assertNull(DeeplinkParser.parse("hello there"))
        assertNull(DeeplinkParser.parse("{not json}"))
        assertNull(DeeplinkParser.parse("JADWAL_PROFILE:not-base64!!!"))
    }

    @Test
    fun `duplicate deliverable is offered once while pending`() = runTest {
        val bus = DeeplinkBus()
        val inbound = DeeplinkParser.parse(timetableJson)!!

        assertTrue(bus.offer(timetableJson, inbound))
        assertFalse(bus.offer(timetableJson, inbound))
        assertEquals(1, bus.pendingCount())

        assertEquals(inbound, withTimeout(1_000) { bus.current.first { it != null }!!.let { bus.complete(it); it.inbound } })
        assertEquals(0, bus.pendingCount())

        assertTrue("a consumed link may be opened again", bus.offer(timetableJson, inbound))
    }
}
