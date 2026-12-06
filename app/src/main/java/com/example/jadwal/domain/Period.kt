package com.example.jadwal.domain

/**
 * One occupied timetable cell. [extras] keeps unknown keys from an import so a
 * re-export does not destroy fields the app does not understand (sketch §7.4-7).
 */
data class Period(
    val periodNumber: Int,
    val subject: String,
    val classroom: String,
    val start: MinuteOfDay,
    val end: MinuteOfDay,
    val extras: Map<String, Any?> = emptyMap(),
)
