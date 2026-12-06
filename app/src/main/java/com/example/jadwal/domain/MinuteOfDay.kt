package com.example.jadwal.domain

/**
 * Minutes since midnight, 0..1439. Implements the app-wide time grammar from
 * sketch §7.3: 12-hour (`2:00 PM`, `2:00PM`, `02:00 pm`) and 24-hour (`14:00`, `0:00`).
 */
@JvmInline
value class MinuteOfDay private constructor(val minutes: Int) {
    init {
        require(minutes in 0..1439) { "MinuteOfDay must be 0..1439, was $minutes" }
    }

    /** Emits `h:mm AM/PM`, wrapping any offset into a 24-hour day. */
    fun format(): String {
        val normalized = Math.floorMod(minutes, MINUTES_PER_DAY)
        val hour = normalized / 60
        val minute = normalized % 60
        val period = if (hour >= 12) "PM" else "AM"
        val hour12 = if (hour % 12 == 0) 12 else hour % 12
        return "$hour12:${minute.toString().padStart(2, '0')} $period"
    }

    override fun toString(): String = format()

    companion object {
        private const val MINUTES_PER_DAY = 1440
        private val twelveHour = Regex("^0?(\\d{1,2}):(\\d{2})\\s*(AM|PM)$", RegexOption.IGNORE_CASE)
        private val twentyFourHour = Regex("^0?(\\d{1,2}):(\\d{2})$")

        /** Wraps [totalMinutes] into 0..1439; the wire codec's u16 fields use this. */
        internal fun of(totalMinutes: Int): MinuteOfDay =
            MinuteOfDay(Math.floorMod(totalMinutes, MINUTES_PER_DAY))

        fun parse(raw: String): MinuteOfDay? {
            val value = raw.trim()
            if (value.isEmpty()) return null

            val twelve = twelveHour.matchEntire(value)
            if (twelve != null) {
                val hour = twelve.groupValues[1].toIntOrNull() ?: return null
                val minute = twelve.groupValues[2].toIntOrNull() ?: return null
                if (hour !in 1..12 || minute !in 0..59) return null
                val isPm = twelve.groupValues[3].equals("PM", ignoreCase = true)
                return MinuteOfDay(((hour % 12) + if (isPm) 12 else 0) * 60 + minute)
            }

            val twentyFour = twentyFourHour.matchEntire(value) ?: return null
            val hour = twentyFour.groupValues[1].toIntOrNull() ?: return null
            val minute = twentyFour.groupValues[2].toIntOrNull() ?: return null
            if (hour !in 0..23 || minute !in 0..59) return null
            return MinuteOfDay(hour * 60 + minute)
        }
    }
}
