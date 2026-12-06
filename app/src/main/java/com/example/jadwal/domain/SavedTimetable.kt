package com.example.jadwal.domain

import java.time.LocalDateTime
import java.util.UUID
import org.json.JSONObject

/** A saved timetable snapshot in the user's library (sketch §7.2). */
data class SavedTimetable(
    val id: String,
    val name: String,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime,
    val data: Timetable,
) {
    val teacher: String
        get() = data.teacher.trim().ifEmpty { "Teacher" }

    val totalClasses: Int
        get() = DayKey.entries.sumOf { data.periods(it).size }

    val activeDays: List<String>
        get() = DayKey.entries
            .filter { data.periods(it).isNotEmpty() }
            .map { it.label.take(3) }

    val timeSpan: String?
        get() {
            val periods = data.days.values.flatten()
            val start = periods.minByOrNull { it.start.minutes }?.start ?: return null
            val end = periods.maxBy { it.end.minutes }.end
            return "${start.format()} \u2013 ${end.format()}"
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("createdAt", IsoTime.format(createdAt))
        put("updatedAt", IsoTime.format(updatedAt))
        put("data", TimetableJson.toJsonObject(data))
    }

    fun toFileContent(): String = JadwalEnvelope.write(
        JadwalEnvelope(id = id, name = name, createdAt = createdAt, updatedAt = updatedAt, timetable = data),
    )

    companion object {
        fun newId(): String = UUID.randomUUID().toString()

        /** Strict library-row reader; corrupt rows return null so callers can quarantine them. */
        fun fromJson(json: JSONObject): SavedTimetable? {
            val id = json.optString("id").trim().ifEmpty { return null }
            val name = json.optString("name").trim().ifEmpty { "Untitled Schedule" }
            val createdAt = IsoTime.parse(json.opt("createdAt")) ?: return null
            val updatedAt = IsoTime.parse(json.opt("updatedAt")) ?: return null

            val dataJson = json.optJSONObject("data") ?: JSONObject().apply {
                put("teacher", json.opt("teacher") ?: "Teacher")
                put("timetable", json.opt("timetable") ?: JSONObject())
            }
            val timetable = (TimetableValidator.validateStored(dataJson) as? ValidationResult.Success)
                ?.timetable ?: return null

            return SavedTimetable(id, name, createdAt, updatedAt, timetable)
        }
    }
}
