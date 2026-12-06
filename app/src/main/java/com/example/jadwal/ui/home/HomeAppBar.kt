package com.example.jadwal.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/**
 * Home top bar matching the Flutter version: presence dot, teacher name,
 * clean subtitle, no double status-bar padding, and an ordered overflow menu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeAppBar(
    teacher: String,
    statusText: String,
    permissionWarning: Boolean,
    onPermissionClick: () -> Unit,
    onReplace: () -> Unit,
    isOffDuty: Boolean = false,
    canToggleTodayOffDuty: Boolean = true,
    onToggleTodayOffDuty: () -> Unit = {},
    onOpenDutySheet: () -> Unit = {},
    onOpenEdit: () -> Unit = {},
    onOpenMisc: () -> Unit = {},
    onOpenTheme: () -> Unit = {},
    onCheckForUpdate: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    var menuOpen by remember { mutableStateOf(false) }

    TopAppBar(
        modifier = modifier,
        windowInsets = WindowInsets(0.dp),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface),
        title = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedContent(
                        targetState = isOffDuty,
                        transitionSpec = { fadeIn().togetherWith(fadeOut()) },
                        label = "duty-status-indicator",
                    ) { off ->
                        if (off) {
                            Icon(
                                imageVector = Icons.Rounded.EventBusy,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(Dimens.Size.statusDot)
                                    .background(colors.action, CircleShape),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(Dimens.Space.sm))
                    Text(
                        text = teacher.ifEmpty { "Today" },
                        style = JadwalType.title17.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = statusText,
                    style = JadwalType.body.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        actions = {
            if (permissionWarning) {
                IconButton(onClick = onPermissionClick) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsOff,
                        contentDescription = "Fix notifications",
                        tint = colors.danger,
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = colors.textSecondary,
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(Dimens.Radius.sheet),
                ) {
                    if (canToggleTodayOffDuty) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isOffDuty) "Back on duty" else "Take today off",
                                    style = JadwalType.label14,
                                    color = colors.textPrimary,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isOffDuty) Icons.Rounded.CheckCircle else Icons.Rounded.EventBusy,
                                    contentDescription = null,
                                    tint = if (isOffDuty) colors.action else colors.textSecondary,
                                    modifier = Modifier.size(Dimens.Icon.xl),
                                )
                            },
                            onClick = {
                                menuOpen = false
                                onToggleTodayOffDuty()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Days off",
                                style = JadwalType.label14,
                                color = colors.textPrimary,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(Dimens.Icon.xl),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onOpenDutySheet()
                        },
                    )
                    HorizontalDivider(
                        color = colors.borderSubtle,
                        modifier = Modifier.padding(vertical = Dimens.Space.xs),
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Edit timetable",
                                style = JadwalType.label14,
                                color = colors.textPrimary,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.EditCalendar,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(Dimens.Icon.xl),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onOpenEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Replace timetable",
                                style = JadwalType.label14,
                                color = colors.textPrimary,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.UploadFile,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(Dimens.Icon.xl),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onReplace()
                        },
                    )
                    HorizontalDivider(
                        color = colors.borderSubtle,
                        modifier = Modifier.padding(vertical = Dimens.Space.xs),
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Misc",
                                style = JadwalType.label14,
                                color = colors.textPrimary,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(Dimens.Icon.xl),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onOpenMisc()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Theme",
                                style = JadwalType.label14,
                                color = colors.textPrimary,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(Dimens.Icon.xl),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onOpenTheme()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Check for updates",
                                style = JadwalType.label14,
                                color = colors.textPrimary,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdateAlt,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(Dimens.Icon.xl),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onCheckForUpdate()
                        },
                    )
                }
            }
            Spacer(modifier = Modifier.width(Dimens.Space.sm))
        },
    )
}
