package com.example.jadwal.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.UUID
import org.json.JSONException
import org.json.JSONObject

/** The `.jadwal` export document (sketch §7.2). */
data class JadwalEnvelope(
    val id: String,
    val name: String,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime,
    val timetable: Timetable,
) {
    companion object {
        private const val APP = "jadwal"
        const val FORMAT_VERSION = 1

        fun write(envelope: JadwalEnvelope): String = buildString {
            append("{\n")
            append("  \"app\": \"$APP\",\n")
            append("  \"format_version\": $FORMAT_VERSION,\n")
            append("  \"id\": ")
            TimetableJson.appendQuoted(this, envelope.id)
            append(",\n")
            append("  \"name\": ")
            TimetableJson.appendQuoted(this, envelope.name)
            append(",\n")
            append("  \"createdAt\": ")
            TimetableJson.appendQuoted(this, IsoTime.format(envelope.createdAt))
            append(",\n")
            append("  \"updatedAt\": ")
            TimetableJson.appendQuoted(this, IsoTime.format(envelope.updatedAt))
            append(",\n")
            append("  \"teacher\": ")
            TimetableJson.appendQuoted(this, envelope.timetable.teacher)
            append(",\n")
            append("  \"timetable\": ")
            TimetableJson.appendTimetableMap(this, envelope.timetable, indent = 1)
            append("\n}")
        }

        fun read(raw: String): JadwalEnvelope? {
            val json = try {
                JSONObject(raw)
            } catch (_: JSONException) {
                return null
            }
            if (json.optString("app") != APP) return null

            val timetable = (TimetableValidator.validate(json) as? ValidationResult.Success)
                ?.timetable ?: return null

            val id = json.optString("id").trim().ifEmpty { UUID.randomUUID().toString() }
            val name = json.optString("name").trim().ifEmpty { "${timetable.teacher} Timetable" }
            val createdAt = IsoTime.parse(json.opt("createdAt")) ?: LocalDateTime.now()
            val updatedAt = IsoTime.parse(json.opt("updatedAt")) ?: createdAt
            return JadwalEnvelope(id, name, createdAt, updatedAt, timetable)
        }
    }
}

/** ISO-8601 with exactly three fraction digits, and coercion of numeric epoch millis. */
internal object IsoTime {
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS", Locale.US)

    fun format(value: LocalDateTime): String = value.format(formatter)

    fun parse(value: Any?): LocalDateTime? = when (value) {
        null, JSONObject.NULL -> null
        is Number -> LocalDateTime.ofInstant(
            Instant.ofEpochMilli(value.toLong()),
            ZoneId.systemDefault(),
        )
        is String -> parseText(value)
        else -> null
    }

    private fun parseText(raw: String): LocalDateTime? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        try {
            return LocalDateTime.parse(value)
        } catch (_: DateTimeParseException) {
            // Try an offset/UTC form below.
        }
        return try {
            OffsetDateTime.parse(value).toLocalDateTime()
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
