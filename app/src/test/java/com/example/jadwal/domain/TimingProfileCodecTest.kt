package com.example.jadwal.domain

import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.DeflaterOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimingProfileCodecTest {

    private fun slot(start: String, end: String): TimingSlot =
        TimingSlot(requireNotNull(MinuteOfDay.parse(start)), requireNotNull(MinuteOfDay.parse(end)))

    private val asciiProfile = TimingProfile(
        id = "test_profile",
        name = "Winter Timings",
        slots = linkedMapOf(
            1 to slot("8:30 AM", "9:15 AM"),
            2 to slot("9:20 AM", "10:05 AM"),
            3 to slot("10:20 AM", "11:05 AM"),
        ),
    )

    private fun golden(name: String): String =
        requireNotNull(javaClass.getResourceAsStream("/golden/$name")) {
            "missing golden resource $name"
        }.bufferedReader().use { it.readText() }

    private fun hexOf(payload: String): String {
        val padded = payload + "=".repeat((4 - payload.length % 4) % 4)
        return Base64.getUrlDecoder().decode(padded).joinToString("") { byte ->
            (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
        }
    }

    private fun zlibBase64(bytes: ByteArray): String {
        val out = ByteArrayOutputStream()
        DeflaterOutputStream(out).use { it.write(bytes) }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    @Test
    fun `compact payload is byte-identical to the Dart golden`() {
        val encoded = TimingProfileCodec.encode(asciiProfile)
        assertFalse(encoded.contains('='))
        assertEquals(golden("profile_ascii_3_slots.hex"), hexOf(encoded))
    }

    @Test
    fun `256-byte CJK name is cut on a codepoint boundary, byte-identically`() {
        val name = "学".repeat(85) + "x"
        assertEquals(256, name.toByteArray(Charsets.UTF_8).size)

        val profile = TimingProfile("cjk", name, linkedMapOf(1 to slot("8:30 AM", "9:15 AM")))
        val encoded = TimingProfileCodec.encode(profile)
        assertEquals(golden("profile_cjk_256_name.hex"), hexOf(encoded))

        val decoded = TimingProfileCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals("学".repeat(85), decoded?.name)
    }

    @Test
    fun `compact round trip preserves name, slots, and canonical times`() {
        val decoded = TimingProfileCodec.decode(TimingProfileCodec.encode(asciiProfile))
        assertNotNull(decoded)
        assertEquals("Winter Timings", decoded?.name)
        assertEquals(3, decoded?.slots?.size)
        assertEquals("8:30 AM", decoded?.slots?.get(1)?.start?.format())
        assertEquals("11:05 AM", decoded?.slots?.get(3)?.end?.format())
    }

    @Test
    fun `JSON fallback keeps padding and decodes`() {
        val fallback = TimingProfileCodec.encodeJsonFallback(asciiProfile)
        assertTrue(fallback.contains('='))
        val goldenFallback = golden("profile_ascii_json_fallback.payload").trim()
        assertTrue(goldenFallback.contains('='))

        for (payload in listOf(fallback, goldenFallback, goldenFallback.trimEnd('='))) {
            val decoded = TimingProfileCodec.decode(payload)
            assertNotNull("payload $payload", decoded)
            assertEquals("Winter Timings", decoded?.name)
            assertEquals(3, decoded?.slots?.size)
        }
    }

    @Test
    fun `zlib-wrapped compact payload decodes`() {
        val compact = TimingProfileCodec.encode(asciiProfile)
        val raw = Base64.getUrlDecoder().decode(
            compact + "=".repeat((4 - compact.length % 4) % 4),
        )
        val decoded = TimingProfileCodec.decode(zlibBase64(raw))
        assertNotNull(decoded)
        assertEquals("Winter Timings", decoded?.name)
        assertEquals(3, decoded?.slots?.size)
    }

    @Test
    fun `decoder accepts every documented wrapper`() {
        val payload = TimingProfileCodec.encode(asciiProfile)
        val cases = listOf(
            payload,
            "jadwal://profile?data=$payload",
            "JADWAL_PROFILE:$payload",
            "https://dariokisumo.github.io/p#$payload",
            "https://dariokisumo.github.io/p/$payload",
            "p/$payload",
        )

        for (raw in cases) {
            val decoded = TimingProfileCodec.decode(raw)
            assertNotNull("failed for $raw", decoded)
            assertEquals("failed for $raw", "Winter Timings", decoded?.name)
        }
    }

    @Test
    fun `decoder percent-decodes a wrapped JSON payload`() {
        val payload = golden("profile_ascii_json_fallback.payload").trim()
            .replace("+", "%2B")
            .replace("/", "%2F")
            .replace("=", "%3D")

        val decoded = TimingProfileCodec.decode("https://dariokisumo.github.io/p#$payload")
        assertNotNull(decoded)
        assertEquals("Winter Timings", decoded?.name)
        assertEquals(3, decoded?.slots?.size)
    }

    @Test
    fun `decoder accepts bare JSON`() {
        val raw = """{"id":"x","name":"Bare","slots":{"1":["8:30 AM","9:15 AM"]}}"""
        val decoded = TimingProfileCodec.decode(raw)
        assertNotNull(decoded)
        assertEquals("Bare", decoded?.name)
        assertEquals(1, decoded?.slots?.size)
    }

    @Test
    fun `decoder returns null on junk`() {
        for (raw in listOf(
            "",
            "{}",
            "invalid_data_here",
            "jadwal://profile?data=",
            "JADWAL_PROFILE:",
        )) {
            assertNull(raw, TimingProfileCodec.decode(raw))
        }
    }

    @Test
    fun `share text is byte-identical to the Dart implementation`() {
        assertEquals(
            golden("profile_ascii_share_text.txt"),
            TimingProfileCodec.formatShareText(asciiProfile),
        )
    }

    @Test
    fun `bell schedule is the shipped nine periods plus the extension rule`() {
        assertEquals(9, BellSchedule.slots.size)
        assertEquals("3:30 PM", BellSchedule.defaultTimingForPeriod(9).start.format())
        assertEquals("4:10 PM", BellSchedule.defaultTimingForPeriod(9).end.format())
        assertEquals("4:10 PM", BellSchedule.defaultTimingForPeriod(10).start.format())
        assertEquals("4:50 PM", BellSchedule.defaultTimingForPeriod(10).end.format())
        assertEquals("4:55 PM", BellSchedule.defaultTimingForPeriod(11).start.format())
        assertEquals("5:35 PM", BellSchedule.defaultTimingForPeriod(11).end.format())
    }

    @Test
    fun `default profile seeds the first timetable occurrence then the bell schedule`() {
        val timetable = Timetable.empty(teacher = "Teacher").let { empty ->
            empty.copy(
                days = empty.days + (
                    DayKey.SATURDAY to listOf(
                        Period(
                            periodNumber = 3,
                            subject = "ENG",
                            classroom = "CL 6",
                            start = requireNotNull(MinuteOfDay.parse("9:00 AM")),
                            end = requireNotNull(MinuteOfDay.parse("9:45 AM")),
                        ),
                    )
                    ),
            )
        }

        val profile = TimingProfile.defaultProfile(periodCount = 10, timetable = timetable)
        assertEquals("default", profile.id)
        assertEquals("Standard Schedule", profile.name)
        assertEquals("9:00 AM", profile.timingFor(3).start.format())
        assertEquals("8:50 AM", profile.timingFor(2).end.format())
        assertEquals("4:50 PM", profile.timingFor(10).end.format())
    }
}
