package com.example.jadwal.ui.timings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/** One period's start/end pair with an inline duration (sketch §3.7). */
@Composable
fun PeriodSlotCard(
    periodNumber: Int,
    start: MinuteOfDay,
    end: MinuteOfDay,
    onStartClick: () -> Unit,
    onEndClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    val duration = end.minutes - start.minutes
    val valid = duration > 0
    val shape = RoundedCornerShape(Dimens.Radius.card)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainer, shape)
            .border(
                BorderStroke(
                    Dimens.Stroke.thin,
                    if (valid) colors.borderSubtle else colors.danger.copy(alpha = 0.5f),
                ),
                shape,
            )
            .padding(horizontal = Dimens.Space.smPlus, vertical = Dimens.Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(Dimens.Size.iconWell32)
                .background(
                    colors.action.copy(alpha = 0.12f),
                    RoundedCornerShape(Dimens.Radius.badge),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "P$periodNumber",
                style = JadwalType.body12.copy(fontWeight = FontWeight.Bold),
                color = colors.action,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(Dimens.Space.sm))
        TimeChip(
            label = "Start",
            time = start,
            onClick = onStartClick,
            modifier = Modifier.weight(5f),
        )
        Icon(
            imageVector = Icons.Rounded.ArrowForward,
            contentDescription = null,
            tint = colors.textSecondary.copy(alpha = 0.6f),
            modifier = Modifier
                .padding(horizontal = Dimens.Space.xs)
                .size(Dimens.Icon.md),
        )
        TimeChip(
            label = "End",
            time = end,
            onClick = onEndClick,
            modifier = Modifier.weight(5f),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.sm))
        Box(
            modifier = Modifier
                .widthIn(min = Dimens.Size.iconWell36)
                .background(
                    if (valid) colors.surfaceContainerHighest else colors.danger.copy(alpha = 0.15f),
                    RoundedCornerShape(Dimens.Radius.badge),
                )
                .padding(horizontal = Dimens.Space.xsPlus, vertical = Dimens.Space.xs),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (valid) "${duration}m" else "!",
                style = JadwalType.meta.copy(fontWeight = FontWeight.SemiBold),
                color = if (valid) colors.textSecondary else colors.danger,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TimeChip(
    label: String,
    time: MinuteOfDay,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    val shape = RoundedCornerShape(Dimens.Radius.badge)

    Row(
        modifier = modifier
            .heightIn(min = Dimens.Size.touchTarget)
            .clip(shape)
            .background(colors.surface, shape)
            .border(BorderStroke(Dimens.Stroke.thin, colors.borderSubtle), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "$label time, ${time.format()}" }
            .padding(horizontal = Dimens.Space.xsPlus, vertical = Dimens.Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.AccessTime,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(Dimens.Icon.smPlus),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.xs))
        Text(
            text = time.format(),
            style = JadwalType.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}
