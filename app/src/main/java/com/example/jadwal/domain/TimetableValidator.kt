package com.example.jadwal.domain

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

sealed interface ValidationResult {
    data class Success(
        val timetable: Timetable,
    ) : ValidationResult

    data class Failure(val message: String) : ValidationResult
}

/**
 * Validates and normalizes imported timetable JSON before the app trusts it
 * (sketch §7.4). Sanitizing, teacher aliases, missing-day healing, and the exact
 * error strings are preserved from the Dart implementation.
 */
object TimetableValidator {
    private val requiredStringFields = listOf("subject", "classroom", "start", "end")
    private val periodKeys = setOf("period") + requiredStringFields

    private sealed interface EntryResult {
        data class Ok(val period: Period) : EntryResult
        data class Error(val message: String) : EntryResult
    }

    fun sanitize(raw: String): String {
        var value = raw.trim()

        if (value.contains("```")) {
            val startFence = value.indexOf("```")
            val afterFirstFence = value.indexOf('\n', startFence)
            if (afterFirstFence != -1) {
                val endFence = value.lastIndexOf("```")
                if (endFence > afterFirstFence) {
                    value = value.substring(afterFirstFence + 1, endFence).trim()
                }
            }
        }

        val start = value.indexOf('{')
        val end = value.lastIndexOf('}')
        if (start != -1 && end != -1 && end > start) {
            value = value.substring(start, end + 1)
        }
        return value.trim()
    }

    fun validate(raw: String): ValidationResult = parse(raw, importing = true)

    // Older releases allowed duplicate slots, unsupported numbers and inverted intervals.
    // Keep those rows readable so the user can correct them in the editor.
    fun validateStored(raw: String): ValidationResult = parse(raw, importing = false)

    fun validateStored(decoded: JSONObject): ValidationResult = validate(decoded, importing = false)

    private fun parse(raw: String, importing: Boolean): ValidationResult {
        if (importing && !ImportLimits.accepts(raw)) return ValidationResult.Failure(ImportLimits.TOO_LARGE)
        val cleaned = sanitize(raw)
        if (!cleaned.startsWith("{") || !cleaned.endsWith("}")) {
            return ValidationResult.Failure(TOP_LEVEL_ERROR)
        }
        val decoded = try {
            JSONObject(cleaned)
        } catch (_: JSONException) {
            return ValidationResult.Failure(TOP_LEVEL_ERROR)
        }
        return validate(decoded, importing)
    }

    fun validate(decoded: JSONObject): ValidationResult = validate(decoded, importing = true)

    private fun validate(decoded: JSONObject, importing: Boolean): ValidationResult {
        val teacher = resolveTeacher(decoded)

        if (!decoded.has("timetable") || decoded.isNull("timetable")) {
            return ValidationResult.Failure(MISSING_TIMETABLE_ERROR)
        }
        val rawTimetable = decoded.opt("timetable")
        if (rawTimetable !is JSONObject) {
            return ValidationResult.Failure(MISSING_TIMETABLE_ERROR)
        }

        val lookup = linkedMapOf<String, Any?>()
        val rawKeys = rawTimetable.keys()
        while (rawKeys.hasNext()) {
            val rawKey = rawKeys.next()
            val rawValue = rawTimetable.get(rawKey)
            val normalized = rawKey.lowercase().trim()
            if (importing && normalized in lookup) {
                return ValidationResult.Failure("The day \"$normalized\" appears more than once.")
            }
            lookup[normalized] =
                if (rawValue === JSONObject.NULL) null else rawValue
        }

        val knownKeys = DayKey.entries.mapTo(hashSetOf()) { it.key }
        val unknownDays = lookup.keys.filterNot { it in knownKeys }

        if (importing && unknownDays.isNotEmpty()) {
            return ValidationResult.Failure(
                "Unrecognized timetable days: ${unknownDays.joinToString()}. " +
                    "Use ${knownKeys.sorted().joinToString()}.",
            )
        }

        val days = linkedMapOf<DayKey, List<Period>>()
        for (day in DayKey.entries) {
            val rawDay = lookup[day.key]
            if (rawDay == null) {
                days[day] = emptyList()
                continue
            }
            if (rawDay !is JSONArray) {
                return ValidationResult.Failure(
                    "The value for \"${day.key}\" must be a list of periods, " +
                        "but something else was found.",
                )
            }

            val periods = ArrayList<Period>(rawDay.length())
            for (index in 0 until rawDay.length()) {
                val entry = rawDay.opt(index)
                if (entry !is JSONObject) {
                    return ValidationResult.Failure(
                        "Entry #${index + 1} in \"${day.key}\" is not a valid object.",
                    )
                }
                when (val result = validateEntry(entry, day.key, index)) {
                    is EntryResult.Error -> return ValidationResult.Failure(result.message)
                    is EntryResult.Ok -> {
                        val period = result.period
                        if (importing) {
                            val number = period.periodNumber
                            if (number !in 1..Timetable.MAX_PERIODS) {
                                return ValidationResult.Failure(
                                    "${day.label} period $number must be between 1 and ${Timetable.MAX_PERIODS}.",
                                )
                            }
                            if (periods.any { it.periodNumber == number }) {
                                return ValidationResult.Failure("${day.label} contains two entries for period $number.")
                            }
                            if (period.end.minutes <= period.start.minutes) {
                                return ValidationResult.Failure("${day.label} period $number must end after it starts.")
                            }
                        }
                        periods += period
                    }
                }
            }
            days[day] = periods
        }

        return ValidationResult.Success(Timetable(teacher, days))
    }

    fun tryParseAndNormalize(raw: String): Timetable? =
        (validate(raw) as? ValidationResult.Success)?.timetable

    private fun resolveTeacher(decoded: JSONObject): String {
        for (key in listOf("teacher", "teacher_name", "teacherName", "name")) {
            if (decoded.has(key) && !decoded.isNull(key)) {
                return decoded.get(key).toString().trim().ifEmpty { "Teacher" }
            }
        }
        return "Teacher"
    }

    private fun validateEntry(entry: JSONObject, dayKey: String, index: Int): EntryResult {
        val prefix = "Entry #${index + 1} in \"$dayKey\""

        if (!entry.has("period")) {
            return EntryResult.Error("$prefix is missing the \"period\" number.")
        }
        val periodNumber = entry.get("period").toString().toIntOrNull()
            ?: return EntryResult.Error("$prefix has a non-numeric \"period\" value.")

        for (field in requiredStringFields) {
            if (!entry.has(field) || entry.isNull(field) ||
                entry.get(field).toString().trim().isEmpty()
            ) {
                return EntryResult.Error("$prefix is missing a valid \"$field\" value.")
            }
        }

        val rawStart = entry.get("start").toString()
        val start = MinuteOfDay.parse(rawStart)
            ?: return EntryResult.Error(invalidTime(prefix, "start", rawStart))
        val rawEnd = entry.get("end").toString()
        val end = MinuteOfDay.parse(rawEnd)
            ?: return EntryResult.Error(invalidTime(prefix, "end", rawEnd))

        val extras = linkedMapOf<String, Any?>()
        val keys = entry.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key !in periodKeys) extras[key] = plainValue(entry.get(key))
        }

        return EntryResult.Ok(
            Period(
                periodNumber = periodNumber,
                subject = entry.get("subject").toString().trim(),
                classroom = entry.get("classroom").toString().trim(),
                start = start,
                end = end,
                extras = extras,
            ),
        )
    }

    private fun invalidTime(prefix: String, field: String, raw: String): String {
        val example = if (field == "start") {
            "\"2:00 PM\" or \"14:00\""
        } else {
            "\"2:40 PM\" or \"14:40\""
        }
        return "$prefix has an invalid \"$field\" time format (\"$raw\"). " +
            "Expected something like $example."
    }

    /** Converts org.json nodes into plain maps/lists so [Period] stays structurally comparable. */
    private fun plainValue(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> {
            val map = linkedMapOf<String, Any?>()
            val keys = value.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                map[key] = plainValue(value.get(key))
            }
            map
        }
        is JSONArray -> {
            val list = ArrayList<Any?>(value.length())
            for (index in 0 until value.length()) {
                list += plainValue(value.opt(index))
            }
            list
        }
        else -> value
    }

    private const val TOP_LEVEL_ERROR =
        "The file does not contain a JSON object at the top level."
    private const val MISSING_TIMETABLE_ERROR =
        "Missing or invalid \"timetable\" field (expected an object)."
}
