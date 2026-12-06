package com.example.jadwal.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.domain.SavedTimetable
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/**
 * One library row (sketch §3.4): identity header, direct share, overflow
 * actions, metadata bar and the activate footer for inactive schedules.
 */
@Composable
fun ScheduleCard(
    entry: SavedTimetable,
    isActive: Boolean,
    onActivate: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    canDelete: Boolean = !isActive,
) {
    val colors = MaterialTheme.jadwalColors
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.Radius.weekStrip),
        color = colors.surfaceContainer,
        border = BorderStroke(
            width = if (isActive) Dimens.Stroke.medium else Dimens.Stroke.thin,
            color = if (isActive) colors.action.copy(alpha = ActiveBorderAlpha) else colors.borderSubtle,
        ),
    ) {
        Column(modifier = Modifier.padding(Dimens.Space.base)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(Dimens.Size.iconWell36)
                        .background(
                            if (isActive) colors.actionSubtle else colors.surfaceContainerHighest,
                            RoundedCornerShape(Dimens.Radius.input),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isActive) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.CalendarToday
                        },
                        contentDescription = null,
                        tint = if (isActive) colors.action else colors.textSecondary,
                        modifier = Modifier.size(Dimens.Icon.lg),
                    )
                }
                Spacer(modifier = Modifier.width(Dimens.Space.md))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = entry.name,
                            style = JadwalType.button.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isActive) {
                            Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
                            ActiveBadge()
                        }
                    }
                    Spacer(modifier = Modifier.height(Dimens.Space.xxs))
                    Text(
                        text = "Teacher: ${entry.teacher}",
                        style = JadwalType.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.size(Dimens.Size.touchTarget),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share / Export",
                        tint = colors.action,
                        modifier = Modifier.size(Dimens.Icon.xl),
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.size(Dimens.Size.touchTarget),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(Dimens.Icon.xl),
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = colors.surface,
                        shape = RoundedCornerShape(Dimens.Radius.card),
                    ) {
                        if (!isActive) {
                            ScheduleMenuItem(
                                icon = Icons.Rounded.CheckCircleOutline,
                                label = "Activate Schedule",
                                onClick = {
                                    menuOpen = false
                                    onActivate()
                                },
                            )
                        }
                        ScheduleMenuItem(
                            icon = Icons.Rounded.Download,
                            label = "Export Options (Save/Share)",
                            onClick = {
                                menuOpen = false
                                onExport()
                            },
                        )
                        ScheduleMenuItem(
                            icon = Icons.Rounded.Edit,
                            label = "Rename",
                            onClick = {
                                menuOpen = false
                                onRename()
                            },
                        )
                        ScheduleMenuItem(
                            icon = Icons.Rounded.ContentCopy,
                            label = "Duplicate",
                            onClick = {
                                menuOpen = false
                                onDuplicate()
                            },
                        )
                        if (canDelete) {
                            ScheduleMenuItem(
                                icon = Icons.Rounded.DeleteOutline,
                                label = "Delete",
                                danger = true,
                                onClick = {
                                    menuOpen = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(Dimens.Space.sm))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        colors.surface,
                        RoundedCornerShape(Dimens.Radius.badge),
                    )
                    .padding(
                        horizontal = Dimens.Space.smPlus,
                        vertical = Dimens.Space.sm,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${entry.totalClasses} classes • ${entry.activeDays.size} days " +
                        "(${entry.activeDays.joinToString(", ")})",
                    style = JadwalType.body12.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                entry.timeSpan?.let { span ->
                    Spacer(modifier = Modifier.width(Dimens.Space.sm))
                    Text(
                        text = span,
                        style = JadwalType.metaLarge,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
            if (!isActive) {
                Spacer(modifier = Modifier.height(Dimens.Space.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(
                        onClick = onActivate,
                        modifier = Modifier.height(Dimens.Size.touchTarget),
                        shape = RoundedCornerShape(Dimens.Radius.badge),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.actionSubtle,
                            contentColor = colors.action,
                        ),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = Dimens.Space.mdPlus,
                            vertical = Dimens.Space.smPlus,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(Dimens.Icon.base),
                        )
                        Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
                        Text(
                            text = "Activate This Schedule",
                            style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveBadge() {
    val colors = MaterialTheme.jadwalColors
    Text(
        text = "ACTIVE",
        style = JadwalType.microCapsBadge,
        color = colors.onAction,
        maxLines = 1,
        modifier = Modifier
            .background(colors.action, RoundedCornerShape(Dimens.Radius.progressClip))
            .padding(horizontal = Dimens.Space.xsPlus, vertical = Dimens.Space.xxs),
    )
}

@Composable
private fun ScheduleMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    val colors = MaterialTheme.jadwalColors
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                style = JadwalType.label14,
                color = if (danger) colors.danger else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (danger) colors.danger else colors.textSecondary,
                modifier = Modifier.size(Dimens.Icon.lg),
            )
        },
        onClick = onClick,
    )
}

private const val ActiveBorderAlpha = 0.4f
