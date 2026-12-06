package com.example.jadwal.deeplink

import com.example.jadwal.domain.TimingProfile

/** One thing an external intent asked Jadwal to open (plan D4). */
sealed interface Inbound {
    data class Profile(val profile: TimingProfile) : Inbound

    data class Timetable(
        val name: String?,
        val timetable: com.example.jadwal.domain.Timetable,
    ) : Inbound
}
