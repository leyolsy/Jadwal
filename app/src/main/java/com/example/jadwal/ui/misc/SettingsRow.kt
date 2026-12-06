package com.example.jadwal.ui.misc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/**
 * One settings index row: 42 dp icon well, title/subtitle and an optional badge
 * before the chevron (sketch §3.6).
 */
@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    val colors = MaterialTheme.jadwalColors
    val shape = RoundedCornerShape(Dimens.Radius.weekStrip)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surface,
        border = BorderStroke(Dimens.Stroke.hairline, colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(Dimens.Space.mdPlus),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(Dimens.Size.iconWell42)
                    .background(
                        colors.action.copy(alpha = IconWellAlpha),
                        RoundedCornerShape(Dimens.Radius.input),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.action,
                    modifier = Modifier.size(Dimens.Icon.xxl),
                )
            }
            Spacer(modifier = Modifier.width(Dimens.Space.mdPlus))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = JadwalType.button,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(Dimens.Space.xxs))
                Text(
                    text = subtitle,
                    style = JadwalType.body12,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (badge != null) {
                Spacer(modifier = Modifier.width(Dimens.Space.sm))
                Box(
                    modifier = Modifier
                        .widthIn(max = Dimens.Size.badgeMaxWidth)
                        .background(
                            colors.surfaceContainerHighest,
                            RoundedCornerShape(Dimens.Radius.badge),
                        )
                        .padding(
                            horizontal = Dimens.Space.sm,
                            vertical = Dimens.Space.xs,
                        ),
                ) {
                    Text(
                        text = badge,
                        style = JadwalType.body12.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.action,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(Dimens.Icon.xl),
            )
        }
    }
}

private const val IconWellAlpha = 0.12f
