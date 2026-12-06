package com.example.jadwal.domain

import org.json.JSONArray
import org.json.JSONObject

/**
 * Deterministic writers for the interchange shape. Key order is part of the
 * contract (sketch §7.4): `teacher`, then the six day keys, then each period's
 * `period, subject, classroom, start, end`, with unknown inner keys appended.
 */
object TimetableJson {
    private val periodKeys = setOf("period", "subject", "classroom", "start", "end")
    private val hexDigits = "0123456789abcdef"

    fun write(timetable: Timetable): String = buildString {
        appendTimetable(this, timetable, indent = -1)
    }

    /** Mapper for persistence blobs, where key order is irrelevant. */
    fun toJsonObject(timetable: Timetable): JSONObject = JSONObject().apply {
        put("teacher", timetable.teacher)
        put(
            "timetable",
            JSONObject().apply {
                for (day in DayKey.entries) {
                    put(
                        day.key,
                        JSONArray().apply {
                            for (period in timetable.periods(day)) put(periodToJson(period))
                        },
                    )
                }
            },
        )
    }

    internal fun appendTimetable(sb: StringBuilder, timetable: Timetable, indent: Int) {
        sb.append('{')
        field(sb, indent, "teacher")
        appendQuoted(sb, timetable.teacher)
        sb.append(',')
        field(sb, indent, "timetable")
        appendTimetableMap(sb, timetable, nested(indent))
        close(sb, indent)
    }

    internal fun appendTimetableMap(sb: StringBuilder, timetable: Timetable, indent: Int) {
        sb.append('{')
        DayKey.entries.forEachIndexed { index, day ->
            field(sb, indent, day.key)
            appendPeriods(sb, timetable.periods(day), nested(indent))
            if (index != DayKey.entries.lastIndex) sb.append(',')
        }
        close(sb, indent)
    }

    internal fun appendQuoted(sb: StringBuilder, value: String) {
        sb.append('"')
        for (character in value) {
            when (character) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (character < ' ') {
                    sb.append("\\u")
                    val code = character.code
                    sb.append(hexDigits[(code shr 12) and 0xF])
                    sb.append(hexDigits[(code shr 8) and 0xF])
                    sb.append(hexDigits[(code shr 4) and 0xF])
                    sb.append(hexDigits[code and 0xF])
                } else {
                    sb.append(character)
                }
            }
        }
        sb.append('"')
    }

    private fun appendPeriods(sb: StringBuilder, periods: List<Period>, level: Int) {
        if (periods.isEmpty()) {
            sb.append("[]")
            return
        }
        sb.append('[')
        periods.forEachIndexed { index, period ->
            if (level >= 0) {
                sb.append('\n')
                sb.append("  ".repeat(level + 1))
            }
            appendPeriod(sb, period, nested(level))
            if (index != periods.lastIndex) sb.append(',')
        }
        if (level >= 0) {
            sb.append('\n')
            sb.append("  ".repeat(level))
        }
        sb.append(']')
    }

    private fun appendPeriod(sb: StringBuilder, period: Period, level: Int) {
        sb.append('{')
        field(sb, level, "period")
        sb.append(period.periodNumber)
        sb.append(',')
        field(sb, level, "subject")
        appendQuoted(sb, period.subject)
        sb.append(',')
        field(sb, level, "classroom")
        appendQuoted(sb, period.classroom)
        sb.append(',')
        field(sb, level, "start")
        appendQuoted(sb, period.start.format())
        sb.append(',')
        field(sb, level, "end")
        appendQuoted(sb, period.end.format())

        for ((key, value) in period.extras) {
            if (key in periodKeys) continue
            sb.append(',')
            field(sb, level, key)
            appendValue(sb, value, nested(level))
        }
        close(sb, level)
    }

    private fun appendValue(sb: StringBuilder, value: Any?, level: Int) {
        when (value) {
            null -> sb.append("null")
            is String -> appendQuoted(sb, value)
            is Boolean -> sb.append(if (value) "true" else "false")
            is Number -> sb.append(value.toString())
            is Map<*, *> -> {
                if (value.isEmpty()) {
                    sb.append("{}")
                    return
                }
                sb.append('{')
                var first = true
                for ((key, child) in value) {
                    if (!first) sb.append(',')
                    first = false
                    field(sb, level, key.toString())
                    appendValue(sb, child, nested(level))
                }
                close(sb, level)
            }
            is Iterable<*> -> {
                val items = value.toList()
                if (items.isEmpty()) {
                    sb.append("[]")
                    return
                }
                sb.append('[')
                items.forEachIndexed { index, item ->
                    if (level >= 0) {
                        sb.append('\n')
                        sb.append("  ".repeat(level + 1))
                    }
                    appendValue(sb, item, nested(level))
                    if (index != items.lastIndex) sb.append(',')
                }
                if (level >= 0) {
                    sb.append('\n')
                    sb.append("  ".repeat(level))
                }
                sb.append(']')
            }
            else -> appendQuoted(sb, value.toString())
        }
    }

    private fun field(sb: StringBuilder, level: Int, name: String) {
        if (level >= 0) {
            sb.append('\n')
            sb.append("  ".repeat(level + 1))
        }
        appendQuoted(sb, name)
        sb.append(':')
        if (level >= 0) sb.append(' ')
    }

    private fun close(sb: StringBuilder, level: Int) {
        if (level >= 0) {
            sb.append('\n')
            sb.append("  ".repeat(level))
        }
        sb.append('}')
    }

    private fun nested(level: Int): Int = if (level >= 0) level + 1 else -1

    private fun periodToJson(period: Period): JSONObject = JSONObject().apply {
        put("period", period.periodNumber)
        put("subject", period.subject)
        put("classroom", period.classroom)
        put("start", period.start.format())
        put("end", period.end.format())
        for ((key, value) in period.extras) {
            if (key !in periodKeys) put(key, jsonValue(value))
        }
    }

    private fun jsonValue(value: Any?): Any = when (value) {
        null -> JSONObject.NULL
        is Map<*, *> -> JSONObject().apply {
            for ((key, child) in value) put(key.toString(), jsonValue(child))
        }
        is Iterable<*> -> JSONArray().apply {
            for (item in value) put(jsonValue(item))
        }
        else -> value
    }
}
