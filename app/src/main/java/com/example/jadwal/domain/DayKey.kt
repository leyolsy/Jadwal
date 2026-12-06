package com.example.jadwal.domain

/** The six timetable columns. Friday is intentionally absent (sketch §7.8-18). */
enum class DayKey(
    val key: String,
    val label: String,
    val abbreviation: String,
    val weekday: Weekday,
) {
    SATURDAY("saturday", "Saturday", "Sa", Weekday.SATURDAY),
    SUNDAY("sunday", "Sunday", "Su", Weekday.SUNDAY),
    MONDAY("monday", "Monday", "Mo", Weekday.MONDAY),
    TUESDAY("tuesday", "Tuesday", "Tu", Weekday.TUESDAY),
    WEDNESDAY("wednesday", "Wednesday", "We", Weekday.WEDNESDAY),
    THURSDAY("thursday", "Thursday", "Th", Weekday.THURSDAY),
    ;

    companion object {
        fun fromKey(raw: String): DayKey? = entries.firstOrNull { it.key == raw }
    }
}

/** Calendar days for display and scheduling; Friday is a rest day, not a column. */
enum class Weekday(val isoNumber: Int, val label: String, val abbreviation: String) {
    MONDAY(1, "Monday", "Mo"),
    TUESDAY(2, "Tuesday", "Tu"),
    WEDNESDAY(3, "Wednesday", "We"),
    THURSDAY(4, "Thursday", "Th"),
    FRIDAY(5, "Friday", "Fr"),
    SATURDAY(6, "Saturday", "Sa"),
    SUNDAY(7, "Sunday", "Su"),
    ;

    companion object {
        fun fromIsoNumber(number: Int): Weekday? = entries.firstOrNull { it.isoNumber == number }
    }
}
