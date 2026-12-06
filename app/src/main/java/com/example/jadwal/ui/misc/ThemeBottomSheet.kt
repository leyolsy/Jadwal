package com.example.jadwal.ui.misc

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.ui.components.AppSheet
import com.example.jadwal.ui.theme.Accent
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.Motion
import com.example.jadwal.ui.theme.jadwalColors
import kotlinx.coroutines.launch

/**
 * Theme sheet: mode chips and the five accent swatches, both writing through
 * [com.example.jadwal.data.SettingsRepository] so the root theme repaints.
 */
@Composable
fun ThemeBottomSheet(
    container: AppContainer,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    val themeMode by container.settingsRepository.themeMode.collectAsStateWithLifecycle()
    val accent by container.settingsRepository.accent.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    AppSheet(onDismissRequest = onDismiss) {
        Text(
            text = "Theme",
            style = JadwalType.title17.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.lg))
        Text(
            text = "MODE",
            style = JadwalType.sectionHeader,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space.md),
        ) {
            ModeChip(
                label = "Light",
                icon = Icons.Rounded.LightMode,
                selected = if (themeMode == "system") !isDark else themeMode == "light",
                modifier = Modifier.weight(1f),
                onClick = {
                    scope.launch { container.settingsRepository.setThemeMode("light") }
                },
            )
            ModeChip(
                label = "Dark",
                icon = Icons.Rounded.DarkMode,
                selected = if (themeMode == "system") isDark else themeMode == "dark",
                modifier = Modifier.weight(1f),
                onClick = {
                    scope.launch { container.settingsRepository.setThemeMode("dark") }
                },
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.xl))
        Text(
            text = "ACCENT",
            style = JadwalType.sectionHeader,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.md))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space.md),
        ) {
            Accent.entries.forEach { option ->
                AccentSwatch(
                    accent = option,
                    isDark = isDark,
                    selected = option == accent,
                    onClick = {
                        scope.launch { container.settingsRepository.setAccent(option) }
                    },
                )
            }
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    val background by animateColorAsState(
        targetValue = if (selected) colors.action else colors.surfaceContainerHighest,
        animationSpec = tween(Motion.modeChipMs),
        label = "modeBackground",
    )
    val border by animateColorAsState(
        targetValue = if (selected) colors.action else colors.borderSubtle,
        animationSpec = tween(Motion.modeChipMs),
        label = "modeBorder",
    )
    val content by animateColorAsState(
        targetValue = if (selected) colors.onAction else colors.textPrimary,
        animationSpec = tween(Motion.modeChipMs),
        label = "modeContent",
    )

    Row(
        modifier = modifier
            .height(Dimens.Size.touchTarget)
            .background(background, RoundedCornerShape(Dimens.Radius.input))
            .border(Dimens.Stroke.thin, border, RoundedCornerShape(Dimens.Radius.input))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Dimens.Space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(Dimens.Icon.base),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
        Text(
            text = label,
            style = JadwalType.label14.copy(fontWeight = FontWeight.SemiBold),
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AccentSwatch(
    accent: Accent,
    isDark: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    val swatch = accent.colors(isDark)
    val ringColor = if (selected) colors.action else Color.Transparent

    Column(
        modifier = Modifier
            .width(Dimens.Space.xxxl)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(Dimens.Size.swatchRing)
                .border(
                    if (selected) Dimens.Stroke.thick else Dimens.Stroke.hairline,
                    ringColor,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(Dimens.Space.xl)
                    .then(
                        if (selected) {
                            Modifier.shadow(
                                elevation = Dimens.Elevation.snackbar,
                                shape = CircleShape,
                                ambientColor = colors.activeGlow.copy(alpha = GlowAlpha),
                                spotColor = colors.activeGlow.copy(alpha = GlowAlpha),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .background(swatch.action, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = swatch.onAction,
                        modifier = Modifier.size(Dimens.Icon.md),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(Dimens.Space.xsPlus))
        Text(
            text = accentLabel(accent),
            style = JadwalType.pill.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (selected) colors.textPrimary else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun accentLabel(accent: Accent): String = when (accent) {
    Accent.DEFAULT -> "Gold"
    Accent.NAVY -> "Navy"
    Accent.COPPER -> "Copper"
    Accent.SAGE -> "Sage"
    Accent.SLATE -> "Slate"
}

private const val GlowAlpha = 0.35f
