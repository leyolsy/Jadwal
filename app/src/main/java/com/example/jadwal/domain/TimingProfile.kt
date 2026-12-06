package com.example.jadwal.domain

import org.json.JSONArray
import org.json.JSONObject

data class TimingSlot(val start: MinuteOfDay, val end: MinuteOfDay)

/** A named set of period start/end times (sketch §7.3). */
data class TimingProfile(
    val id: String,
    val name: String,
    val slots: Map<Int, TimingSlot>,
) {
    fun timingFor(periodNumber: Int): TimingSlot =
        slots[periodNumber] ?: BellSchedule.defaultTimingForPeriod(periodNumber)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put(
            "slots",
            JSONObject().apply {
                for ((period, slot) in slots) {
                    put(
                        period.toString(),
                        JSONArray().put(slot.start.format()).put(slot.end.format()),
                    )
                }
            },
        )
    }

    companion object {
        /** Strict legacy reader: one malformed slot quarantines the whole row. */
        fun fromJson(json: JSONObject): TimingProfile? {
            val rawSlots = json.optJSONObject("slots") ?: return null
            val slots = linkedMapOf<Int, TimingSlot>()
            val keys = rawSlots.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val period = key.toIntOrNull() ?: return null
                val values = rawSlots.optJSONArray(key) ?: return null
                if (values.length() < 2) return null
                val start = MinuteOfDay.parse(values.optString(0)) ?: return null
                val end = MinuteOfDay.parse(values.optString(1)) ?: return null
                slots[period] = TimingSlot(start, end)
            }
            if (slots.isEmpty()) return null
            return TimingProfile(
                id = json.optString("id").ifBlank { System.currentTimeMillis().toString() },
                name = json.optString("name").ifBlank { "Schedule" },
                slots = slots,
            )
        }

        /** Seeds from the first timetable occurrence, then the bell schedule. */
        fun defaultProfile(periodCount: Int = 9, timetable: Timetable? = null): TimingProfile {
            val slots = linkedMapOf<Int, TimingSlot>()
            if (timetable != null) {
                for (day in DayKey.entries) {
                    for (period in timetable.periods(day)) {
                        slots.putIfAbsent(period.periodNumber, TimingSlot(period.start, period.end))
                    }
                }
            }
            for (periodNumber in 1..periodCount) {
                slots.putIfAbsent(periodNumber, BellSchedule.defaultTimingForPeriod(periodNumber))
            }
            return TimingProfile(id = "default", name = "Standard Schedule", slots = slots)
        }
    }
}
