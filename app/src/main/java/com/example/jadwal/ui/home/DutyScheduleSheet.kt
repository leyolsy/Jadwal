package com.example.jadwal.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.DutySchedule
import com.example.jadwal.ui.components.AppSheet
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Uncluttered bottom sheet for marking specific dates or weekly weekdays off duty.
 * Off-duty days mute period reminders automatically without touching the timetable.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DutyScheduleSheet(
    weekDays: List<HomeDay>,
    dutySchedule: DutySchedule,
    onToggleDate: (LocalDate) -> Unit,
    onToggleWeeklyDay: (DayKey) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
    today: LocalDate = LocalDate.now(),
) {
    val colors = MaterialTheme.jadwalColors
    var showDatePicker by remember { mutableStateOf(false) }

    val weekDates = remember(weekDays) { weekDays.map { it.date }.toSet() }
    val extraOffDates = remember(dutySchedule.offDates, weekDates, today) {
        dutySchedule.offDates
            .filter { !it.isBefore(today) && it !in weekDates }
            .sorted()
    }
    val hasAnyOff = dutySchedule.offDates.any { !it.isBefore(today) } ||
        dutySchedule.weeklyOffDays.isNotEmpty()

    AppSheet(onDismissRequest = onDismiss) {
        Text(
            text = "Days Off",
            style = JadwalType.dialogTitle,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(Dimens.Space.xs))
        Text(
            text = "Mark days when you aren't teaching. Class alerts stay paused automatically.",
            style = JadwalType.body135,
            color = colors.textSecondary,
        )

        Spacer(modifier = Modifier.height(Dimens.Space.lg))
        Text(
            text = "This week",
            style = JadwalType.label14.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(Dimens.Space.sm))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
        ) {
            weekDays.filterNot { it.isRestDay }.forEach { day ->
                val selected = dutySchedule.isDateOff(day.date)
                FilterChip(
                    selected = selected,
                    onClick = { onToggleDate(day.date) },
                    modifier = Modifier.heightIn(min = Dimens.Size.button),
                    label = {
                        Text(
                            text = "${day.abbreviation} ${day.date.dayOfMonth}",
                            style = JadwalType.body.copy(fontWeight = FontWeight.Medium),
                        )
                    },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    shape = RoundedCornerShape(Dimens.Radius.input),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.actionSubtle,
                        selectedLabelColor = colors.action,
                        selectedLeadingIconColor = colors.action,
                        containerColor = colors.surfaceContainer,
                        labelColor = colors.textPrimary,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = colors.borderSubtle,
                        selectedBorderColor = colors.action,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(Dimens.Space.md))
        OutlinedButton(
            onClick = { showDatePicker = true },
            modifier = Modifier.heightIn(min = Dimens.Size.button),
            shape = RoundedCornerShape(Dimens.Radius.input),
            border = BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.sm))
            Text(
                text = "Pick another date",
                style = JadwalType.body.copy(fontWeight = FontWeight.Medium),
                color = colors.textPrimary,
            )
        }

        if (extraOffDates.isNotEmpty()) {
            Spacer(modifier = Modifier.height(Dimens.Space.sm))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
                verticalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
            ) {
                extraOffDates.forEach { date ->
                    FilterChip(
                        selected = true,
                        onClick = { onToggleDate(date) },
                        modifier = Modifier.heightIn(min = Dimens.Size.button),
                        label = {
                            Text(
                                text = date.format(shortDateFormatter),
                                style = JadwalType.body.copy(fontWeight = FontWeight.Medium),
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove ${date.format(shortDateFormatter)}",
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        shape = RoundedCornerShape(Dimens.Radius.input),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.actionSubtle,
                            selectedLabelColor = colors.action,
                            selectedTrailingIconColor = colors.action,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = true,
                            selectedBorderColor = colors.action,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.Space.xl))
        Text(
            text = "Every week",
            style = JadwalType.label14.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(Dimens.Space.xxs))
        Text(
            text = "Skip class alerts on these weekdays every week.",
            style = JadwalType.body12,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.sm))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
            verticalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
        ) {
            DayKey.entries.forEach { dayKey ->
                val selected = dutySchedule.isWeeklyOff(dayKey)
                FilterChip(
                    selected = selected,
                    onClick = { onToggleWeeklyDay(dayKey) },
                    modifier = Modifier.heightIn(min = Dimens.Size.button),
                    label = {
                        Text(
                            text = dayKey.label.take(3),
                            style = JadwalType.body.copy(fontWeight = FontWeight.Medium),
                        )
                    },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    shape = RoundedCornerShape(Dimens.Radius.input),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.actionSubtle,
                        selectedLabelColor = colors.action,
                        selectedLeadingIconColor = colors.action,
                        containerColor = colors.surfaceContainer,
                        labelColor = colors.textPrimary,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = colors.borderSubtle,
                        selectedBorderColor = colors.action,
                    ),
                )
            }
        }

        if (hasAnyOff) {
            Spacer(modifier = Modifier.height(Dimens.Space.lg))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onClearAll,
                    modifier = Modifier
                        .heightIn(min = Dimens.Size.button)
                        .padding(horizontal = Dimens.Space.xs),
                ) {
                    Text(
                        text = "Clear all off days",
                        style = JadwalType.body.copy(fontWeight = FontWeight.Medium),
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val todayMillis = remember(today) {
            today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = todayMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val date = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    return !date.isBefore(today) && date.dayOfWeek != DayOfWeek.FRIDAY
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            onToggleDate(picked)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Done", color = colors.action)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            },
            colors = DatePickerDefaults.colors(containerColor = colors.surface),
        ) {
            DatePicker(
                state = pickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = colors.surface,
                    selectedDayContainerColor = colors.action,
                    selectedDayContentColor = colors.onAction,
                    todayDateBorderColor = colors.action,
                    todayContentColor = colors.action,
                ),
            )
        }
    }
}

private val shortDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
