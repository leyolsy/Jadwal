package com.example.jadwal.domain

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.URISyntaxException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets.UTF_8
import java.util.Base64
import java.util.zip.InflaterInputStream
import org.json.JSONException
import org.json.JSONObject

/**
 * Wire codec for [TimingProfile] (sketch §7.5). Compact `JP\x01` payloads are
 * base64Url without padding; the JSON fallback keeps its `=` padding.
 */
object TimingProfileCodec {
    private val magic = intArrayOf(0x4A, 0x50, 0x01)
    private const val MAX_NAME_BYTES = 255
    private const val MAX_SLOTS = 255
    private const val CODE_MARKER = "JADWAL_PROFILE:"
    private const val LINK_MARKER = "jadwal://profile?data="
    private val urlPrefix = Regex("https?://")
    private val leadingPath = Regex("^(?:/p/|p/|p#|#)+")

    fun encode(profile: TimingProfile): String {
        if (!canUseCompact(profile)) return encodeJsonFallback(profile)

        val nameBytes = truncateUtf8(profile.name, MAX_NAME_BYTES)
        val periods = profile.slots.keys.sorted()
        val out = ByteArrayOutputStream()
        out.write(magic[0])
        out.write(magic[1])
        out.write(magic[2])
        out.write(nameBytes.size)
        out.write(nameBytes, 0, nameBytes.size)
        out.write(periods.size)

        for (period in periods) {
            val slot = profile.slots.getValue(period)
            out.write(period and 0xFF)
            writeU16(out, slot.start.minutes)
            writeU16(out, slot.end.minutes)
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    /** Lossless representation when a slot number or count exceeds the compact format. */
    internal fun encodeJsonFallback(profile: TimingProfile): String =
        Base64.getUrlEncoder().encodeToString(profile.toJson().toString().toByteArray(UTF_8))

    fun formatShareText(profile: TimingProfile): String {
        val periods = profile.slots.keys.sorted()
        val payload = encode(profile)
        return buildString {
            append("📅 Jadwal Timing Profile: \"${profile.name}\" (${periods.size} periods)\n\n")
            for (period in periods) {
                val slot = profile.slots.getValue(period)
                append("• Period $period: ${slot.start.format()} – ${slot.end.format()}\n")
            }
            append("\nOpen in Jadwal:\n")
            append("https://dariokisumo.github.io/p#$payload\n")
            append("\nOr import code in Jadwal (Misc > Period Timings):\n")
            append("$CODE_MARKER$payload\n")
        }
    }

    fun decode(raw: String): TimingProfile? = try {
        decodeOrNull(raw)
    } catch (_: Exception) {
        null
    }

    private fun decodeOrNull(raw: String): TimingProfile? {
        if (!ImportLimits.accepts(raw)) return null
        val text = raw.trim()
        if (text.startsWith("{")) return parseJson(text)
        var cleaned = extractToken(text)

        if (cleaned.startsWith("jadwal://") ||
            cleaned.startsWith("http://") ||
            cleaned.startsWith("https://")
        ) {
            val uri = try {
                URI(cleaned)
            } catch (_: URISyntaxException) {
                null
            }
            if (uri != null) {
                val data = dataParameter(uri)
                val fragment = uri.rawFragment?.takeIf { it.isNotEmpty() }
                val lastSegment = uri.rawPath?.substringAfterLast('/')?.takeIf { it.isNotEmpty() }
                cleaned = when {
                    data != null -> percentDecode(data)
                    fragment != null -> percentDecode(fragment)
                    lastSegment != null -> percentDecode(lastSegment)
                    else -> cleaned
                }
            }
        }

        cleaned = percentDecode(cleaned)
        cleaned = cleaned.replace(leadingPath, "")
        if (cleaned.startsWith(CODE_MARKER)) {
            cleaned = cleaned.substring(CODE_MARKER.length).trim()
        }

        val bytes = decodeBase64(cleaned)
        if (bytes != null && bytes.isNotEmpty()) {
            var active = bytes
            if (active.size > 2 && (active[0].toInt() and 0xFF) == 0x78) {
                active = try {
                    inflate(active) ?: return null
                } catch (_: Exception) {
                    active
                }
            }
            decodeCompact(active)?.let { return it }
            decodeJson(active)?.let { return it }
        }

        return parseJson(cleaned)
    }

    private fun decodeCompact(bytes: ByteArray): TimingProfile? {
        if (bytes.size < 5) return null
        if ((bytes[0].toInt() and 0xFF) != magic[0] ||
            (bytes[1].toInt() and 0xFF) != magic[1] ||
            (bytes[2].toInt() and 0xFF) != magic[2]
        ) {
            return null
        }

        var offset = 3
        val nameLength = bytes[offset++].toInt() and 0xFF
        if (bytes.size < offset + nameLength + 1) return null
        val name = decodeUtf8(bytes, offset, nameLength) ?: return null
        offset += nameLength

        val slotCount = bytes[offset++].toInt() and 0xFF
        if (bytes.size < offset + slotCount * 5) return null
        val slots = linkedMapOf<Int, TimingSlot>()
        repeat(slotCount) {
            val period = bytes[offset++].toInt() and 0xFF
            val start = readU16(bytes, offset)
            offset += 2
            val end = readU16(bytes, offset)
            offset += 2
            if (period < 1 || period in slots || start !in 0..1439 || end !in 0..1439 || start >= end) return null
            slots[period] = TimingSlot(MinuteOfDay.of(start), MinuteOfDay.of(end))
        }
        if (slots.isEmpty()) return null

        return TimingProfile(
            id = "imported_${System.currentTimeMillis()}",
            name = name.ifEmpty { "Schedule" },
            slots = slots,
        )
    }

    private fun decodeJson(bytes: ByteArray): TimingProfile? {
        val text = decodeUtf8(bytes, 0, bytes.size) ?: return null
        return parseJson(text)
    }

    private fun parseJson(text: String): TimingProfile? {
        val json = try {
            JSONObject(text)
        } catch (_: JSONException) {
            return null
        }
        return TimingProfile.fromJson(json)?.takeIf { profile ->
            profile.slots.all { (number, slot) -> number > 0 && slot.start.minutes < slot.end.minutes }
        }
    }

    private fun canUseCompact(profile: TimingProfile): Boolean =
        profile.slots.size in 1..MAX_SLOTS && profile.slots.keys.all { it in 1..255 }

    private fun extractToken(value: String): String {
        if (value.contains(LINK_MARKER)) {
            return sliceToWhitespace(value, value.indexOf(LINK_MARKER))
        }
        if (value.contains(CODE_MARKER)) {
            return sliceToWhitespace(value, value.indexOf(CODE_MARKER))
        }
        val match = urlPrefix.find(value) ?: return value
        return sliceToWhitespace(value, match.range.first)
    }

    private fun sliceToWhitespace(value: String, start: Int): String {
        var end = start
        while (end < value.length && !value[end].isWhitespace()) end++
        return value.substring(start, end)
    }

    private fun dataParameter(uri: URI): String? {
        val query = uri.rawQuery ?: return null
        for (part in query.split('&')) {
            val name = part.substringBefore('=')
            if (percentDecode(name) == "data") {
                return percentDecode(part.substringAfter('=', ""))
            }
        }
        return null
    }

    private fun decodeBase64(value: String): ByteArray? {
        if (value.isEmpty()) return null
        val padded = value + "=".repeat((4 - value.length % 4) % 4)
        return try {
            Base64.getUrlDecoder().decode(padded)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun inflate(bytes: ByteArray): ByteArray? =
        InflaterInputStream(ByteArrayInputStream(bytes)).use(ImportLimits::readBytes)

    private fun decodeUtf8(bytes: ByteArray, offset: Int, length: Int): String? = try {
        UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes, offset, length))
            .toString()
    } catch (_: CharacterCodingException) {
        null
    }

    private fun percentDecode(value: String): String {
        if (!value.contains('%')) return value
        val out = ByteArrayOutputStream(value.length)
        var index = 0
        while (index < value.length) {
            val character = value[index]
            if (character == '%' && index + 2 < value.length) {
                val code = value.substring(index + 1, index + 3).toIntOrNull(16)
                if (code == null) {
                    out.write('%'.code)
                    index++
                } else {
                    out.write(code)
                    index += 3
                }
            } else {
                val bytes = character.toString().toByteArray(UTF_8)
                out.write(bytes, 0, bytes.size)
                index++
            }
        }
        return String(out.toByteArray(), UTF_8)
    }

    private fun truncateUtf8(value: String, maxBytes: Int): ByteArray {
        val bytes = value.toByteArray(UTF_8)
        if (bytes.size <= maxBytes) return bytes
        var end = maxBytes
        while (end > 0 && (bytes[end].toInt() and 0xC0) == 0x80) end--
        return bytes.copyOf(end)
    }

    private fun writeU16(out: ByteArrayOutputStream, value: Int) {
        out.write((value shr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun readU16(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)
}
