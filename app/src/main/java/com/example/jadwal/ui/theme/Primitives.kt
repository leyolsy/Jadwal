package com.example.jadwal.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Tier 1 — raw values from `lib/theme/primitives.dart`.
 * Widgets read semantic tokens from [JadwalColors]; never these directly.
 */
object Primitives {
    // Light neutrals (warm undertone)
    val surfaceLight = Color(0xFFFFFCF5)
    val surfaceContainerLight = Color(0xFFF7F2E9)
    val surfaceContainerHighestLight = Color(0xFFEDE7DC)
    val textLight = Color(0xFF1A1612)
    val textSecondaryLight = Color(0xFF5C5347)
    val borderSubtleLight = Color(0xFFD6CFC5)
    val borderMutedLight = Color(0xFF8A7E72)

    // Dark neutrals (deep warm black)
    val surfaceDark = Color(0xFF1A1612)
    val surfaceContainerDark = Color(0xFF231F1A)
    val surfaceContainerHighestDark = Color(0xFF2D2822)
    val textDark = Color(0xFFF5F2EB)
    val textSecondaryDark = Color(0xFFB8B2A6)
    val borderSubtleDark = Color(0xFF403A33)
    val borderMutedDark = Color(0xFF665F56)

    // Semantic states
    val danger = Color(0xFFB3261E)
    val dangerDark = Color(0xFFF28B82)
    val dangerSubtleLight = Color(0xFFF9DEDC)
    val dangerSubtleDark = Color(0xFF410E0B)

    // Brand marks used by the assistant pickers (sketch §3.7 BrandIcon).
    val brandGemini = Color(0xFF1A73E8)
    val brandChatGpt = Color(0xFF10A37F)
    val brandClaude = Color(0xFFD97757)

    val white = Color(0xFFFFFFFF)
}
