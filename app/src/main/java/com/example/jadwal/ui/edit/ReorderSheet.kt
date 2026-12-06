package com.example.jadwal.ui.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.ui.components.AppSheet
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/**
 * Long-press reorder targets: every other column, occupied ones disabled
 * (sketch §3.5). Occupancy is resolved by the caller from the current draft.
 */
@Composable
fun ReorderSheet(
    periodNumber: Int,
    periodCount: Int,
    occupied: Set<Int>,
    onMove: (Int) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.jadwalColors
    AppSheet(onDismissRequest = onDismiss) {
        Text(
            text = "Move Period $periodNumber to...",
            style = JadwalType.title17.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.md))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
        ) {
            for (target in 1..periodCount) {
                if (target == periodNumber) continue
                val isOccupied = target in occupied
                val shape = RoundedCornerShape(Dimens.Radius.card)
                Box(
                    modifier = Modifier
                        .size(Dimens.Grid.reorderTarget)
                        .background(
                            if (isOccupied) colors.surfaceContainerHighest else colors.actionSubtle,
                            shape,
                        )
                        .border(
                            BorderStroke(
                                Dimens.Stroke.thin,
                                if (isOccupied) {
                                    colors.borderSubtle
                                } else {
                                    colors.action.copy(alpha = 0.3f)
                                },
                            ),
                            shape,
                        )
                        .clickable(enabled = !isOccupied) { onMove(target) }
                        .semantics {
                            contentDescription = if (isOccupied) {
                                "Period $target occupied"
                            } else {
                                "Move to period $target"
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "$target",
                        style = JadwalType.cardTitle.copy(fontWeight = FontWeight.Bold),
                        color = if (isOccupied) colors.borderMuted else colors.action,
                        maxLines = 1,
                    )
                }
            }
        }
        if (onDelete != null) {
            TextButton(onClick = onDelete) { Text("Delete this class") }
        }
    }
}
