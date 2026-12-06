package com.example.jadwal.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

/**
 * Locks the theme to the shipped Flutter tokens: ten schemes, the pinned slots,
 * and the D9 accessibility corrections.
 */
class ColorSchemeContractTest {

    private data class AccentExpectation(
        val action: Long,
        val container: Long,
        val onAction: Long,
        val onContainer: Long,
    )

    private data class BaseExpectation(
        val surface: Long,
        val textPrimary: Long,
        val textSecondary: Long,
        val surfaceHighest: Long,
        val borderMuted: Long,
        val borderSubtle: Long,
        val danger: Long,
        val dangerSubtle: Long,
        val onError: Long,
    )

    private val accents = mapOf(
        "default" to AccentExpectation(0xFFD4930D, 0xFFFFF3D6, 0xFF1A1612, 0xFF1A1612),
        "navy" to AccentExpectation(0xFF1E3A5F, 0xFFE8EFF7, 0xFFFFFFFF, 0xFF1A1612),
        "copper" to AccentExpectation(0xFFC77D38, 0xFFFAEDE3, 0xFF1A1612, 0xFF1A1612),
        "sage" to AccentExpectation(0xFF4A6B53, 0xFFEAF2EB, 0xFFFFFFFF, 0xFF1A1612),
        "slate" to AccentExpectation(0xFF4B5563, 0xFFF1F3F5, 0xFFFFFFFF, 0xFF1A1612),
    )

    private val darkAccents = mapOf(
        "default" to AccentExpectation(0xFFF0A830, 0xFF3D3015, 0xFF1A1612, 0xFFFFF3D6),
        "navy" to AccentExpectation(0xFF5A89C7, 0xFF122238, 0xFF1A1612, 0xFFE8EFF7),
        "copper" to AccentExpectation(0xFFE29A57, 0xFF3A2312, 0xFF1A1612, 0xFFFAEDE3),
        "sage" to AccentExpectation(0xFF7CA886, 0xFF1E2B21, 0xFF1A1612, 0xFFEAF2EB),
        "slate" to AccentExpectation(0xFF9CA3AF, 0xFF252930, 0xFF1A1612, 0xFFF1F3F5),
    )

    private val lightBase = BaseExpectation(
        surface = 0xFFFFFCF5,
        textPrimary = 0xFF1A1612,
        textSecondary = 0xFF5C5347,
        surfaceHighest = 0xFFEDE7DC,
        borderMuted = 0xFF8A7E72,
        borderSubtle = 0xFFD6CFC5,
        danger = 0xFFB3261E,
        dangerSubtle = 0xFFF9DEDC,
        onError = 0xFFFFFFFF,
    )

    private val darkBase = BaseExpectation(
        surface = 0xFF1A1612,
        textPrimary = 0xFFF5F2EB,
        textSecondary = 0xFFB8B2A6,
        surfaceHighest = 0xFF2D2822,
        borderMuted = 0xFF665F56,
        borderSubtle = 0xFF403A33,
        danger = 0xFFF28B82,
        dangerSubtle = 0xFF410E0B,
        onError = 0xFF1A1612,
    )

    @Test
    fun `exactly ten schemes, five accents by two modes`() {
        val expectedKeys = accents.keys.flatMap { listOf("$it-light", "$it-dark") }.toSet()
        assertEquals(10, ColorSchemes.all.size)
        assertEquals(expectedKeys, ColorSchemes.all.map { it.first }.toSet())
        assertTrue(ColorSchemes.all.map { it.first }.toSet().size == ColorSchemes.all.size)
    }

    @Test
    fun `every pinned slot equals its expected hex`() {
        for ((key, scheme) in ColorSchemes.all) {
            val accentKey = key.substringBefore('-')
            val dark = key.endsWith("-dark")
            val accent = (if (dark) darkAccents else accents).getValue(accentKey)
            val base = if (dark) darkBase else lightBase
            assertSlot(key, "primary", accent.action, scheme.primary)
            assertSlot(key, "primaryContainer", accent.container, scheme.primaryContainer)
            assertSlot(key, "onPrimary", accent.onAction, scheme.onPrimary)
            assertSlot(key, "onPrimaryContainer", accent.onContainer, scheme.onPrimaryContainer)
            assertSlot(key, "surface", base.surface, scheme.surface)
            assertSlot(key, "onSurface", base.textPrimary, scheme.onSurface)
            assertSlot(key, "onSurfaceVariant", base.textSecondary, scheme.onSurfaceVariant)
            assertSlot(key, "surfaceContainerHighest", base.surfaceHighest, scheme.surfaceContainerHighest)
            assertSlot(key, "outline", base.borderMuted, scheme.outline)
            assertSlot(key, "outlineVariant", base.borderSubtle, scheme.outlineVariant)
            assertSlot(key, "error", base.danger, scheme.error)
            assertSlot(key, "errorContainer", base.dangerSubtle, scheme.errorContainer)
            assertSlot(key, "onError", base.onError, scheme.onError)
        }
    }

    @Test
    fun `text pairs clear 4_5 to 1 in all ten schemes`() {
        for ((key, scheme) in ColorSchemes.all) {
            assertContrast(key, "onPrimary/primary", scheme.onPrimary, scheme.primary)
            assertContrast(
                key,
                "onPrimaryContainer/primaryContainer",
                scheme.onPrimaryContainer,
                scheme.primaryContainer,
            )
            assertContrast(key, "onError/error", scheme.onError, scheme.error)
        }
    }

    @Test
    fun `text pairs clear 4_5 to 1 on surfaces`() {
        for ((key, scheme) in ColorSchemes.all) {
            assertContrast(key, "onSurface/surface", scheme.onSurface, scheme.surface)
            assertContrast(key, "onSurfaceVariant/surface", scheme.onSurfaceVariant, scheme.surface)
            assertContrast(
                key,
                "onSurface/surfaceContainer",
                scheme.onSurface,
                scheme.surfaceContainer,
            )
            assertContrast(
                key,
                "onSurfaceVariant/surfaceContainer",
                scheme.onSurfaceVariant,
                scheme.surfaceContainer,
            )
        }
    }

    @Test
    fun `semantic tokens mirror the scheme`() {
        for (accent in Accent.entries) {
            for (dark in listOf(false, true)) {
                val colors = JadwalColors.of(dark, accent)
                val scheme = ColorSchemes.of(accent, dark)
                val key = "${accent.key}-${if (dark) "dark" else "light"}"
                assertSlot(key, "colors.action", scheme.primary, colors.action)
                assertSlot(key, "colors.actionSubtle", scheme.primaryContainer, colors.actionSubtle)
                assertSlot(key, "colors.onAction", scheme.onPrimary, colors.onAction)
                assertSlot(key, "colors.danger", scheme.error, colors.danger)
                assertSlot(key, "colors.dangerSubtle", scheme.errorContainer, colors.dangerSubtle)
                assertSlot(key, "colors.textPrimary", scheme.onSurface, colors.textPrimary)
                assertSlot(key, "colors.textSecondary", scheme.onSurfaceVariant, colors.textSecondary)
                assertSlot(key, "colors.borderSubtle", scheme.outlineVariant, colors.borderSubtle)
                assertSlot(key, "colors.borderMuted", scheme.outline, colors.borderMuted)
                assertSlot(key, "colors.activeGlow", scheme.primary, colors.activeGlow)
            }
        }
    }

    private fun assertSlot(key: String, slot: String, expected: Long, actual: Color) {
        assertEquals("$key $slot", Color(expected), actual)
    }

    private fun assertSlot(key: String, slot: String, expected: Color, actual: Color) {
        assertEquals("$key $slot", expected, actual)
    }

    private fun assertContrast(key: String, pair: String, foreground: Color, background: Color) {
        val first = foreground.luminance()
        val second = background.luminance()
        val ratio = (max(first, second) + 0.05) / (min(first, second) + 0.05)
        assertTrue("$key $pair contrast ${"%.2f".format(ratio)} < 4.5", ratio >= 4.5)
    }
}
