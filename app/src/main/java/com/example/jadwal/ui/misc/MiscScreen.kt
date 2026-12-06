package com.example.jadwal.ui.misc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.domain.DayKey
import com.example.jadwal.notifications.AppPermissions
import com.example.jadwal.ui.components.AppFeedbackHost
import com.example.jadwal.ui.components.AppSheet
import com.example.jadwal.ui.components.rememberAppFeedback
import com.example.jadwal.ui.home.DutyScheduleSheet
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors
import java.time.LocalDate
import kotlinx.coroutines.launch

/** All screen callbacks in one value, matching the Home/Setup/Edit convention. */
data class MiscActions(
    val onBack: () -> Unit = {},
    val onOpenLibrary: () -> Unit = {},
    val onOpenTimings: () -> Unit = {},
    val onSetPeriodCount: (Int) -> Unit = {},
    val onToggleOffDate: (LocalDate) -> Unit = {},
    val onToggleWeeklyOffDay: (DayKey) -> Unit = {},
    val onClearDutySchedule: () -> Unit = {},
    val onSendTestNotification: () -> Unit = {},
    val onRepairAlerts: () -> Unit = {},
)

/**
 * Wires the settings index to [MiscViewModel] and re-reads the three system
 * permission flags on every resume, so returning from Settings refreshes the
 * tri-state row.
 */
@Composable
fun MiscRoute(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenTimings: () -> Unit,
) {
    val viewModel: MiscViewModel = viewModel(factory = MiscViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val feedback = rememberAppFeedback()
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.refreshPermissions(
                notificationsEnabled = AppPermissions.notificationsEnabled(context),
                exactAlarmsEnabled = AppPermissions.exactAlarmsEnabled(context),
                batteryOptimized = !AppPermissions.isIgnoringBatteryOptimizations(context),
            )
            container.appScope.launch {
                runCatching { container.scheduler.reconcile() }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is MiscEffect.Message -> feedback.show(effect.text, effect.kind)
            }
        }
    }

    MiscScreen(
        state = state,
        actions = MiscActions(
            onBack = onBack,
            onOpenLibrary = onOpenLibrary,
            onOpenTimings = onOpenTimings,
            onSetPeriodCount = viewModel::setPeriodCount,
            onToggleOffDate = viewModel::toggleOffDate,
            onToggleWeeklyOffDay = viewModel::toggleWeeklyOffDay,
            onClearDutySchedule = viewModel::clearDutySchedule,
            onSendTestNotification = viewModel::sendTestNotification,
            onRepairAlerts = {
                when {
                    !state.notifGranted -> AppPermissions.openNotificationSettings(context)
                    !state.exactAlarmGranted -> AppPermissions.requestExactAlarms(context)
                    else -> AppPermissions.requestIgnoreBatteryOptimizations(context)
                }
            },
        ),
    )

    AppFeedbackHost(state = feedback, modifier = Modifier.fillMaxSize())
}

/** Stateless settings index: five rows with badges, then the support note. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiscScreen(
    state: MiscUiState,
    actions: MiscActions,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    var showPeriodsSheet by remember { mutableStateOf(false) }
    var showDutySheet by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    Surface(modifier = modifier.fillMaxSize(), color = colors.surface) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = {
                    Text(
                        text = "Misc",
                        style = JadwalType.dialogTitle,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showInfoDialog = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "Institution support info",
                            tint = colors.textSecondary,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface),
            )
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = Dimens.Space.base,
                            top = Dimens.Space.sm,
                            end = Dimens.Space.base,
                            bottom = 96.dp,
                        ),
                ) {
                    SettingsRow(
                        icon = Icons.Rounded.FolderSpecial,
                        title = "Saved Timetables",
                        subtitle = "Active: ${state.activeTimetableName}",
                        badge = "${state.savedCount} saved",
                        onClick = actions.onOpenLibrary,
                    )
                    Spacer(modifier = Modifier.height(Dimens.Space.sm))
                    SettingsRow(
                        icon = Icons.Rounded.Schedule,
                        title = "Period Timings",
                        subtitle = "Bell schedules and period durations",
                        badge = state.activeProfileName,
                        onClick = actions.onOpenTimings,
                    )
                    Spacer(modifier = Modifier.height(Dimens.Space.sm))
                    SettingsRow(
                        icon = Icons.Rounded.ViewColumn,
                        title = "Periods per Day",
                        subtitle = "Daily period slot capacity (1–15)",
                        badge = "${state.periodCount} periods",
                        onClick = { showPeriodsSheet = true },
                    )
                    Spacer(modifier = Modifier.height(Dimens.Space.sm))
                    SettingsRow(
                        icon = Icons.Rounded.EventBusy,
                        title = "Days Off",
                        subtitle = "Pause alerts when you aren't teaching",
                        badge = state.dutySchedule.summary(LocalDate.now()),
                        onClick = { showDutySheet = true },
                    )
                }

                NotificationsPillStrip(
                    healthy = state.notifGranted && state.exactAlarmGranted,
                    onRepairAlerts = actions.onRepairAlerts,
                    onSendTest = actions.onSendTestNotification,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = Dimens.Space.base, vertical = Dimens.Space.base),
                )
            }
        }
    }

    if (showPeriodsSheet) {
        PeriodsStepperSheet(
            initialCount = state.periodCount,
            onSave = actions.onSetPeriodCount,
            onDismiss = { showPeriodsSheet = false },
        )
    }

    if (showDutySheet) {
        DutyScheduleSheet(
            weekDays = state.weekDays,
            dutySchedule = state.dutySchedule,
            onToggleDate = actions.onToggleOffDate,
            onToggleWeeklyDay = actions.onToggleWeeklyOffDay,
            onClearAll = actions.onClearDutySchedule,
            onDismiss = { showDutySheet = false },
        )
    }

    if (showInfoDialog) {
        SupportInfoSheet(onDismiss = { showInfoDialog = false })
    }
}

@Composable
private fun NotificationsPillStrip(
    healthy: Boolean,
    onRepairAlerts: () -> Unit,
    onSendTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = colors.surfaceContainer,
        border = BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .height(IntrinsicSize.Min)
                .clip(CircleShape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SegmentedPillSegment(
                icon = Icons.Rounded.NotificationsActive,
                label = "Alerts",
                trailingIcon = if (healthy) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                onClick = onRepairAlerts,
            )
            Box(
                modifier = Modifier
                    .width(Dimens.Stroke.thin)
                    .fillMaxHeight()
                    .padding(vertical = Dimens.Space.smPlus)
                    .background(colors.borderSubtle),
            )
            SegmentedPillSegment(
                icon = Icons.Rounded.MarkEmailRead,
                label = "Notify",
                onClick = onSendTest,
            )
        }
    }
}

@Composable
private fun SegmentedPillSegment(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    val colors = MaterialTheme.jadwalColors
    Row(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.Space.base, vertical = Dimens.Space.md),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space.xsPlus),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.action,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = JadwalType.body12.copy(fontWeight = FontWeight.Medium),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    val colors = MaterialTheme.jadwalColors
    Text(
        text = text,
        style = JadwalType.sectionHeader,
        color = colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun SupportInfoSheet(onDismiss: () -> Unit) {
    val colors = MaterialTheme.jadwalColors
    AppSheet(onDismissRequest = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(Dimens.Size.iconWell42)
                    .background(
                        colors.action.copy(alpha = 0.12f),
                        RoundedCornerShape(Dimens.Radius.input),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lightbulb,
                    contentDescription = null,
                    tint = colors.action,
                    modifier = Modifier.size(Dimens.Icon.xl),
                )
            }
            Spacer(modifier = Modifier.width(Dimens.Space.mdPlus))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Universal Institution Support",
                    style = JadwalType.dialogTitle,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(Dimens.Space.xxs))
                Text(
                    text = "Built for any school, college, or university.",
                    style = JadwalType.body12,
                    color = colors.textSecondary,
                )
            }
        }
        Spacer(modifier = Modifier.height(Dimens.Space.base))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.Radius.weekStrip),
            color = colors.surfaceContainer,
            border = BorderStroke(Dimens.Stroke.hairline, colors.borderSubtle),
        ) {
            Column {
                SupportInfoRow(
                    icon = Icons.Rounded.ViewColumn,
                    title = "Variable Period Counts",
                    subtitle = "Configure 1 to 15 daily slots per timetable",
                )
                HorizontalDivider(thickness = Dimens.Stroke.hairline, color = colors.borderSubtle)
                SupportInfoRow(
                    icon = Icons.Rounded.Schedule,
                    title = "Custom Bell Schedules",
                    subtitle = "Create and switch institution timing profiles",
                )
                HorizontalDivider(thickness = Dimens.Stroke.hairline, color = colors.borderSubtle)
                SupportInfoRow(
                    icon = Icons.Rounded.FolderSpecial,
                    title = "Multiple Timetables",
                    subtitle = "Save and manage separate class or term grids",
                )
            }
        }
        Spacer(modifier = Modifier.height(Dimens.Space.lg))
        Button(
            onClick = onDismiss,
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
                text = "Got it",
                style = JadwalType.button,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SupportInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    val colors = MaterialTheme.jadwalColors
    Row(
        modifier = Modifier.padding(Dimens.Space.mdPlus),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.action,
            modifier = Modifier.size(Dimens.Icon.xl),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(Dimens.Space.xxs))
            Text(
                text = subtitle,
                style = JadwalType.body12,
                color = colors.textSecondary,
            )
        }
    }
}
