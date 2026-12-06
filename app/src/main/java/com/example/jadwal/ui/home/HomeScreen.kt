package com.example.jadwal.ui.home

import android.content.ClipboardManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.jadwal.domain.Period
import java.time.LocalDate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.notifications.AppPermissions
import com.example.jadwal.ui.components.AppDialog
import com.example.jadwal.ui.components.AppFeedbackHost
import com.example.jadwal.ui.components.rememberAppFeedback
import com.example.jadwal.ui.setup.ClipboardImportSheet
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.Motion
import com.example.jadwal.ui.theme.jadwalColors
import com.example.jadwal.ui.update.UpdateDialog
import com.example.jadwal.update.AppRelease
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun HomeRoute(
    container: AppContainer,
    onOpenSetup: () -> Unit,
    onOpenEdit: () -> Unit = {},
    onOpenMisc: () -> Unit = {},
    onOpenTheme: () -> Unit = {},
    editSaved: Boolean = false,
) {
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val feedback = rememberAppFeedback()
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var showReplaceDialog by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showDutySheet by remember { mutableStateOf(false) }
    var clipboardTeacher by remember { mutableStateOf<String?>(null) }
    var updateRelease by remember { mutableStateOf<AppRelease?>(null) }
    val installOffer by viewModel.installOffer.collectAsStateWithLifecycle()

    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                viewModel.tick()
                delay(Motion.statusTickMs)
            }
        }
    }

    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.refreshDownloadedUpdate()
            viewModel.refreshPermissions(
                notificationsEnabled = AppPermissions.notificationsEnabled(context),
                exactAlarmsEnabled = AppPermissions.exactAlarmsEnabled(context),
            )
            container.appScope.launch {
                runCatching { container.scheduler.reconcile() }
            }
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            viewModel.onClipboardText(clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)?.text?.takeIf(com.example.jadwal.domain.ImportLimits::accepts)?.toString())
        }
    }

    // The timetable flow already refreshes after an edit; the flag only wakes
    // the clock so a saved schedule repaints immediately.
    LaunchedEffect(editSaved) {
        if (editSaved) viewModel.tick()
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                HomeEffect.OpenSetup -> onOpenSetup()
                HomeEffect.OpenEdit -> onOpenEdit()
                HomeEffect.OpenMisc -> onOpenMisc()
                HomeEffect.OpenTheme -> onOpenTheme()
                HomeEffect.ConfirmReplace -> showReplaceDialog = true
                is HomeEffect.ConfirmClipboardTimetable -> clipboardTeacher = effect.teacher
                is HomeEffect.ShowUpdate -> updateRelease = effect.release
                is HomeEffect.Message -> feedback.show(effect.text, effect.kind)
            }
        }
    }

    HomeScreen(
        state = state,
        onSelectDay = viewModel::selectDay,
        onPermissionClick = { showPermissionDialog = true },
        onReplace = viewModel::requestReplace,
        onToggleFinished = viewModel::toggleFinished,
        onAllDoneTap = viewModel::showAllDoneOverride,
        onDismissClipboard = viewModel::dismissClipboardOffer,
        onAcceptClipboard = {
            if (state.clipboardOffer is ClipboardOffer.Profile) {
                viewModel.acceptClipboardProfile()
            } else {
                viewModel.requestClipboardTimetableImport()
            }
        },
        onOpenEdit = onOpenEdit,
        onOpenMisc = onOpenMisc,
        onOpenTheme = onOpenTheme,
        onCheckForUpdate = viewModel::checkForUpdate,
        onToggleTodayOffDuty = viewModel::toggleTodayOffDuty,
        onOpenDutySheet = { showDutySheet = true },
        onToggleDayOffDuty = viewModel::toggleDayOffDuty,
        onShowOffDayPeriods = viewModel::showOffDayPeriods,
        onOpenAvailableUpdate = viewModel::openAvailableUpdate,
        onDismissUpdateBanner = viewModel::dismissUpdateBanner,
    )

    if (showDutySheet) {
        DutyScheduleSheet(
            weekDays = state.weekDays,
            dutySchedule = state.dutySchedule,
            onToggleDate = viewModel::toggleOffDate,
            onToggleWeeklyDay = viewModel::toggleWeeklyOffDay,
            onClearAll = viewModel::clearDutySchedule,
            onDismiss = { showDutySheet = false },
        )
    }

    if (showReplaceDialog) {
        AppDialog.Confirm(
            title = "Re-import timetable?",
            body = "This will replace your current timetable. You will need to " +
                "paste or upload a new JSON file.",
            confirmLabel = "Replace",
            onConfirm = {
                showReplaceDialog = false
                viewModel.replaceConfirmed()
            },
            onDismiss = { showReplaceDialog = false },
        )
    }

    clipboardTeacher?.let { teacher ->
        AppDialog.Confirm(
            title = "Import Timetable for $teacher?",
            body = "This will replace your current timetable with the timetable " +
                "copied from your clipboard.",
            confirmLabel = "Import Timetable",
            danger = false,
            onConfirm = {
                clipboardTeacher = null
                viewModel.confirmClipboardTimetable()
            },
            onDismiss = { clipboardTeacher = null },
        )
    }

    if (showPermissionDialog) {
        PermissionDialog(
            notifications = state.notifMissing,
            onOpenSettings = {
                showPermissionDialog = false
                if (state.notifMissing) {
                    AppPermissions.openNotificationSettings(context)
                } else {
                    AppPermissions.requestExactAlarms(context)
                }
            },
            onDismiss = { showPermissionDialog = false },
        )
    }

    updateRelease?.let { release ->
        UpdateDialog(
            release = release,
            container = container,
            onDismiss = { updateRelease = null },
            onMessage = { text, kind -> feedback.show(text, kind) },
        )
    }

    installOffer?.let { download ->
        AppDialog.Confirm(
            title = "Update ready",
            body = "Jadwal update downloaded. Install it now?",
            confirmLabel = "Install",
            danger = false,
            onConfirm = { viewModel.installDownloaded(download.id) },
            onDismiss = { viewModel.dismissDownloaded(download.id) },
        )
    }

    AppFeedbackHost(state = feedback, modifier = Modifier.fillMaxSize())
}

@Composable
private fun PermissionDialog(
    notifications: Boolean,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppDialog.Confirm(
        title = if (notifications) "Enable Notifications" else "Alarms & Reminders",
        body = if (notifications) {
            "Jadwal needs notification access to remind you 5 minutes before " +
                "each class starts."
        } else {
            "To deliver class alerts at the exact time on Android 14+, Jadwal " +
                "needs \"Alarms & reminders\" permission."
        },
        confirmLabel = "Open Settings",
        cancelLabel = "Later",
        danger = false,
        onConfirm = onOpenSettings,
        onDismiss = onDismiss,
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onSelectDay: (Int) -> Unit,
    onPermissionClick: () -> Unit,
    onReplace: () -> Unit,
    onToggleFinished: (Int) -> Unit,
    onAllDoneTap: () -> Unit,
    onDismissClipboard: () -> Unit,
    onAcceptClipboard: () -> Unit,
    onOpenEdit: () -> Unit = {},
    onOpenMisc: () -> Unit = {},
    onOpenTheme: () -> Unit = {},
    onCheckForUpdate: () -> Unit = {},
    onToggleTodayOffDuty: () -> Unit = {},
    onOpenDutySheet: () -> Unit = {},
    onToggleDayOffDuty: (LocalDate) -> Unit = {},
    onShowOffDayPeriods: () -> Unit = {},
    onOpenAvailableUpdate: () -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
) {
    val colors = MaterialTheme.jadwalColors
    Surface(modifier = Modifier.fillMaxSize(), color = colors.surface) {
        when (state.phase) {
            HomePhase.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = colors.action)
            }

            HomePhase.Error -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(Dimens.Space.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = state.loadError ?: "Could not load timetable. Please retry.",
                    style = JadwalType.body135,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            HomePhase.Ready -> Column(modifier = Modifier.fillMaxSize()) {
                HomeAppBar(
                    teacher = state.teacher,
                    statusText = state.statusText,
                    permissionWarning = state.notifMissing || state.exactAlarmMissing,
                    onPermissionClick = onPermissionClick,
                    onReplace = onReplace,
                    isOffDuty = state.isTodayOffDuty,
                    canToggleTodayOffDuty = !state.isTodayRestDay,
                    onToggleTodayOffDuty = onToggleTodayOffDuty,
                    onOpenDutySheet = onOpenDutySheet,
                    onOpenEdit = onOpenEdit,
                    onOpenMisc = onOpenMisc,
                    onOpenTheme = onOpenTheme,
                    onCheckForUpdate = onCheckForUpdate,
                )
                WeekStrip(
                    days = state.weekDays,
                    weekRangeLabel = state.weekRangeLabel,
                    selectedIndex = state.selectedIndex,
                    onDaySelected = onSelectDay,
                )
                AnimatedVisibility(visible = state.availableRelease != null && !state.updateBannerDismissed) {
                    state.availableRelease?.let { release ->
                        UpdateAvailableBanner(
                            tagName = release.tagName,
                            onOpen = onOpenAvailableUpdate,
                            onDismiss = onDismissUpdateBanner,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(Dimens.Space.md))

                val pageCount = state.weekDays.size.coerceAtLeast(1)
                val pagerState = rememberPagerState(
                    initialPage = state.selectedIndex.coerceIn(0, pageCount - 1),
                    pageCount = { pageCount },
                )

                LaunchedEffect(pagerState.currentPage) {
                    if (pagerState.currentPage != state.selectedIndex && pagerState.currentPage in state.weekDays.indices) {
                        onSelectDay(pagerState.currentPage)
                    }
                }

                LaunchedEffect(state.selectedIndex) {
                    if (state.selectedIndex in 0 until pagerState.pageCount && pagerState.currentPage != state.selectedIndex) {
                        val diff = kotlin.math.abs(state.selectedIndex - pagerState.currentPage)
                        if (diff <= 1) {
                            pagerState.animateScrollToPage(state.selectedIndex)
                        } else {
                            pagerState.scrollToPage(state.selectedIndex)
                        }
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    val day = state.weekDays.getOrNull(page)
                    val periods = day?.let { state.allDayPeriods[it.key] }
                        ?: (if (page == state.selectedIndex) state.dayPeriods else emptyList())
                    DayContent(
                        day = day,
                        periods = periods,
                        state = state,
                        onToggleFinished = onToggleFinished,
                        onAllDoneTap = onAllDoneTap,
                        onToggleDayOffDuty = onToggleDayOffDuty,
                        onShowOffDayPeriods = onShowOffDayPeriods,
                    )
                }
            }
        }
    }

    state.clipboardOffer?.let { offer ->
        ClipboardImportSheet(
            title = if (offer is ClipboardOffer.Profile) {
                "Timing Profile Detected"
            } else {
                "Timetable Detected"
            },
            badge = "CLIPBOARD DETECTED",
            name = when (offer) {
                is ClipboardOffer.Profile -> offer.profile.name
                is ClipboardOffer.Timetable -> "${offer.timetable.teacher}'s Timetable"
            },
            details = when (offer) {
                is ClipboardOffer.Profile -> {
                    val periods = offer.profile.slots.size
                    "$periods periods"
                }
                is ClipboardOffer.Timetable -> {
                    val activeDays = offer.timetable.days.values.count { it.isNotEmpty() }
                    "$activeDays active teaching days"
                }
            },
            confirmLabel = if (offer is ClipboardOffer.Profile) {
                "Preview & Import"
            } else {
                "Review & Import"
            },
            onConfirm = onAcceptClipboard,
            onDismiss = onDismissClipboard,
        )
    }


}

@Composable
private fun DayContent(
    day: HomeDay?,
    periods: List<Period>,
    state: HomeUiState,
    onToggleFinished: (Int) -> Unit,
    onAllDoneTap: () -> Unit,
    onToggleDayOffDuty: (LocalDate) -> Unit,
    onShowOffDayPeriods: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors

    if (day == null || day.isRestDay) {
        EmptyState(
            icon = Icons.Rounded.Coffee,
            title = "Rest Day",
            subtitle = "It's Friday — no classes scheduled. Enjoy your day off!",
        )
        return
    }

    if (day.isOffDuty && !state.showOffDayPeriods) {
        OffDutyEmptyState(
            day = day,
            onBackOnDuty = { onToggleDayOffDuty(day.date) },
            onViewPeriods = onShowOffDayPeriods,
        )
        return
    }

    if (periods.isEmpty()) {
        EmptyState(
            icon = Icons.Rounded.EventBusy,
            title = "No classes",
            subtitle = "No periods scheduled for ${day.label}.",
        )
        return
    }

    val dayKey = com.example.jadwal.domain.DayKey.fromKey(day.key)
    val dayOverrides = dayKey?.let { state.overrides[it] }.orEmpty()

    if (
        isAllDoneForToday(
            periods = periods,
            overrides = dayOverrides,
            isToday = day.isToday,
            showAllDoneOverride = state.showAllDoneOverride,
            now = state.now,
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onAllDoneTap),
        ) {
            EmptyState(
                icon = Icons.Rounded.CheckCircle,
                title = "All done for today!",
                subtitle = "You've finished every period scheduled today.",
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Dimens.Space.base,
            top = Dimens.Space.xs,
            end = Dimens.Space.base,
            bottom = Dimens.Space.xl,
        ),
    ) {
        items(periods.size) { index ->
            val period = periods[index]
            val showStatus = day.isToday
            PeriodCard(
                period = period,
                now = state.now,
                showStatus = showStatus,
                isVeryNext = showStatus &&
                    period.statusAt(state.now) == PeriodStatus.Upcoming &&
                    periods.take(index).none {
                        it.statusAt(state.now) == PeriodStatus.Upcoming
                    },
                isManuallyFinished = period.periodNumber in dayOverrides,
                onToggleFinished = if (day.isToday && period.statusAt(state.now) != PeriodStatus.Finished) {
                    { onToggleFinished(period.periodNumber) }
                } else {
                    null
                },
            )

            val next = periods.getOrNull(index + 1)
            if (next != null) {
                val gap = period.gapInMinutes(next)
                if (gap > 0) {
                    BreakIndicator(
                        label = breakLabel(gap, period),
                        gapMinutes = gap,
                        isNow = day.isToday &&
                            state.now.toSecondOfDay() >= period.end.minutes * 60 &&
                            state.now.toSecondOfDay() < next.start.minutes * 60,
                    )
                } else {
                    Spacer(modifier = Modifier.height(Dimens.Space.md))
                }
            }
        }
    }
}

@Composable
private fun OffDutyEmptyState(
    day: HomeDay,
    onBackOnDuty: () -> Unit,
    onViewPeriods: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.Space.xxl),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(Dimens.Size.emptyIconWell)
                    .background(colors.surfaceContainerHighest, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.EventBusy,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(Dimens.Icon.hugePlus),
                )
            }
            Spacer(modifier = Modifier.height(Dimens.Space.base))
            Text(
                text = if (day.isWeeklyOff) "Off every ${day.label}" else "Day off",
                style = JadwalType.headlineSm,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(Dimens.Space.xsPlus))
            Text(
                text = "Class notifications are paused for this day.",
                style = JadwalType.bodyMd,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(Dimens.Space.lg))
            FilledTonalButton(
                onClick = onBackOnDuty,
                modifier = Modifier.heightIn(min = Dimens.Size.button),
                shape = RoundedCornerShape(Dimens.Radius.input),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = colors.actionSubtle,
                    contentColor = colors.action,
                ),
            ) {
                Text(
                    text = "Back on duty",
                    style = JadwalType.label14.copy(fontWeight = FontWeight.SemiBold),
                )
            }
            Spacer(modifier = Modifier.height(Dimens.Space.xs))
            TextButton(
                onClick = onViewPeriods,
                modifier = Modifier.heightIn(min = Dimens.Size.button),
            ) {
                Text(
                    text = "View periods anyway",
                    style = JadwalType.body.copy(fontWeight = FontWeight.Medium),
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun EmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    val colors = MaterialTheme.jadwalColors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.Space.xxl),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(Dimens.Size.emptyIconWell)
                    .background(colors.actionSubtle, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.action,
                    modifier = Modifier.size(Dimens.Icon.hugePlus),
                )
            }
            Spacer(modifier = Modifier.height(Dimens.Space.base))
            Text(
                text = title,
                style = JadwalType.headlineSm,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(Dimens.Space.xsPlus))
            Text(
                text = subtitle,
                style = JadwalType.bodyMd,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun UpdateAvailableBanner(
    tagName: String,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .padding(
                start = Dimens.Space.base,
                top = Dimens.Space.smPlus,
                end = Dimens.Space.base,
            )
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.Radius.card))
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(Dimens.Radius.card),
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(Dimens.Stroke.thin, colors.action.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = Dimens.Space.md,
                vertical = Dimens.Space.smPlus,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space.smPlus),
        ) {
            Box(
                modifier = Modifier
                    .size(Dimens.Size.iconWell32)
                    .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.badge)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdateAlt,
                    contentDescription = null,
                    tint = colors.action,
                    modifier = Modifier.size(Dimens.Icon.lg),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Update ready \u2022 $tagName",
                    style = JadwalType.labelMd,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Tap to see what's new & install",
                    style = JadwalType.bodySm,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .background(colors.action, CircleShape)
                    .padding(horizontal = Dimens.Space.smPlus, vertical = Dimens.Space.xs),
            ) {
                Text(
                    text = "View",
                    style = JadwalType.labelSm,
                    color = colors.onAction,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .size(Dimens.Size.iconWell32)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss update notice",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(Dimens.Icon.base),
                )
            }
        }
    }
}
