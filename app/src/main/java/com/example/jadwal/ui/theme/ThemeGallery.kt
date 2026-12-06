package com.example.jadwal.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Phase 1 verification surface: every token, recipe and accent rendered with the
 * real theme. Not a product screen — Phase 6 moves the app shell here.
 */
@Composable
fun ThemeGalleryHost() {
    val systemDark = isSystemInDarkTheme()
    var dark by rememberSaveable { mutableStateOf(systemDark) }
    var accent by rememberSaveable { mutableStateOf(Accent.DEFAULT) }

    JadwalTheme(darkTheme = dark, accent = accent) {
        ThemeGallery(
            accent = accent,
            onDarkChange = { dark = it },
            onAccentChange = { accent = it },
            dark = dark,
        )
    }
}

@Composable
private fun ThemeGallery(
    accent: Accent,
    dark: Boolean,
    onDarkChange: (Boolean) -> Unit,
    onAccentChange: (Accent) -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    Surface(modifier = Modifier.fillMaxSize(), color = colors.surface) {
        LazyColumn(
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
            contentPadding = PaddingValues(Dimens.Space.base),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space.lg),
        ) {
            item {
                Text("Jadwal", style = JadwalType.cardHeadline, color = colors.textPrimary)
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Dark", style = JadwalType.meta, color = colors.textSecondary)
                    Spacer(Modifier.width(Dimens.Space.sm))
                    Switch(checked = dark, onCheckedChange = onDarkChange)
                }
            }
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
                    verticalArrangement = Arrangement.spacedBy(Dimens.Space.xs),
                ) {
                    Accent.entries.forEach { option ->
                        FilterChip(
                            selected = option == accent,
                            onClick = { onAccentChange(option) },
                            label = { Text(option.key, style = JadwalType.pill) },
                        )
                    }
                }
            }
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
                    shape = RoundedCornerShape(Dimens.Radius.card),
                ) {
                    Column(
                        modifier = Modifier.padding(Dimens.Space.base),
                        verticalArrangement = Arrangement.spacedBy(Dimens.Space.xs),
                    ) {
                        Text("Period 3 · Mathematics", style = JadwalType.cardHeadline, color = colors.textPrimary)
                        Text("8:05 AM – 8:50 AM", style = JadwalType.tabularMeta, color = colors.textSecondary)
                        Text("UPDATED TODAY", style = JadwalType.microCapsBadge, color = colors.action)
                        Text("Instrument Sans body copy at 13sp.", style = JadwalType.body, color = colors.textPrimary)
                        Text("100%", style = JadwalType.monoMetric, color = colors.action)
                    }
                }
            }
            item {
                Text("SEMANTIC TOKENS", style = JadwalType.sectionHeader, color = colors.textSecondary)
            }
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space.md),
                    verticalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
                ) {
                    Token("action", colors.action)
                    Token("actionSubtle", colors.actionSubtle)
                    Token("onAction", colors.onAction)
                    Token("danger", colors.danger)
                    Token("dangerSubtle", colors.dangerSubtle)
                    Token("surface", colors.surface)
                    Token("surfaceContainer", colors.surfaceContainer)
                    Token("surfaceContainerHighest", colors.surfaceContainerHighest)
                    Token("textPrimary", colors.textPrimary)
                    Token("textSecondary", colors.textSecondary)
                    Token("borderSubtle", colors.borderSubtle)
                    Token("borderMuted", colors.borderMuted)
                    Token("activeGlow", colors.activeGlow)
                }
            }
        }
    }
}

@Composable
private fun Token(name: String, color: Color) {
    val shape = RoundedCornerShape(Dimens.Radius.badge)
    Column(modifier = Modifier.width(96.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .background(color, shape)
                .border(Dimens.Stroke.thin, MaterialTheme.jadwalColors.borderSubtle, shape),
        )
        Text(
            text = name,
            style = JadwalType.microCapsBadge,
            color = MaterialTheme.jadwalColors.textSecondary,
            maxLines = 1,
        )
    }
}
