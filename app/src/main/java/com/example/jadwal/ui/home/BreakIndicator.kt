package com.example.jadwal.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/** Break pill connector with hairline rules and tertiary accent icon. */
@Composable
fun BreakIndicator(
    label: String,
    gapMinutes: Int,
    isNow: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    val scheme = MaterialTheme.colorScheme
    val pillBg = if (isNow) colors.actionSubtle else scheme.surfaceContainer
    val pillBorder = if (isNow) colors.action.copy(alpha = 0.4f) else colors.borderSubtle
    val iconTint = if (isNow) colors.action else scheme.tertiary
    val labelColor = if (isNow) colors.action else colors.textSecondary
    val isLunch = label.contains("lunch", ignoreCase = true)
    val lineColor = if (isNow) {
        colors.action.copy(alpha = 0.35f)
    } else {
        colors.borderSubtle
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.Space.xs, vertical = Dimens.Space.md)
            .semantics {
                contentDescription = if (isNow) {
                    "Currently on break: $label"
                } else {
                    "Scheduled break: $label"
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space.md),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(Dimens.Size.hairline)
                .background(lineColor),
        )
        Row(
            modifier = Modifier
                .background(pillBg, CircleShape)
                .border(BorderStroke(Dimens.Stroke.thin, pillBorder), CircleShape)
                .padding(
                    horizontal = Dimens.Space.md,
                    vertical = Dimens.Space.xs,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space.xs),
        ) {
            Icon(
                imageVector = if (isLunch) Icons.Rounded.Restaurant else Icons.Rounded.Coffee,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(Dimens.Icon.md),
            )
            Text(
                text = if (isNow) "NOW \u2022 $label" else label,
                style = JadwalType.labelMd,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(Dimens.Size.hairline)
                .background(lineColor),
        )
    }
}
