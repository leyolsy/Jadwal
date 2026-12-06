package com.example.jadwal.deeplink

import com.example.jadwal.domain.ImportLimits
import com.example.jadwal.domain.JadwalEnvelope
import com.example.jadwal.domain.TimetableValidator
import com.example.jadwal.domain.TimingProfileCodec

/**
 * Pure decoder for every intake form in sketch §5.1: `jadwal://`, App Links with
 * a `/p#` fragment, bare `JADWAL_PROFILE:` codes, share text, and `.jadwal` or
 * bare timetable JSON. Junk returns null; the caller never sees an exception.
 */
object DeeplinkParser {

    fun parse(raw: String?): Inbound? {
        if (raw == null || !ImportLimits.accepts(raw)) return null
        val value = raw.trim()
        if (value.isEmpty()) return null

        TimingProfileCodec.decode(value)?.let { return Inbound.Profile(it) }

        JadwalEnvelope.read(value)?.let {
            return Inbound.Timetable(name = it.name, timetable = it.timetable)
        }

        TimetableValidator.tryParseAndNormalize(value)?.let {
            return Inbound.Timetable(name = null, timetable = it)
        }

        return null
    }
}
