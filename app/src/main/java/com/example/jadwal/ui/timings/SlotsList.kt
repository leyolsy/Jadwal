package com.example.jadwal.ui.timings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.TimingProfile
import com.example.jadwal.ui.home.BreakIndicator
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

private enum class TimeTarget { Start, End }

private data class SlotPick(val periodNumber: Int, val target: TimeTarget)

/**
 * Bell-schedule slots with inline break connectors and add/remove controls
 * (sketch §3.7 SlotsList).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlotsList(
    profile: TimingProfile,
    periodCount: Int,
    onSetStart: (Int, MinuteOfDay) -> Unit,
    onSetEnd: (Int, MinuteOfDay) -> Unit,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    var pick by remember { mutableStateOf<SlotPick?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Dimens.Space.base),
    ) {
        for (number in 1..periodCount) {
            val slot = profile.timingFor(number)
            if (number > 1) {
                val previous = profile.timingFor(number - 1)
                val gap = slot.start.minutes - previous.end.minutes
                if (gap > 0) {
                    item(key = "break-$number") {
                        BreakIndicator(
                            label = breakLabel(gap),
                            gapMinutes = gap,
                            isNow = false,
                        )
                    }
                }
            }
            item(key = "period-$number") {
                PeriodSlotCard(
                    periodNumber = number,
                    start = slot.start,
                    end = slot.end,
                    onStartClick = { pick = SlotPick(number, TimeTarget.Start) },
                    onEndClick = { pick = SlotPick(number, TimeTarget.End) },
                    modifier = Modifier.padding(bottom = Dimens.Space.sm),
                )
            }
        }
        item(key = "slot-actions") {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dimens.Space.base),
                horizontalArrangement = Arrangement.spacedBy(
                    space = Dimens.Space.sm,
                    alignment = Alignment.CenterHorizontally,
                ),
                verticalArrangement = Arrangement.spacedBy(Dimens.Space.xs),
            ) {
                OutlinedButton(
                    onClick = onAdd,
                    enabled = periodCount < MAX_PERIODS,
                    shape = RoundedCornerShape(Dimens.Radius.input),
                    border = BorderStroke(Dimens.Stroke.thin, colors.action.copy(alpha = 0.4f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = colors.action,
                        disabledContentColor = colors.borderMuted,
                    ),
                    contentPadding = PaddingValues(
                        horizontal = Dimens.Space.md,
                        vertical = Dimens.Space.xs,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.Icon.lg),
                    )
                    Spacer(modifier = Modifier.width(Dimens.Space.xs))
                    Text(
                        text = "Add Period ${periodCount + 1}",
                        style = JadwalType.body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (periodCount > 1) {
                    TextButton(
                        onClick = onRemove,
                        contentPadding = PaddingValues(
                            horizontal = Dimens.Space.md,
                            vertical = Dimens.Space.xs,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = null,
                            tint = colors.danger,
                            modifier = Modifier.size(Dimens.Icon.lg),
                        )
                        Spacer(modifier = Modifier.width(Dimens.Space.xs))
                        Text(
                            text = "Remove Period $periodCount",
                            style = JadwalType.body,
                            color = colors.danger,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    pick?.let { target ->
        val current = if (target.target == TimeTarget.Start) {
            profile.timingFor(target.periodNumber).start
        } else {
            profile.timingFor(target.periodNumber).end
        }
        val pickerState = rememberTimePickerState(
            initialHour = current.minutes / 60,
            initialMinute = current.minutes % 60,
            is24Hour = false,
        )
        TimePickerDialog(
            onDismissRequest = { pick = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = MinuteOfDay.of(pickerState.hour * 60 + pickerState.minute)
                        if (target.target == TimeTarget.Start) {
                            onSetStart(target.periodNumber, picked)
                        } else {
                            onSetEnd(target.periodNumber, picked)
                        }
                        pick = null
                    },
                ) {
                    Text(text = "OK", style = JadwalType.body)
                }
            },
            title = {
                Text(
                    text = if (target.target == TimeTarget.Start) "Start time" else "End time",
                    style = JadwalType.title17.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                )
            },
            dismissButton = {
                TextButton(onClick = { pick = null }) {
                    Text(text = "Cancel", style = JadwalType.body)
                }
            },
        ) {
            TimePicker(state = pickerState)
        }
    }
}

private const val MAX_PERIODS = 15

private fun breakLabel(gap: Int): String = when {
    gap >= 35 -> "Lunch \u2022 ${gap}m"
    gap >= 15 -> "Recess \u2022 ${gap}m"
    else -> "Break \u2022 ${gap}m"
}
