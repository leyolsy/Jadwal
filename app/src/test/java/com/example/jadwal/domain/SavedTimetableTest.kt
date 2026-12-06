package com.example.jadwal.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedTimetableTest {

    private fun period(
        number: Int = 7,
        subject: String = "HAD",
        classroom: String = "CL 6",
        start: String = "2:00 PM",
        end: String = "2:40 PM",
    ): Period = Period(
        periodNumber = number,
        subject = subject,
        classroom = classroom,
        start = requireNotNull(MinuteOfDay.parse(start)),
        end = requireNotNull(MinuteOfDay.parse(end)),
    )

    private fun timetable(teacher: String = "Dr. Dario", saturday: List<Period> = listOf(period())): Timetable {
        val empty = Timetable.empty(teacher)
        return empty.copy(days = empty.days + (DayKey.SATURDAY to saturday))
    }

    private fun saved(
        name: String = "Fall Semester",
        timetable: Timetable = timetable(),
    ): SavedTimetable = SavedTimetable(
        id = "12345",
        name = name,
        createdAt = LocalDateTime.of(2026, 9, 20, 0, 0, 0),
        updatedAt = LocalDateTime.of(2026, 9, 20, 0, 0, 0),
        data = timetable,
    )

    private fun golden(name: String): String =
        requireNotNull(javaClass.getResourceAsStream("/golden/$name")) {
            "missing golden resource $name"
        }.bufferedReader().use { it.readText() }

    @Test
    fun `library getters match the Dart model`() {
        val value = saved()
        assertEquals("Dr. Dario", value.teacher)
        assertEquals(1, value.totalClasses)
        assertEquals(listOf("Sat"), value.activeDays)
        assertEquals("2:00 PM \u2013 2:40 PM", value.timeSpan)
    }

    @Test
    fun `time span uses the earliest and latest times regardless of weekday order`() {
        val empty = Timetable.empty("Teacher")
        val value = saved(
            timetable = empty.copy(
                days = empty.days +
                    (DayKey.SATURDAY to listOf(period(start = "3:30 PM", end = "4:10 PM"))) +
                    (DayKey.THURSDAY to listOf(period(start = "8:00 AM", end = "8:40 AM"))),
            ),
        )

        assertEquals(listOf("Sat", "Thu"), value.activeDays)
        assertEquals("8:00 AM \u2013 4:10 PM", value.timeSpan)
    }

    @Test
    fun `library JSON round trips`() {
        val original = saved()
        val restored = SavedTimetable.fromJson(original.toJson())

        assertNotNull(restored)
        assertEquals(original.id, restored?.id)
        assertEquals(original.name, restored?.name)
        assertEquals(original.createdAt, restored?.createdAt)
        assertEquals(original.data, restored?.data)
    }

    @Test
    fun `numeric createdAt is coerced, not cast`() {
        val epochMillis = 1_758_326_400_000L
        val json = JSONObject().apply {
            put("id", "epoch_row")
            put("name", "Imported")
            put("createdAt", epochMillis)
            put("updatedAt", epochMillis)
            put("data", TimetableJson.toJsonObject(timetable()))
        }

        val restored = SavedTimetable.fromJson(json)
        assertNotNull(restored)
        val expected = Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDateTime()
        assertEquals(expected, restored?.createdAt)
        assertEquals(expected, restored?.updatedAt)
    }

    @Test
    fun `corrupt library rows are quarantined`() {
        val good = saved().toJson()

        assertNull(SavedTimetable.fromJson(JSONObject(good.toString().replace("\"12345\"", "\"\""))))

        val missingData = JSONObject().apply {
            put("id", "x")
            put("name", "No data")
            put("createdAt", "2026-09-20T00:00:00.000")
            put("updatedAt", "2026-09-20T00:00:00.000")
            put("data", JSONObject().put("teacher", "X"))
        }
        assertNull(SavedTimetable.fromJson(missingData))

        val badTime = JSONObject().apply {
            put("id", "x")
            put("name", "Bad slot")
            put("createdAt", "2026-09-20T00:00:00.000")
            put("updatedAt", "2026-09-20T00:00:00.000")
            put("data", JSONObject().put("teacher", "X").put("timetable", JSONArray()))
        }
        assertNull(SavedTimetable.fromJson(badTime))
    }

    @Test
    fun `jadwal envelope is byte-identical to the Dart golden`() {
        val empty = Timetable.empty("Prof. Alan")
        val value = SavedTimetable(
            id = "test_id",
            name = "Spring Schedule",
            createdAt = LocalDateTime.of(2026, 9, 20, 0, 0, 0),
            updatedAt = LocalDateTime.of(2026, 9, 20, 0, 0, 0),
            data = empty.copy(days = empty.days + (DayKey.SATURDAY to listOf(period()))),
        )

        assertEquals(golden("jadwal_envelope.json"), value.toFileContent())
    }

    @Test
    fun `jadwal envelope reads metadata and coerces a numeric createdAt`() {
        val raw = golden("jadwal_envelope.json")
        val envelope = JadwalEnvelope.read(raw)
        assertNotNull(envelope)
        assertEquals("test_id", envelope?.id)
        assertEquals("Spring Schedule", envelope?.name)
        assertEquals(LocalDateTime.of(2026, 9, 20, 0, 0, 0), envelope?.createdAt)
        assertEquals("Prof. Alan", envelope?.timetable?.teacher)

        val numeric = JSONObject(raw).put("createdAt", 1_758_326_400_000L)
        val fromNumeric = JadwalEnvelope.read(numeric.toString())
        assertNotNull(fromNumeric)
        assertEquals(
            Instant.ofEpochMilli(1_758_326_400_000L)
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime(),
            fromNumeric?.createdAt,
        )
    }

    @Test
    fun `jadwal envelope rejects foreign or broken documents`() {
        assertNull(JadwalEnvelope.read("not json"))
        assertNull(JadwalEnvelope.read("""{"app":"other","timetable":{}}"""))
        assertNull(JadwalEnvelope.read("""{"app":"jadwal","teacher":"X"}"""))
    }

    @Test
    fun `new library ids are unique UUIDs while imported ids are kept`() {
        val first = SavedTimetable.newId()
        val second = SavedTimetable.newId()
        assertTrue(first, Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$").matches(first))
        assertTrue(first != second)

        val epochId = saved().copy(id = "1758326400000")
        assertEquals("1758326400000", SavedTimetable.fromJson(epochId.toJson())?.id)
    }
}
