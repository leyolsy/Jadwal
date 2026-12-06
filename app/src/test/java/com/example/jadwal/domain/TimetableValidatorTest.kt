package com.example.jadwal.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableValidatorTest {

    private fun success(raw: String): ValidationResult.Success {
        val result = TimetableValidator.validate(raw)
        assertTrue("expected success, was $result", result is ValidationResult.Success)
        return result as ValidationResult.Success
    }

    private fun failure(raw: String): String {
        val result = TimetableValidator.validate(raw)
        assertTrue("expected failure, was $result", result is ValidationResult.Failure)
        return (result as ValidationResult.Failure).message
    }

    private fun timetableJson(periods: String, teacherKey: String = "\"teacher\": \"Mr. Dario\","): String =
        """
        {
          $teacherKey
          "timetable": {
            "saturday": [$periods],
            "sunday": [],
            "monday": [],
            "tuesday": [],
            "wednesday": [],
            "thursday": []
          }
        }
        """.trimIndent()

    private fun periodJson(
        period: String = "7",
        subject: String = "\"HAD\"",
        classroom: String = "\"CL 6\"",
        start: String = "\"2:00 PM\"",
        end: String = "\"2:40 PM\"",
        extra: String = "",
    ): String =
        """{"period": $period, "subject": $subject, "classroom": $classroom, "start": $start, "end": $end$extra}"""

    @Test
    fun `sanitizes markdown fences and chat preamble`() {
        val raw = """
            Here is your timetable JSON:
            ```json
            {
              "teacher": "Mr. Dario",
              "timetable": { "saturday": [${periodJson()}] }
            }
            ```
            Hope this helps!
        """.trimIndent()

        val result = success(raw)
        assertEquals("Mr. Dario", result.timetable.teacher)
        assertEquals(1, result.timetable.periods(DayKey.SATURDAY).size)
        assertEquals("2:00 PM", result.timetable.periods(DayKey.SATURDAY).first().start.format())
    }

    @Test
    fun `auto-heals missing day keys`() {
        val raw = """
            {
              "teacher": "Dr. Sarah",
              "timetable": { "saturday": [${periodJson()}] }
            }
        """.trimIndent()

        val result = success(raw)
        for (day in DayKey.entries) {
            if (day != DayKey.SATURDAY) {
                assertTrue(day.key, result.timetable.periods(day).isEmpty())
            }
        }
    }

    @Test
    fun `normalizes 24-hour and unspaced 12-hour times`() {
        val raw = timetableJson(
            periodJson(period = "\"3\"", start = "\"10:00am\"", end = "\"14:45\""),
            teacherKey = "\"teacher_name\": \"Prof. Smith\",",
        )

        val result = success(raw)
        val period = result.timetable.periods(DayKey.SATURDAY).single()
        assertEquals(3, period.periodNumber)
        assertEquals("10:00 AM", period.start.format())
        assertEquals("2:45 PM", period.end.format())
        assertEquals("Prof. Smith", result.timetable.teacher)
    }

    @Test
    fun `lowercases and trims day keys`() {
        val raw = """
            {
              "teacher": "Teacher",
              "timetable": {
                " Saturday ": [${periodJson(period = "1")}]
              }
            }
        """.trimIndent()

        val result = success(raw)
        assertEquals(1, result.timetable.periods(DayKey.SATURDAY).single().periodNumber)
    }

    @Test
    fun `both mixed and unrecognized-only imports report the offending day`() {
        val raw = """
            {
              "teacher": "Teacher",
              "timetable": {
                "friday": [${periodJson()}],
                "saturday": []
              }
            }
        """.trimIndent()

        assertTrue(failure(raw).contains("friday"))
        assertTrue(failure("""{"timetable":{"mon":[]}}""").contains("mon"))
    }

    @Test
    fun `repeated slots and unsupported periods are rejected on import and readable in old data`() {
        val first = periodJson()
        val second = periodJson(subject = "\"ENG\"")
        val duplicateRows = timetableJson("$first,$second")
        assertTrue(failure(duplicateRows).contains("period 7"))
        val legacy = TimetableValidator.validateStored(duplicateRows) as ValidationResult.Success
        assertEquals(listOf("HAD", "ENG"), legacy.timetable.periods(DayKey.SATURDAY).map { it.subject })

        for (number in listOf(-1, 0, 16)) {
            val raw = timetableJson(periodJson(period = number.toString()))
            assertTrue(failure(raw).contains("1 and 15"))
            val stored = TimetableValidator.validateStored(raw) as ValidationResult.Success
            assertEquals(number, stored.timetable.periods(DayKey.SATURDAY).single().periodNumber)
        }
        assertEquals(15, success(timetableJson(periodJson(period = "15"))).timetable.periods(DayKey.SATURDAY).single().periodNumber)
    }

    @Test
    fun `end must follow start while adjacent classes are valid`() {
        for (end in listOf("13:59", "14:00")) {
            val raw = timetableJson(periodJson(end = "\"$end\""))
            assertTrue(failure(raw).contains("must end after it starts"))
            assertTrue(TimetableValidator.validateStored(raw) is ValidationResult.Success)
        }
        val first = periodJson(period = "1", start = "\"09:00\"", end = "\"10:00\"")
        val second = periodJson(period = "2", start = "\"10:00\"", end = "\"11:00\"")
        assertEquals(2, success(timetableJson("$first,$second")).timetable.periods(DayKey.SATURDAY).size)
    }

    @Test
    fun `preserves unknown inner keys`() {
        val raw = timetableJson(
            periodJson(extra = """, "notes": "bring calculator", "roomCode": 12"""),
        )

        val period = success(raw).timetable.periods(DayKey.SATURDAY).single()
        assertEquals("bring calculator", period.extras["notes"])
        assertEquals(12, period.extras["roomCode"])
    }

    @Test
    fun `trims subject and classroom`() {
        val raw = timetableJson(
            periodJson(subject = "\"  ENG  \"", classroom = "\"  CL 6 \""),
        )

        val period = success(raw).timetable.periods(DayKey.SATURDAY).single()
        assertEquals("ENG", period.subject)
        assertEquals("CL 6", period.classroom)
    }

    @Test
    fun `defaults an empty teacher to Teacher`() {
        val result = success(timetableJson("", teacherKey = "\"name\": \"   \","))
        assertEquals("Teacher", result.timetable.teacher)
    }

    @Test
    fun `rejects a non-object top level`() {
        assertEquals(
            "The file does not contain a JSON object at the top level.",
            failure("[]"),
        )
        assertEquals(
            "The file does not contain a JSON object at the top level.",
            failure("not json at all"),
        )
    }

    @Test
    fun `rejects a missing timetable object`() {
        assertEquals(
            "Missing or invalid \"timetable\" field (expected an object).",
            failure("""{"teacher": "X"}"""),
        )
        assertEquals(
            "Missing or invalid \"timetable\" field (expected an object).",
            failure("""{"teacher": "X", "timetable": []}"""),
        )
    }

    @Test
    fun `rejects a non-list day`() {
        assertEquals(
            "The value for \"saturday\" must be a list of periods, but something else was found.",
            failure("""{"timetable": {"saturday": {}}}"""),
        )
    }

    @Test
    fun `rejects a non-object entry`() {
        assertEquals(
            "Entry #1 in \"saturday\" is not a valid object.",
            failure("""{"timetable": {"saturday": ["nope"]}}"""),
        )
    }

    @Test
    fun `rejects a missing period number`() {
        assertEquals(
            "Entry #1 in \"saturday\" is missing the \"period\" number.",
            failure(timetableJson("""{"subject": "HAD", "classroom": "CL 6", "start": "2:00 PM", "end": "2:40 PM"}""")),
        )
    }

    @Test
    fun `rejects a non-numeric period number`() {
        assertEquals(
            "Entry #1 in \"saturday\" has a non-numeric \"period\" value.",
            failure(timetableJson(periodJson(period = "\"seven\""))),
        )
    }

    @Test
    fun `rejects every missing required string field`() {
        val fields = mapOf(
            "subject" to """{"period": 1, "classroom": "CL 6", "start": "2:00 PM", "end": "2:40 PM"}""",
            "classroom" to """{"period": 1, "subject": "HAD", "start": "2:00 PM", "end": "2:40 PM"}""",
            "start" to """{"period": 1, "subject": "HAD", "classroom": "CL 6", "end": "2:40 PM"}""",
            "end" to """{"period": 1, "subject": "HAD", "classroom": "CL 6", "start": "2:00 PM"}""",
        )
        for ((field, entry) in fields) {
            assertEquals(
                "Entry #1 in \"saturday\" is missing a valid \"$field\" value.",
                failure(timetableJson(entry)),
            )
        }
    }

    @Test
    fun `rejects invalid start and end formats with the exact Dart copy`() {
        assertEquals(
            "Entry #1 in \"saturday\" has an invalid \"start\" time format (\"25:00\"). " +
                "Expected something like \"2:00 PM\" or \"14:00\".",
            failure(timetableJson(periodJson(start = "\"25:00\""))),
        )
        assertEquals(
            "Entry #1 in \"saturday\" has an invalid \"end\" time format (\"9:0\"). " +
                "Expected something like \"2:40 PM\" or \"14:40\".",
            failure(timetableJson(periodJson(end = "\"9:0\""))),
        )
    }

    @Test
    fun `tryParseAndNormalize mirrors the importer`() {
        assertNull(TimetableValidator.tryParseAndNormalize("garbage"))
        val timetable = TimetableValidator.tryParseAndNormalize(timetableJson(periodJson()))
        assertNotNull(timetable)
        assertEquals(1, timetable?.periods(DayKey.SATURDAY)?.size)
    }
}
