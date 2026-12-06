package com.example.jadwal.domain

/** A full timetable: teacher plus exactly the six working-day columns. */
data class Timetable(
    val teacher: String,
    val days: Map<DayKey, List<Period>>,
) {
    init {
        require(days.keys == DayKey.entries.toSet()) {
            "Timetable must contain exactly the six working-day keys"
        }
    }

    fun periods(day: DayKey): List<Period> = days[day].orEmpty()

    companion object {
        const val MAX_PERIODS = 15

        fun empty(teacher: String = "Teacher"): Timetable =
            Timetable(teacher, DayKey.entries.associateWith { emptyList() })
    }
}
