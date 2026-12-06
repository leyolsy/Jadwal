package com.example.jadwal.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The 13 semantic aliases from `RelationalColors` — the only color tokens screens use.
 *
 * These are deliberately *not* read back from [MaterialTheme.colorScheme]:
 * `surfaceContainer` differs from the generated M3 role and the screens depend on
 * the Dart values (e.g. input fills), so both layers are kept, exactly as shipped.
 */
@Immutable
data class JadwalColors(
    val action: Color,
    val actionSubtle: Color,
    val onAction: Color,
    val danger: Color,
    val dangerSubtle: Color,
    val surface: Color,
    val surfaceContainer: Color,
    val surfaceContainerHighest: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val borderSubtle: Color,
    val borderMuted: Color,
    val activeGlow: Color,
) {
    companion object {
        fun of(dark: Boolean, accent: Accent): JadwalColors {
            val action = accent.colors(dark)
            return JadwalColors(
                action = action.action,
                actionSubtle = action.container,
                onAction = action.onAction,
                danger = if (dark) Primitives.dangerDark else Primitives.danger,
                dangerSubtle = if (dark) Primitives.dangerSubtleDark else Primitives.dangerSubtleLight,
                surface = if (dark) Primitives.surfaceDark else Primitives.surfaceLight,
                surfaceContainer = if (dark) Primitives.surfaceContainerDark else Primitives.surfaceContainerLight,
                surfaceContainerHighest =
                    if (dark) Primitives.surfaceContainerHighestDark else Primitives.surfaceContainerHighestLight,
                textPrimary = if (dark) Primitives.textDark else Primitives.textLight,
                textSecondary = if (dark) Primitives.textSecondaryDark else Primitives.textSecondaryLight,
                borderSubtle = if (dark) Primitives.borderSubtleDark else Primitives.borderSubtleLight,
                borderMuted = if (dark) Primitives.borderMutedDark else Primitives.borderMutedLight,
                activeGlow = action.action,
            )
        }
    }
}

val LocalJadwalColors = staticCompositionLocalOf<JadwalColors> {
    error("JadwalColors requested outside JadwalTheme")
}

/** `MaterialTheme.jadwalColors` — the Compose equivalent of Dart's `context.relColors`. */
val MaterialTheme.jadwalColors: JadwalColors
    @Composable
    @ReadOnlyComposable
    get() = LocalJadwalColors.current
