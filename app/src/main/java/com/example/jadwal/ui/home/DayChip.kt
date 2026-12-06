package com.example.jadwal.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.Motion
import com.example.jadwal.ui.theme.jadwalColors
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DayChip(
    day: HomeDay,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    val scheme = MaterialTheme.colorScheme
    val animations = Motion.animationsEnabled()
    val chipColor = when {
        selected -> scheme.surfaceContainerHigh
        day.isRestDay -> scheme.secondaryContainer
        else -> scheme.surfaceContainer
    }
    val abbrColor = when {
        selected -> colors.action
        day.isRestDay -> scheme.onSecondaryContainer
        else -> colors.textSecondary
    }
    val numColor = if (day.isOffDuty) colors.textSecondary else colors.textPrimary
    val borderColor = when {
        selected || day.isToday -> colors.action
        day.isOffDuty -> colors.borderMuted
        else -> Color.Transparent
    }
    val animatedChip by animateColorAsState(
        targetValue = chipColor,
        animationSpec = if (animations) tween(Motion.chipMs, easing = Motion.easeInOut) else tween(0),
        label = "day-chip-bg",
    )
    val animatedBorder by animateColorAsState(
        targetValue = borderColor,
        animationSpec = if (animations) tween(Motion.chipMs, easing = Motion.easeInOut) else tween(0),
        label = "day-chip-border",
    )
    val states = buildList {
        if (day.isToday) add("today")
        if (selected) add("selected")
        if (day.isRestDay) add("rest day")
        if (day.isOffDuty) add("day off")
    }.joinToString(", ")
    val fullDate = day.date.format(fullDateFormatter)
    val description = if (states.isEmpty()) fullDate else "$fullDate, $states"
    val shape = RoundedCornerShape(Dimens.Radius.card)

    Box(
        modifier = modifier
            .heightIn(min = Dimens.Size.dayChipMinHeight)
            .clip(shape)
            .background(animatedChip, shape)
            .border(
                BorderStroke(
                    width = if (selected || day.isToday) Dimens.Stroke.regular else Dimens.Stroke.thin,
                    color = animatedBorder,
                ),
                shape,
            )
            .clickable(enabled = !day.isRestDay, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                this.selected = selected
                if (day.isRestDay) {
                    disabled()
                } else {
                    onClick(label = "Select") {
                        onClick()
                        true
                    }
                }
            }
            .padding(vertical = Dimens.Space.sm, horizontal = Dimens.Space.xxs),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.Space.xs),
        ) {
            Text(
                text = day.abbreviation,
                style = JadwalType.labelMd,
                color = abbrColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = day.date.dayOfMonth.toString(),
                style = JadwalType.headlineNumeral,
                color = numColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier.size(Dimens.Size.indicatorDot),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    day.isToday -> {
                        Box(
                            modifier = Modifier
                                .size(Dimens.Size.indicatorDot)
                                .background(
                                    if (day.isOffDuty) colors.textSecondary else colors.action,
                                    CircleShape,
                                ),
                        )
                    }
                    day.isOffDuty -> {
                        Box(
                            modifier = Modifier
                                .size(Dimens.Space.xs)
                                .background(colors.textSecondary.copy(alpha = 0.6f), CircleShape),
                        )
                    }
                }
            }
        }
    }
}

private val fullDateFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US)
