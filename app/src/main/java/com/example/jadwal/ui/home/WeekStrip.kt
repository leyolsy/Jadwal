package com.example.jadwal.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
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
    val todayIndex = days.indexOfFirst { it.isToday }
    val canJumpToday = todayIndex >= 0 && selectedIndex != todayIndex

    Surface(
        modifier = modifier
            .padding(horizontal = Dimens.Space.base)
            .fillMaxWidth(),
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
                Text(
                    text = weekRangeLabel,
                    style = JadwalType.titleSm,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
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
