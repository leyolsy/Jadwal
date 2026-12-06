package com.example.jadwal.ui.setup

import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.Timetable
import com.example.jadwal.ui.components.FeedbackKind

enum class SetupStep { Welcome, One, Two, Three }

data class SetupUiState(
    val step: SetupStep = SetupStep.Welcome,
    val stepOneExpanded: Boolean = true,
    val stepOneComplete: Boolean = false,
    val parsed: Timetable? = null,
    val rawText: String = "",
    val showManualEditor: Boolean = false,
    val error: String? = null,
    val processing: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val alarmsEnabled: Boolean = false,
    val promptCopied: Boolean = false,
    val launchedAssistant: String? = null,
    val installedAssistants: Set<String> = emptySet(),
)

sealed interface SetupEffect {
    data object Imported : SetupEffect
    data class Message(val text: String, val kind: FeedbackKind) : SetupEffect
}

/** The exact prompt copied beside the photo (source `kTimetablePrompt`). */
const val TIMETABLE_PROMPT: String = """Analyze the attached image of a teacher's weekly timetable and extract the schedule into a structured JSON format.

### 1. Orientation & Grid Reading
- The image may be rotated (portrait or landscape). Locate the days header row and the period/time column to correctly orient your reading of the grid, regardless of the camera angle.
- Read the exact start and end times for each of the 9 periods directly from the image headers. Do not guess or assume times.

### 2. Data Extraction Rules
- **Days:** Map abbreviations to full lowercase keys: Sa (saturday), Su (sunday), Mo (monday), Tu (tuesday), We (wednesday), Th (thursday).
- **Cells:** Each occupied cell contains a subject code (e.g., ENG, HAD, TMN) and a classroom (e.g., CL 6). 
- **Empty Cells:** Ignore them completely. Only output objects for cells that contain a subject.
- **Time Format:** Format all extracted times into standard 12-hour AM/PM format (e.g., "2:00 PM").

### 3. Output Rules
- Output **ONLY** the JSON inside a standard markdown code block. 
- Absolutely no greetings, explanations, formatting notes, or conversational text before or after the JSON block.

### Expected JSON Schema
Return exactly this structure, populated with the real data from the image:

```json
{
  "teacher": "TEACHER NAME",
  "timetable": {
    "saturday": [
      {
        "period": 7,
        "subject": "HAD",
        "classroom": "CL 6",
        "start": "2:00 PM",
        "end": "2:40 PM"
      }
    ],
    "sunday": [],
    "monday": [],
    "tuesday": [],
    "wednesday": [],
    "thursday": []
  }
}
```"""

/** Source `kSampleTimetable`, ready for the validator. */
val sampleTimetable: Timetable = Timetable(
    teacher = "Demo Teacher",
    days = mapOf(
        DayKey.SATURDAY to listOf(
            period(1, "ENG", "Room 101", "8:30 AM", "9:15 AM"),
            period(2, "MATH", "Room 104", "9:20 AM", "10:05 AM"),
            period(3, "SCI", "Lab 2", "10:20 AM", "11:05 AM"),
        ),
        DayKey.SUNDAY to listOf(
            period(1, "HIS", "Room 102", "8:30 AM", "9:15 AM"),
            period(2, "ENG", "Room 101", "9:20 AM", "10:05 AM"),
        ),
        DayKey.MONDAY to listOf(
            period(1, "MATH", "Room 104", "8:30 AM", "9:15 AM"),
            period(2, "GEO", "Room 103", "9:20 AM", "10:05 AM"),
            period(4, "ART", "Studio 1", "11:15 AM", "12:00 PM"),
        ),
        DayKey.TUESDAY to listOf(
            period(1, "SCI", "Lab 2", "8:30 AM", "9:15 AM"),
            period(3, "ENG", "Room 101", "10:20 AM", "11:05 AM"),
        ),
        DayKey.WEDNESDAY to listOf(
            period(2, "MATH", "Room 104", "9:20 AM", "10:05 AM"),
            period(3, "PE", "Gym", "10:20 AM", "11:05 AM"),
        ),
        DayKey.THURSDAY to listOf(
            period(1, "HIS", "Room 102", "8:30 AM", "9:15 AM"),
        ),
    ),
)

private fun period(
    number: Int,
    subject: String,
    classroom: String,
    start: String,
    end: String,
) = Period(
    periodNumber = number,
    subject = subject,
    classroom = classroom,
    start = MinuteOfDay.parse(start)!!,
    end = MinuteOfDay.parse(end)!!,
)
