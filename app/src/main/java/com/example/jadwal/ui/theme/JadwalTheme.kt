package com.example.jadwal.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember

/**
 * The two-tier theme: a full generated [MaterialTheme] scheme plus the Dart
 * [JadwalColors] aliases. Accent and brightness are caller-supplied; the app reads
 * them from the settings store at the root (Phase 6).
 */
@Composable
fun JadwalTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: Accent = Accent.DEFAULT,
    content: @Composable () -> Unit,
) {
    val colorScheme = remember(darkTheme, accent) { ColorSchemes.of(accent, darkTheme) }
    val colors = remember(darkTheme, accent) { JadwalColors.of(darkTheme, accent) }
    val typography = remember { JadwalType.materialTypography() }

    CompositionLocalProvider(LocalJadwalColors provides colors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}
