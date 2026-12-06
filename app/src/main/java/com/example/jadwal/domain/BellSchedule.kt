package com.example.jadwal.domain

/** The shipped 9-period bell schedule plus the >9 extension rule (sketch §7.6). */
object BellSchedule {
    val slots: Map<Int, TimingSlot> = linkedMapOf(
        1 to slot(7, 20, 8, 5),
        2 to slot(8, 5, 8, 50),
        3 to slot(9, 45, 10, 30),
        4 to slot(10, 30, 11, 15),
        5 to slot(11, 30, 12, 10),
        6 to slot(12, 10, 12, 55),
        7 to slot(14, 0, 14, 40),
        8 to slot(14, 40, 15, 20),
        9 to slot(15, 30, 16, 10),
    )

    /** Period 10 starts at 4:10 PM, then every 45 minutes, each block 40 minutes. */
    fun defaultTimingForPeriod(periodNumber: Int): TimingSlot {
        slots[periodNumber]?.let { return it }
        val start = 970 + (periodNumber - 10) * 45
        return TimingSlot(MinuteOfDay.of(start), MinuteOfDay.of(start + 40))
    }

    private fun slot(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int): TimingSlot =
        TimingSlot(
            MinuteOfDay.of(startHour * 60 + startMinute),
            MinuteOfDay.of(endHour * 60 + endMinute),
        )
}
