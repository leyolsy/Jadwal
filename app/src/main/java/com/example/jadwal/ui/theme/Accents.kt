package com.example.jadwal.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The four accent-dependent colors for one brightness. */
@Immutable
data class AccentColors(
    val action: Color,
    val container: Color,
    val onAction: Color,
    val onContainer: Color,
)

/**
 * Tier 2 — the five user-selectable accents from `_kAccents` in `relational_theme.dart`.
 *
 * [onAction] and [onContainer] are the corrected D9 tables, not the source's
 * `computeLuminance() > 0.4` threshold; ColorSchemeContractTest enforces >= 4.5:1.
 */
enum class Accent(
    val key: String,
    internal val light: AccentColors,
    internal val dark: AccentColors,
) {
    DEFAULT(
        key = "default",
        light = AccentColors(Color(0xFFD4930D), Color(0xFFFFF3D6), Color(0xFF1A1612), Color(0xFF1A1612)),
        dark = AccentColors(Color(0xFFF0A830), Color(0xFF3D3015), Color(0xFF1A1612), Color(0xFFFFF3D6)),
    ),
    NAVY(
        key = "navy",
        light = AccentColors(Color(0xFF1E3A5F), Color(0xFFE8EFF7), Color(0xFFFFFFFF), Color(0xFF1A1612)),
        dark = AccentColors(Color(0xFF5A89C7), Color(0xFF122238), Color(0xFF1A1612), Color(0xFFE8EFF7)),
    ),
    COPPER(
        key = "copper",
        light = AccentColors(Color(0xFFC77D38), Color(0xFFFAEDE3), Color(0xFF1A1612), Color(0xFF1A1612)),
        dark = AccentColors(Color(0xFFE29A57), Color(0xFF3A2312), Color(0xFF1A1612), Color(0xFFFAEDE3)),
    ),
    SAGE(
        key = "sage",
        light = AccentColors(Color(0xFF4A6B53), Color(0xFFEAF2EB), Color(0xFFFFFFFF), Color(0xFF1A1612)),
        dark = AccentColors(Color(0xFF7CA886), Color(0xFF1E2B21), Color(0xFF1A1612), Color(0xFFEAF2EB)),
    ),
    SLATE(
        key = "slate",
        light = AccentColors(Color(0xFF4B5563), Color(0xFFF1F3F5), Color(0xFFFFFFFF), Color(0xFF1A1612)),
        dark = AccentColors(Color(0xFF9CA3AF), Color(0xFF252930), Color(0xFF1A1612), Color(0xFFF1F3F5)),
    );

    fun colors(isDark: Boolean): AccentColors = if (isDark) dark else light

    companion object {
        /** Unknown or absent stored values fall back to the shipped default. */
        fun fromKey(key: String?): Accent = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
