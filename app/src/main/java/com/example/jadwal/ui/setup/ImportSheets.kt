package com.example.jadwal.ui.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimingProfile
import com.example.jadwal.ui.components.AppDialog
import com.example.jadwal.ui.components.AppSheet
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

@Composable
fun ClipboardImportSheet(
    title: String,
    badge: String,
    name: String,
    details: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppSheet(onDismissRequest = onDismiss) {
        SheetHeader(
            icon = if (title.contains("Timetable")) Icons.Rounded.TableChart else Icons.Rounded.Schedule,
            title = title,
            subtitle = "Found new data on your clipboard",
            badge = badge,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.base))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.jadwalColors.surfaceContainer,
                    RoundedCornerShape(Dimens.Radius.card),
                )
                .padding(Dimens.Space.base),
        ) {
            Text(
                text = name,
                style = JadwalType.cardTitle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.jadwalColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = details,
                style = JadwalType.body,
                color = MaterialTheme.jadwalColors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.base))
        Button(
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.Radius.input),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.jadwalColors.action,
                contentColor = MaterialTheme.jadwalColors.onAction,
            ),
        ) {
            Text(confirmLabel, style = JadwalType.label14, maxLines = 1)
        }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Not now",
                style = JadwalType.body,
                color = MaterialTheme.jadwalColors.textSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun TimetableFileImportSheet(
    teacher: String,
    timetable: Timetable,
    onActivate: () -> Unit,
    onSaveOnly: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    val classes = DayKey.entries.sumOf { timetable.periods(it).size }
    val activeDays = DayKey.entries.count { timetable.periods(it).isNotEmpty() }

    AppSheet(onDismissRequest = onDismiss) {
        SheetHeader(
            icon = Icons.Rounded.TableChart,
            title = "Timetable File Received",
            subtitle = "A shared .jadwal timetable is ready",
            badge = "IMPORT FILE",
        )
        Spacer(modifier = Modifier.height(Dimens.Space.base))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.card))
                .border(
                    BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                    RoundedCornerShape(Dimens.Radius.card),
                )
                .padding(Dimens.Space.base),
        ) {
            Text(
                text = teacher,
                style = JadwalType.cardTitle.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(Dimens.Space.xxs))
            Text(
                text = "$classes periods • $activeDays active days",
                style = JadwalType.body,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.base))
        Button(
            onClick = onActivate,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.Radius.input),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.action,
                contentColor = colors.onAction,
            ),
        ) {
            Text("Activate now", style = JadwalType.label14, maxLines = 1)
        }
        Spacer(modifier = Modifier.height(Dimens.Space.sm))
        OutlinedButton(
            onClick = onSaveOnly,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.Radius.input),
            border = BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
        ) {
            Text(
                text = "Save to library only",
                style = JadwalType.label14,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Cancel",
                style = JadwalType.body,
                color = colors.textSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun ProfileImportDialog(
    profile: TimingProfile,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val slots = profile.slots.keys.sorted()
    val span = if (slots.isEmpty()) {
        ""
    } else {
        val first = profile.slots[slots.first()]
        val last = profile.slots[slots.last()]
        "${first?.start?.format()} – ${last?.end?.format()} • ${slots.size} periods"
    }
    AppDialog.Confirm(
        title = "Add \"${profile.name}\" to saved profiles?",
        body = if (span.isEmpty()) {
            "This timing profile can be applied in Misc > Period Timings."
        } else {
            "$span\n\nThis timing profile can be applied in Misc > Period Timings."
        },
        confirmLabel = "Import Profile",
        danger = false,
        onConfirm = onImport,
        onDismiss = onDismiss,
    )
}

@Composable
private fun SheetHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String,
) {
    val colors = MaterialTheme.jadwalColors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(Dimens.Size.iconWell40)
                .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.input)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(Dimens.Icon.xxl),
            )
        }
        Spacer(modifier = Modifier.width(Dimens.Space.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = badge,
                style = JadwalType.microCapsBadge,
                color = colors.action,
                maxLines = 1,
            )
            Text(
                text = title,
                style = JadwalType.cardTitle.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = JadwalType.body12,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
