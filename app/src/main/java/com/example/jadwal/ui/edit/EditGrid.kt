package com.example.jadwal.ui.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.Period
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/**
 * The edit table from sketch §3.5: 44 dp day gutter, 70 dp period columns,
 * 70×52 cells, a 32×28 add tile while under 15 periods, and both scroll axes.
 * The whole table (gutter included) scrolls horizontally, exactly as shipped.
 */
@Composable
fun EditGrid(
    periodCount: Int,
    days: Map<DayKey, List<Period>>,
    onCellClick: (DayKey, Int) -> Unit,
    onCellLongPress: (DayKey, Int) -> Unit,
    onColumnLongPress: (Int) -> Unit,
    onAddColumn: () -> Unit,
    onRepair: (DayKey, Period) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(Dimens.Space.base),
        ) {
            HeaderRow(
                periodCount = periodCount,
                onColumnLongPress = onColumnLongPress,
                onAddColumn = onAddColumn,
            )
            Spacer(modifier = Modifier.height(Dimens.Space.sm))
            DayKey.entries.forEach { day ->
                DayRow(
                    day = day,
                    periods = days[day].orEmpty(),
                    periodCount = periodCount,
                    onCellClick = onCellClick,
                    onCellLongPress = onCellLongPress,
                )
                Spacer(modifier = Modifier.height(Dimens.Space.sm))
            }
        }
        // Older timetables can contain rows which do not have their own cell.
        for ((day, periods) in days) {
            val occupied = mutableSetOf<Int>()
            for (period in periods) {
                if (period.periodNumber !in 1..periodCount || !occupied.add(period.periodNumber)) {
                    TextButton(onClick = { onRepair(day, period) }) {
                        Text("Fix ${day.label} period ${period.periodNumber} · ${period.subject} (${period.classroom})")
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderRow(
    periodCount: Int,
    onColumnLongPress: (Int) -> Unit,
    onAddColumn: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    Row {
        Spacer(modifier = Modifier.width(Dimens.Grid.dayGutter))
        for (period in 1..periodCount) {
            Box(
                modifier = Modifier
                    .width(Dimens.Grid.periodColumn + Dimens.Grid.cellInset * 2)
                    .height(Dimens.Grid.headerHeight)
                    .semantics {
                        contentDescription = "Period $period column"
                        onLongClick {
                            onColumnLongPress(period)
                            true
                        }
                    }
                    .pointerInput(period) {
                        detectTapGestures(onLongPress = { onColumnLongPress(period) })
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "P$period",
                    style = JadwalType.body12.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textSecondary,
                    maxLines = 1,
                )
            }
        }
        if (periodCount < EditSession.MAX_PERIODS) {
            Box(
                modifier = Modifier
                    .padding(start = Dimens.Grid.addTileGap)
                    .size(Dimens.Grid.reorderTarget)
                    .clickable(onClick = onAddColumn)
                    .semantics { contentDescription = "Add period" },
                contentAlignment = Alignment.Center,
            ) {
                val shape = RoundedCornerShape(Dimens.Radius.badge)
                Box(
                    modifier = Modifier
                        .size(Dimens.Grid.addTileWidth, Dimens.Grid.addTileHeight)
                        .background(colors.action.copy(alpha = 0.12f), shape)
                        .border(
                            BorderStroke(Dimens.Stroke.thin, colors.action.copy(alpha = 0.3f)),
                            shape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = colors.action,
                        modifier = Modifier.size(Dimens.Icon.base),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayRow(
    day: DayKey,
    periods: List<Period>,
    periodCount: Int,
    onCellClick: (DayKey, Int) -> Unit,
    onCellLongPress: (DayKey, Int) -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(Dimens.Grid.dayGutter)
                .semantics(mergeDescendants = true) { contentDescription = day.label },
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = day.abbreviation,
                style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        for (number in 1..periodCount) {
            GridCell(
                day = day,
                periodNumber = number,
                period = periods.firstOrNull { it.periodNumber == number },
                onClick = { onCellClick(day, number) },
                onLongPress = { onCellLongPress(day, number) },
            )
        }
    }
}
