package com.example.jadwal.ui.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.Period
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/**
 * One grid cell. Empty cells show the dashed add affordance; filled cells show
 * the period label, subject and classroom and are the only reorder source.
 */
@Composable
fun GridCell(
    day: DayKey,
    periodNumber: Int,
    period: Period?,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    val shape = RoundedCornerShape(Dimens.Radius.badge)
    val cellModifier = Modifier
        .width(Dimens.Grid.periodColumn + Dimens.Grid.cellInset * 2)
        .height(Dimens.Grid.cellHeight)
        .padding(horizontal = Dimens.Grid.cellInset)
        .semantics(mergeDescendants = true) {
            contentDescription = if (period == null) {
                "Period $periodNumber, ${day.label}, empty"
            } else {
                "Period $periodNumber, ${period.subject}, ${period.classroom}"
            }
        }

    if (period == null) {
        Box(
            modifier = cellModifier
                .background(colors.surfaceContainerHighest, shape)
                .dashedBorder(colors.borderSubtle)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = colors.borderMuted,
                modifier = Modifier.size(Dimens.Icon.base),
            )
        }
    } else {
        Box(
            modifier = cellModifier
                .background(colors.actionSubtle, shape)
                .border(
                    BorderStroke(Dimens.Stroke.medium, colors.action.copy(alpha = 0.35f)),
                    shape,
                )
                .combinedClickable(onClick = onClick, onLongClick = onLongPress)
                .padding(horizontal = Dimens.Space.xs, vertical = Dimens.Space.xxs),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "P${period.periodNumber}",
                    style = JadwalType.gridPeriod,
                    color = colors.action,
                    maxLines = 1,
                )
                Text(
                    text = period.subject,
                    style = JadwalType.gridSubject,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = period.classroom,
                    style = JadwalType.gridClassroom,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
