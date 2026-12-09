package com.example.jadwal.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.Motion
import com.example.jadwal.ui.theme.jadwalColors

/**
 * Week day selector strip: single row of 7 days where all 7 chips (Sa through Fr)
 * fit side-by-side horizontally, paired with a header showing the week range and
 * a quick Today indicator/shortcut.
 */
@Composable
fun WeekStrip(
    days: List<HomeDay>,
    weekRangeLabel: String,
    selectedIndex: Int,
    onDaySelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    val scheme = MaterialTheme.colorScheme
    val animations = Motion.animationsEnabled()
    val todayIndex = days.indexOfFirst { it.isToday }
    val canJumpToday = todayIndex >= 0 && selectedIndex != todayIndex
    val hasSelection = days.isNotEmpty() && selectedIndex in days.indices
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.coerceIn(0, (days.size - 1).coerceAtLeast(0)).toFloat(),
        animationSpec = if (animations) tween(Motion.chipMs, easing = Motion.easeInOut) else tween(0),
        label = "week-strip-pointer",
    )

    Box(
        modifier = modifier
            .padding(horizontal = Dimens.Space.base)
            .fillMaxWidth()
            .drawWithContent {
                drawContent()
                if (hasSelection) {
                    val hPad = Dimens.Space.md.toPx()
                    val gap = Dimens.Space.xs.toPx()
                    val rowWidth = (size.width - 2f * hPad).coerceAtLeast(0f)
                    val chipWidth = (rowWidth - gap * (days.size - 1)) / days.size
                    val rawCenterX = hPad + animatedIndex * (chipWidth + gap) + chipWidth / 2f
                    val centerX = if (layoutDirection == LayoutDirection.Rtl) {
                        size.width - rawCenterX
                    } else {
                        rawCenterX
                    }
                    val centerY = size.height
                    val radius = 4.dp.toPx()
                    val path = Path().apply {
                        moveTo(centerX, centerY - radius)
                        lineTo(centerX + radius, centerY)
                        lineTo(centerX, centerY + radius)
                        lineTo(centerX - radius, centerY)
                        close()
                    }
                    drawPath(path = path, color = colors.borderMuted)
                }
            },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = scheme.surfaceContainerLow,
            shape = RoundedCornerShape(Dimens.Radius.weekStrip),
            border = BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
        ) {
            Column(modifier = Modifier.padding(Dimens.Space.md)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.Space.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.Space.xsPlus),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(Dimens.Icon.base),
                        )
                        Text(
                            text = weekRangeLabel,
                            style = JadwalType.titleSm,
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (todayIndex >= 0) {
                        Spacer(modifier = Modifier.width(Dimens.Space.sm))
                        Text(
                            text = "Today",
                            style = JadwalType.labelMd,
                            color = if (canJumpToday) colors.action else colors.action.copy(alpha = 0.9f),
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimens.Radius.chip))
                                .then(
                                    if (canJumpToday) {
                                        Modifier.clickable(role = Role.Button) {
                                            onDaySelected(todayIndex)
                                        }
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = Dimens.Space.xs, vertical = Dimens.Space.xxs),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(Dimens.Space.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Space.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    days.forEachIndexed { index, day ->
                        DayChip(
                            day = day,
                            selected = index == selectedIndex,
                            onClick = { onDaySelected(index) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
