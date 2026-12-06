package com.example.jadwal.ui.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.domain.BellSchedule
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
import com.example.jadwal.ui.components.AppSheet
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalColors
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

private val CLASS_OPTIONS = (1..10).map { "CL $it" }

private enum class TimeTarget { Start, End }

/**
 * Add or edit one period (sketch §3.7): subject, class CL 1–CL 10, start/end
 * chips backed by the Material3 12-hour picker, and start < end validation.
 * New periods seed their times from [BellSchedule.defaultTimingForPeriod].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodEditSheet(
    day: DayKey,
    periodNumber: Int,
    existing: Period?,
    onSave: (subject: String, classroom: String, start: MinuteOfDay, end: MinuteOfDay) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.jadwalColors
    val defaultTiming = remember(periodNumber) { BellSchedule.defaultTimingForPeriod(periodNumber) }
    var subject by remember(periodNumber, existing) {
        mutableStateOf(existing?.subject.orEmpty())
    }
    val classOptions = remember(existing?.classroom) {
        (CLASS_OPTIONS + listOfNotNull(existing?.classroom)).distinct()
    }
    var classroom by remember(periodNumber, existing) {
        mutableStateOf(existing?.classroom)
    }
    var start by remember(periodNumber, existing) {
        mutableStateOf(existing?.start ?: defaultTiming.start)
    }
    var end by remember(periodNumber, existing) {
        mutableStateOf(existing?.end ?: defaultTiming.end)
    }
    var subjectError by remember { mutableStateOf<String?>(null) }
    var classError by remember { mutableStateOf<String?>(null) }
    var timeError by remember { mutableStateOf<String?>(null) }
    var classMenuOpen by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf<TimeTarget?>(null) }

    AppSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Period $periodNumber \u2014 ${day.label}",
                    style = JadwalType.title17.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete period",
                            tint = colors.danger,
                            modifier = Modifier.size(Dimens.Icon.xxl),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(Dimens.Space.md))

            val subjectMessage = subjectError
            OutlinedTextField(
                value = subject,
                onValueChange = {
                    subject = it
                    subjectError = null
                },
                modifier = Modifier.fillMaxWidth(),
                textStyle = JadwalType.fieldValue,
                label = {
                    Text(
                        text = "Subject",
                        style = JadwalType.body12.copy(fontWeight = FontWeight.Medium),
                    )
                },
                placeholder = {
                    Text(
                        text = "e.g. HAD",
                        style = JadwalType.fieldValue,
                        color = colors.borderMuted,
                    )
                },
                singleLine = true,
                isError = subjectMessage != null,
                supportingText = if (subjectMessage == null) {
                    null
                } else {
                    {
                        Text(
                            text = subjectMessage,
                            style = JadwalType.body12,
                            color = colors.danger,
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                ),
                shape = RoundedCornerShape(Dimens.Radius.input),
                colors = editFieldColors(colors),
            )
            Spacer(modifier = Modifier.height(Dimens.Space.sm))

            val classMessage = classError
            ExposedDropdownMenuBox(
                expanded = classMenuOpen,
                onExpandedChange = { classMenuOpen = it },
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = classroom.orEmpty(),
                    onValueChange = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    readOnly = true,
                    singleLine = true,
                    textStyle = JadwalType.fieldValue,
                    label = {
                        Text(
                            text = "Class",
                            style = JadwalType.body12.copy(fontWeight = FontWeight.Medium),
                        )
                    },
                    placeholder = {
                        Text(
                            text = "Select class",
                            style = JadwalType.fieldValue,
                            color = colors.borderMuted,
                        )
                    },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = classMenuOpen)
                    },
                    isError = classMessage != null,
                    supportingText = if (classMessage == null) {
                        null
                    } else {
                        {
                            Text(
                                text = classMessage,
                                style = JadwalType.body12,
                                color = colors.danger,
                            )
                        }
                    },
                    shape = RoundedCornerShape(Dimens.Radius.input),
                    colors = editFieldColors(colors),
                )
                ExposedDropdownMenu(
                    expanded = classMenuOpen,
                    onDismissRequest = { classMenuOpen = false },
                    containerColor = colors.surfaceContainer,
                ) {
                    classOptions.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option,
                                    style = JadwalType.fieldValue,
                                    color = colors.textPrimary,
                                )
                            },
                            onClick = {
                                classroom = option
                                classError = null
                                classMenuOpen = false
                            },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(Dimens.Space.sm))

            val timeMessage = timeError
            if (timeMessage != null) {
                Text(
                    text = timeMessage,
                    style = JadwalType.body12,
                    color = colors.danger,
                    modifier = Modifier.padding(bottom = Dimens.Space.xs),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm)) {
                TimeChip(
                    label = "Start",
                    value = start,
                    onClick = { picker = TimeTarget.Start },
                    modifier = Modifier.weight(1f),
                )
                TimeChip(
                    label = "End",
                    value = end,
                    onClick = { picker = TimeTarget.End },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(Dimens.Space.xl))
            Button(
                onClick = {
                    val trimmed = subject.trim()
                    val selected = classroom
                    val nextSubjectError =
                        if (trimmed.isEmpty()) "Subject is required" else null
                    val nextClassError = if (selected == null) "Class is required" else null
                    val nextTimeError = if (start.minutes >= end.minutes) {
                        "Start time must be before end time"
                    } else {
                        null
                    }
                    subjectError = nextSubjectError
                    classError = nextClassError
                    timeError = nextTimeError
                    if (
                        nextSubjectError == null &&
                        nextClassError == null &&
                        nextTimeError == null &&
                        selected != null
                    ) {
                        onSave(trimmed, selected, start, end)
                    }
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
                Text(text = "Save", style = JadwalType.button)
            }
        }
    }

    picker?.let { target ->
        val current = if (target == TimeTarget.Start) start else end
        val pickerState = rememberTimePickerState(
            initialHour = current.minutes / 60,
            initialMinute = current.minutes % 60,
            is24Hour = false,
        )
        TimePickerDialog(
            onDismissRequest = { picker = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = MinuteOfDay.parse(
                            "${pickerState.hour}:" +
                                pickerState.minute.toString().padStart(2, '0'),
                        )
                        if (picked != null) {
                            if (target == TimeTarget.Start) start = picked else end = picked
                            timeError = null
                        }
                        picker = null
                    },
                ) {
                    Text(text = "OK", style = JadwalType.body)
                }
            },
            title = {
                Text(
                    text = if (target == TimeTarget.Start) "Start time" else "End time",
                    style = JadwalType.title17.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                )
            },
            dismissButton = {
                TextButton(onClick = { picker = null }) {
                    Text(text = "Cancel", style = JadwalType.body)
                }
            },
        ) {
            TimePicker(state = pickerState)
        }
    }
}

@Composable
private fun TimeChip(
    label: String,
    value: MinuteOfDay,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    val shape = RoundedCornerShape(Dimens.Radius.input)
    Column(modifier = modifier) {
        Text(
            text = label,
            style = JadwalType.body12.copy(fontWeight = FontWeight.Medium),
            color = colors.textSecondary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.xs))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.Size.button)
                .clip(shape)
                .background(colors.surfaceContainer)
                .border(BorderStroke(Dimens.Stroke.thin, colors.borderSubtle), shape)
                .clickable(onClick = onClick)
                .semantics { contentDescription = "$label time, ${value.format()}" }
                .padding(horizontal = Dimens.Space.smPlus),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.AccessTime,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(Dimens.Icon.base),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
            Text(
                text = value.format(),
                style = JadwalType.action145,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun editFieldColors(colors: JadwalColors) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = colors.textPrimary,
    unfocusedTextColor = colors.textPrimary,
    focusedContainerColor = colors.surfaceContainer,
    unfocusedContainerColor = colors.surfaceContainer,
    errorContainerColor = colors.surfaceContainer,
    cursorColor = colors.action,
    errorCursorColor = colors.danger,
    focusedBorderColor = colors.action,
    unfocusedBorderColor = colors.borderSubtle,
    errorBorderColor = colors.danger,
    focusedLabelColor = colors.action,
    unfocusedLabelColor = colors.textSecondary,
    errorLabelColor = colors.danger,
    focusedSupportingTextColor = colors.danger,
    unfocusedSupportingTextColor = colors.danger,
    errorSupportingTextColor = colors.danger,
    focusedPlaceholderColor = colors.borderMuted,
    unfocusedPlaceholderColor = colors.borderMuted,
)
