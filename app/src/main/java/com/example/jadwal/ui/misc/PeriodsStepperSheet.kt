package com.example.jadwal.ui.misc

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.example.jadwal.ui.components.AppSheet
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/** The 1–15 daily slot-capacity stepper from the source's period-count sheet. */
@Composable
fun PeriodsStepperSheet(
    initialCount: Int,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    var count by remember { mutableIntStateOf(initialCount.coerceIn(1, 15)) }

    AppSheet(onDismissRequest = onDismiss) {
        Text(
            text = "Periods per Day",
            style = JadwalType.dialogTitle,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.xs))
        Text(
            text = "Sets the daily period slot capacity for your timetable grid.",
            style = JadwalType.body,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.xl))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(
                onClick = { if (count > 1) count-- },
                enabled = count > 1,
                modifier = Modifier.size(Dimens.Size.button),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = colors.surfaceContainerHighest,
                    contentColor = colors.textPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease periods",
                    modifier = Modifier.size(Dimens.Icon.xl),
                )
            }
            Spacer(modifier = Modifier.width(Dimens.Space.lg))
            Box(
                modifier = Modifier
                    .width(Dimens.Grid.periodColumn)
                    .height(Dimens.Size.buttonPrimary)
                    .background(
                        colors.action.copy(alpha = CountFillAlpha),
                        RoundedCornerShape(Dimens.Radius.card),
                    )
                    .border(
                        Dimens.Stroke.medium,
                        colors.action.copy(alpha = CountBorderAlpha),
                        RoundedCornerShape(Dimens.Radius.card),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = count.toString(),
                    style = JadwalType.editorialTitle.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.action,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(Dimens.Space.lg))
            FilledTonalIconButton(
                onClick = { if (count < 15) count++ },
                enabled = count < 15,
                modifier = Modifier.size(Dimens.Size.button),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = colors.surfaceContainerHighest,
                    contentColor = colors.textPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase periods",
                    modifier = Modifier.size(Dimens.Icon.xl),
                )
            }
        }
        Spacer(modifier = Modifier.height(Dimens.Space.xl))
        Button(
            onClick = {
                onSave(count)
                onDismiss()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.Size.button),
            shape = RoundedCornerShape(Dimens.Radius.card),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.action,
                contentColor = colors.onAction,
            ),
        ) {
            Text(
                text = "Save",
                style = JadwalType.button,
                maxLines = 1,
            )
        }
    }
}

private const val CountFillAlpha = 0.12f
private const val CountBorderAlpha = 0.4f
