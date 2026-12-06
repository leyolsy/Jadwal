package com.example.jadwal.ui.timings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.TimingProfile
import com.example.jadwal.ui.components.AppDialog
import com.example.jadwal.ui.components.AppFeedbackHost
import com.example.jadwal.ui.components.AppSheet
import com.example.jadwal.ui.components.rememberAppFeedback
import com.example.jadwal.ui.setup.ProfileImportDialog
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/** All screen callbacks in one value, matching the Home/Edit convention. */
data class PeriodTimingsActions(
    val onBack: () -> Unit = {},
    val onSelectProfile: (String) -> Unit = {},
    val onCreateProfile: (String) -> Unit = {},
    val onRenameProfile: (String) -> Unit = {},
    val onDuplicateProfile: () -> Unit = {},
    val onDeleteProfile: () -> Unit = {},
    val onShareProfile: () -> Unit = {},
    val onSetStart: (Int, MinuteOfDay) -> Unit = { _, _ -> },
    val onSetEnd: (Int, MinuteOfDay) -> Unit = { _, _ -> },
    val onAddPeriod: () -> Unit = {},
    val onRemovePeriod: () -> Unit = {},
    val onSaveProfile: () -> Unit = {},
    val onApply: () -> Unit = {},
    val onOpenImport: () -> Unit = {},
    val onImport: (String) -> Unit = {},
)

/**
 * Wires the screen to [PeriodTimingsViewModel], owns the import flow and
 * forwards every effect to the shared feedback host.
 */
@Composable
fun PeriodTimingsRoute(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: PeriodTimingsViewModel =
        viewModel(factory = PeriodTimingsViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val feedback = rememberAppFeedback()
    var importOpen by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<Pair<String, TimingProfile>?>(null) }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is PeriodTimingsEffect.Message -> feedback.show(effect.text, effect.kind)
            }
        }
    }

    PeriodTimingsScreen(
        state = state,
        actions = PeriodTimingsActions(
            onBack = onBack,
            onSelectProfile = viewModel::select,
            onCreateProfile = viewModel::create,
            onRenameProfile = viewModel::rename,
            onDuplicateProfile = viewModel::duplicate,
            onDeleteProfile = viewModel::delete,
            onShareProfile = viewModel::share,
            onSetStart = viewModel::setStart,
            onSetEnd = viewModel::setEnd,
            onAddPeriod = viewModel::addPeriodSlot,
            onRemovePeriod = viewModel::removeLastPeriodSlot,
            onSaveProfile = viewModel::saveProfile,
            onApply = viewModel::apply,
            onOpenImport = { importOpen = true },
            onImport = viewModel::importPayload,
        ),
    )

    if (importOpen) {
        ImportProfileDialog(
            onInspect = { raw ->
                importOpen = false
                val parsed = PeriodTimingsViewModel.parseProfilePayload(raw)
                if (parsed == null) {
                    feedback.showError("Could not parse timing profile from link or code.")
                } else {
                    pendingImport = raw to parsed
                }
            },
            onDismiss = { importOpen = false },
        )
    }

    pendingImport?.let { (raw, profile) ->
        ProfileImportDialog(
            profile = profile,
            onImport = {
                pendingImport = null
                viewModel.importPayload(raw)
            },
            onDismiss = { pendingImport = null },
        )
    }

    AppFeedbackHost(state = feedback, modifier = Modifier.fillMaxSize())
}

/** Stateless timings screen: profile selector bar, slots and contextual bottom bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodTimingsScreen(
    state: PeriodTimingsUiState,
    actions: PeriodTimingsActions,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    var showProfilesSheet by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showApply by remember { mutableStateOf(false) }
    var showRemovePeriod by remember { mutableStateOf(false) }

    val selectedProfile = state.selectedProfile
    val headerSubtitle = if (selectedProfile != null && state.periodCount > 0) {
        profileSpanSummary(selectedProfile, state.periodCount)
    } else {
        "Schedule profiles & bulk times"
    }

    Surface(modifier = modifier.fillMaxSize(), color = colors.surface) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = {
                    Column {
                        Text(
                            text = "Period Timings",
                            style = JadwalType.title17.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = headerSubtitle,
                            style = JadwalType.body12,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface),
            )

            if (state.loading || selectedProfile == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.action)
                }
            } else {
                val isApplied = selectedProfile.id == state.activeProfileId
                ProfileSelectorBar(
                    profile = selectedProfile,
                    profileCount = state.profiles.size,
                    isApplied = isApplied,
                    canDelete = state.profiles.size > 1,
                    onOpenSelector = { showProfilesSheet = true },
                    onShare = actions.onShareProfile,
                    onRename = { showRename = true },
                    onDuplicate = actions.onDuplicateProfile,
                    onDelete = { showDelete = true },
                )
                SlotsList(
                    profile = selectedProfile,
                    periodCount = state.periodCount,
                    onSetStart = actions.onSetStart,
                    onSetEnd = actions.onSetEnd,
                    onAdd = actions.onAddPeriod,
                    onRemove = { showRemovePeriod = true },
                    modifier = Modifier.weight(1f),
                )
                BottomBar(
                    profileName = selectedProfile.name,
                    isApplied = isApplied,
                    hasUnsavedChanges = state.hasUnsavedProfileChanges,
                    busy = state.busy,
                    onSave = actions.onSaveProfile,
                    onApply = { showApply = true },
                )
            }
        }
    }

    if (showProfilesSheet) {
        TimingProfilesSheet(
            profiles = state.profiles,
            selectedId = state.selectedId,
            activeProfileId = state.activeProfileId,
            periodCount = state.periodCount,
            onSelect = { id ->
                actions.onSelectProfile(id)
                showProfilesSheet = false
            },
            onCreateNew = {
                showProfilesSheet = false
                showCreate = true
            },
            onImport = {
                showProfilesSheet = false
                actions.onOpenImport()
            },
            onDismiss = { showProfilesSheet = false },
        )
    }

    val profile = state.selectedProfile
    if (showCreate) {
        ProfileNameDialog(
            title = "New Timing Profile",
            description = "Give your timing profile a recognizable name " +
                "(e.g. \"Winter Timings\", \"Exam Schedule\").",
            initialName = "Schedule ${state.profiles.size + 1}",
            confirmLabel = "Create",
            onConfirm = {
                showCreate = false
                actions.onCreateProfile(it)
            },
            onDismiss = { showCreate = false },
        )
    }
    if (showRename && profile != null) {
        ProfileNameDialog(
            title = "Rename Profile",
            description = null,
            initialName = profile.name,
            confirmLabel = "Save",
            onConfirm = {
                showRename = false
                actions.onRenameProfile(it)
            },
            onDismiss = { showRename = false },
        )
    }
    if (showDelete && profile != null) {
        AppDialog.Confirm(
            title = "Delete \"${profile.name}\"?",
            body = "This timing profile will be removed. Timetable periods currently " +
                "using these timings will remain unaffected.",
            confirmLabel = "Delete",
            onConfirm = {
                showDelete = false
                actions.onDeleteProfile()
            },
            onDismiss = { showDelete = false },
        )
    }
    if (showApply && profile != null) {
        AppDialog.Confirm(
            title = "Apply \"${profile.name}\"?",
            body = "This will update start and end times for all matching period slots " +
                "across Saturday\u2013Thursday in your active timetable.",
            confirmLabel = "Apply Now",
            danger = false,
            onConfirm = {
                showApply = false
                actions.onApply()
            },
            onDismiss = { showApply = false },
        )
    }
    if (showRemovePeriod) {
        AppDialog.Confirm(
            title = "Remove Period ${state.periodCount}?",
            body = "This will decrease the configured periods from ${state.periodCount} " +
                "to ${state.periodCount - 1}.",
            confirmLabel = "Remove",
            onConfirm = {
                showRemovePeriod = false
                actions.onRemovePeriod()
            },
            onDismiss = { showRemovePeriod = false },
        )
    }
}

private fun profileSpanSummary(profile: TimingProfile, periodCount: Int): String {
    val firstStart = profile.timingFor(1).start.format()
    val lastEnd = profile.timingFor(periodCount).end.format()
    val noun = if (periodCount == 1) "period" else "periods"
    return "$periodCount $noun \u00B7 $firstStart \u2013 $lastEnd"
}

@Composable
private fun ProfileSelectorBar(
    profile: TimingProfile,
    profileCount: Int,
    isApplied: Boolean,
    canDelete: Boolean,
    onOpenSelector: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    var menuOpen by remember { mutableStateOf(false) }
    val selectorShape = RoundedCornerShape(Dimens.Radius.input)

    Column(modifier = Modifier.fillMaxWidth().background(colors.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.Space.base, vertical = Dimens.Space.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Dimens.Size.touchTarget)
                    .clip(selectorShape)
                    .background(colors.surfaceContainer, selectorShape)
                    .border(BorderStroke(Dimens.Stroke.thin, colors.borderSubtle), selectorShape)
                    .clickable(role = Role.Button, onClick = onOpenSelector)
                    .padding(horizontal = Dimens.Space.md, vertical = Dimens.Space.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(Dimens.Size.statusDot)
                        .background(
                            color = if (isApplied) colors.action else colors.textSecondary,
                            shape = CircleShape,
                        ),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.sm))
                Text(
                    text = profile.name,
                    style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isApplied) {
                    Spacer(modifier = Modifier.width(Dimens.Space.sm))
                    Box(
                        modifier = Modifier
                            .background(
                                colors.action.copy(alpha = 0.14f),
                                RoundedCornerShape(Dimens.Radius.chip),
                            )
                            .padding(horizontal = Dimens.Space.xsPlus, vertical = Dimens.Space.xxs),
                    ) {
                        Text(
                            text = "Active",
                            style = JadwalType.pill,
                            color = colors.action,
                            maxLines = 1,
                        )
                    }
                } else if (profileCount > 1) {
                    Spacer(modifier = Modifier.width(Dimens.Space.sm))
                    Text(
                        text = "$profileCount saved",
                        style = JadwalType.meta,
                        color = colors.textSecondary,
                        maxLines = 1,
                    )
                }
                Spacer(modifier = Modifier.width(Dimens.Space.xs))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Switch timing profile",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(Dimens.Icon.xl),
                )
            }

            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier
                        .size(Dimens.Size.touchTarget)
                        .clip(selectorShape)
                        .background(colors.surfaceContainer, selectorShape)
                        .border(BorderStroke(Dimens.Stroke.thin, colors.borderSubtle), selectorShape),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Profile options",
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
                    ProfileMenuItem(
                        icon = Icons.Rounded.Share,
                        label = "Share Profile",
                        onClick = {
                            menuOpen = false
                            onShare()
                        },
                    )
                    ProfileMenuItem(
                        icon = Icons.Rounded.Edit,
                        label = "Rename",
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                    ProfileMenuItem(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Duplicate",
                        onClick = {
                            menuOpen = false
                            onDuplicate()
                        },
                    )
                    if (canDelete) {
                        ProfileMenuItem(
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
        HorizontalDivider(thickness = Dimens.Stroke.hairline, color = colors.borderSubtle)
    }
}

@Composable
private fun ProfileMenuItem(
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

@Composable
private fun TimingProfilesSheet(
    profiles: List<TimingProfile>,
    selectedId: String?,
    activeProfileId: String?,
    periodCount: Int,
    onSelect: (String) -> Unit,
    onCreateNew: () -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors

    AppSheet(onDismissRequest = onDismiss) {
        Text(
            text = "Timing Profiles",
            style = JadwalType.title17.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.xxs))
        Text(
            text = "Switch between saved bell schedules, create a new one, or import a profile.",
            style = JadwalType.body12,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.md))

        profiles.forEach { entry ->
            val isSelected = entry.id == selectedId
            val isActive = entry.id == activeProfileId
            val rowShape = RoundedCornerShape(Dimens.Radius.input)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Dimens.Space.sm)
                    .clip(rowShape)
                    .background(
                        if (isSelected) colors.actionSubtle else colors.surfaceContainer,
                        rowShape,
                    )
                    .border(
                        BorderStroke(
                            if (isSelected) Dimens.Stroke.medium else Dimens.Stroke.thin,
                            if (isSelected) colors.action else colors.borderSubtle,
                        ),
                        rowShape,
                    )
                    .clickable(role = Role.Button) { onSelect(entry.id) }
                    .padding(horizontal = Dimens.Space.md, vertical = Dimens.Space.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isSelected) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.RadioButtonUnchecked
                    },
                    contentDescription = null,
                    tint = if (isSelected) colors.action else colors.textSecondary,
                    modifier = Modifier.size(Dimens.Icon.xl),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.md))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = entry.name,
                            style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isActive) {
                            Spacer(modifier = Modifier.width(Dimens.Space.sm))
                            Box(
                                modifier = Modifier
                                    .background(
                                        colors.action.copy(alpha = 0.14f),
                                        RoundedCornerShape(Dimens.Radius.chip),
                                    )
                                    .padding(
                                        horizontal = Dimens.Space.xsPlus,
                                        vertical = Dimens.Space.xxs,
                                    ),
                            ) {
                                Text(
                                    text = "Active",
                                    style = JadwalType.pill,
                                    color = colors.action,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(Dimens.Space.xxs))
                    Text(
                        text = profileSpanSummary(entry, periodCount),
                        style = JadwalType.body12,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.Space.xs))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
        ) {
            Button(
                onClick = onCreateNew,
                modifier = Modifier
                    .weight(1f)
                    .height(Dimens.Size.touchTarget),
                shape = RoundedCornerShape(Dimens.Radius.input),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.action,
                    contentColor = colors.onAction,
                ),
                contentPadding = PaddingValues(horizontal = Dimens.Space.sm),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.Icon.lg),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
                Text(
                    text = "New Profile",
                    style = JadwalType.body135.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = onImport,
                modifier = Modifier
                    .weight(1f)
                    .height(Dimens.Size.touchTarget),
                shape = RoundedCornerShape(Dimens.Radius.input),
                border = BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
                contentPadding = PaddingValues(horizontal = Dimens.Space.sm),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileDownload,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.Icon.lg),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
                Text(
                    text = "Import",
                    style = JadwalType.body135.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BottomBar(
    profileName: String,
    isApplied: Boolean,
    hasUnsavedChanges: Boolean,
    busy: Boolean,
    onSave: () -> Unit,
    onApply: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors

    Column(modifier = Modifier.fillMaxWidth().background(colors.surface)) {
        HorizontalDivider(thickness = Dimens.Stroke.hairline, color = colors.borderSubtle)
        if (isApplied && !hasUnsavedChanges) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = Dimens.Space.base,
                        top = Dimens.Space.xsPlus,
                        end = Dimens.Space.sm,
                        bottom = Dimens.Space.sm,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.action,
                    modifier = Modifier.size(Dimens.Icon.lg),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.sm))
                Text(
                    text = "In use in timetable",
                    style = JadwalType.body.copy(fontWeight = FontWeight.Medium),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onApply,
                    enabled = !busy,
                ) {
                    Text(
                        text = "Re-apply",
                        style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.action,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = Dimens.Space.base,
                        top = Dimens.Space.sm,
                        end = Dimens.Space.base,
                        bottom = Dimens.Space.base,
                    ),
                horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
            ) {
                if (hasUnsavedChanges && !isApplied) {
                    OutlinedButton(
                        onClick = onSave,
                        enabled = !busy,
                        modifier = Modifier
                            .weight(2f)
                            .height(Dimens.Size.button),
                        shape = RoundedCornerShape(Dimens.Radius.card),
                        border = BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = colors.textPrimary,
                            disabledContentColor = colors.borderMuted,
                        ),
                        contentPadding = PaddingValues(horizontal = Dimens.Space.sm),
                    ) {
                        Text(
                            text = "Save",
                            style = JadwalType.button,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Button(
                    onClick = onApply,
                    enabled = !busy,
                    modifier = Modifier
                        .weight(3f)
                        .height(Dimens.Size.button),
                    shape = RoundedCornerShape(Dimens.Radius.card),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.action,
                        contentColor = colors.onAction,
                        disabledContainerColor = colors.surfaceContainerHighest,
                        disabledContentColor = colors.borderMuted,
                    ),
                    contentPadding = PaddingValues(horizontal = Dimens.Space.smPlus),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.Icon.lg),
                    )
                    Spacer(modifier = Modifier.width(Dimens.Space.xs))
                    Text(
                        text = when {
                            hasUnsavedChanges -> "Save & Apply to Timetable"
                            else -> "Apply \"$profileName\""
                        },
                        style = JadwalType.button,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileNameDialog(
    title: String,
    description: String?,
    initialName: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    var name by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(Dimens.Radius.sheet),
        title = {
            Text(
                text = title,
                style = JadwalType.dialogTitle.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (description != null) {
                    Text(
                        text = description,
                        style = JadwalType.body,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(Dimens.Space.md))
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = JadwalType.fieldValue,
                    label = {
                        Text(
                            text = "Profile Name",
                            style = JadwalType.body12.copy(fontWeight = FontWeight.Medium),
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                    ),
                    shape = RoundedCornerShape(Dimens.Radius.input),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedContainerColor = colors.surfaceContainer,
                        unfocusedContainerColor = colors.surfaceContainer,
                        cursorColor = colors.action,
                        focusedBorderColor = colors.action,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedLabelColor = colors.action,
                        unfocusedLabelColor = colors.textSecondary,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancel",
                    style = JadwalType.body,
                    color = colors.textSecondary,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(Dimens.Radius.input),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.action,
                    contentColor = colors.onAction,
                ),
            ) {
                Text(
                    text = confirmLabel,
                    style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        },
    )
}
