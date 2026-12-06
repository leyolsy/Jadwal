package com.example.jadwal.ui.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.Period
import com.example.jadwal.ui.components.AppDialog
import com.example.jadwal.ui.components.AppFeedbackHost
import com.example.jadwal.ui.components.rememberAppFeedback
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/** All screen callbacks in one value, matching the Home/Setup convention. */
data class EditActions(
    val onBack: () -> Unit = {},
    val onUndo: () -> Unit = {},
    val onRedo: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onCellClick: (DayKey, Int) -> Unit = { _, _ -> },
    val onCellLongPress: (DayKey, Int) -> Unit = { _, _ -> },
    val onColumnLongPress: (Int) -> Unit = {},
    val onAddColumn: () -> Unit = {},
    val onRepair: (DayKey, Period) -> Unit = { _, _ -> },
    val onDiscard: () -> Unit = {},
    val onKeepEditing: () -> Unit = {},
)

private data class EditTarget(val day: DayKey, val number: Int, val record: Period? = null)

/**
 * Wires the editor to [EditTimetableViewModel], owns the transient sheet/dialog
 * state, and forwards `Saved` to the caller (navigation is wired separately).
 */
@Composable
fun EditTimetableRoute(
    container: AppContainer,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val viewModel: EditTimetableViewModel =
        viewModel(factory = EditTimetableViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val feedback = rememberAppFeedback()
    var showDiscard by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<EditTarget?>(null) }
    var reordering by remember { mutableStateOf<EditTarget?>(null) }
    var deletingPeriod by remember { mutableStateOf<EditTarget?>(null) }
    var deletingColumn by remember { mutableStateOf<Int?>(null) }

    BackHandler {
        if (state.saving) return@BackHandler
        if (state.hasChanges) showDiscard = true else onBack()
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                EditTimetableEffect.Saved -> onSaved()
                is EditTimetableEffect.Message -> feedback.show(effect.text, effect.kind)
            }
        }
    }

    EditTimetableScreen(
        state = state,
        actions = EditActions(
            onBack = {
                if (state.hasChanges) showDiscard = true else onBack()
            },
            onUndo = { viewModel.undo() },
            onRedo = { viewModel.redo() },
            onSave = { viewModel.save() },
            onCellClick = { day, number ->
                if (!viewModel.state.value.saving) editing = EditTarget(day, number)
            },
            onCellLongPress = { day, number ->
                if (!viewModel.state.value.saving) reordering = EditTarget(day, number)
            },
            onRepair = { day, period ->
                if (!viewModel.state.value.saving) reordering = EditTarget(day, period.periodNumber, period)
            },
            onColumnLongPress = column@{ number ->
                if (viewModel.state.value.saving) return@column
                if (state.periodCount <= 1) {
                    feedback.showError("Cannot remove the only period column.")
                } else {
                    deletingColumn = number
                }
            },
            onAddColumn = { viewModel.addColumn() },
            onDiscard = {
                showDiscard = false
                onBack()
            },
            onKeepEditing = { showDiscard = false },
        ),
        showDiscardDialog = showDiscard,
    )

    editing?.let { target ->
        val existing = state.period(target.day, target.number)
        PeriodEditSheet(
            day = target.day,
            periodNumber = target.number,
            existing = existing,
            onSave = { subject, classroom, start, end ->
                val saved = viewModel.setPeriod(
                    target.day,
                    target.number,
                    subject,
                    classroom,
                    start,
                    end,
                )
                if (saved) editing = null
            },
            onDelete = if (existing == null) null else {
                { deletingPeriod = target }
            },
            onDismiss = { editing = null },
        )
    }

    reordering?.let { target ->
        val occupied = state.days[target.day].orEmpty()
            .mapTo(mutableSetOf()) { it.periodNumber }
        ReorderSheet(
            periodNumber = target.number,
            periodCount = state.periodCount,
            occupied = occupied,
            onMove = { destination ->
                when (val outcome = viewModel.reorder(target.day, target.number, destination, target.record)) {
                    ReorderOutcome.Moved -> reordering = null
                    ReorderOutcome.SameSlot, ReorderOutcome.SourceEmpty -> reordering = null
                    is ReorderOutcome.TargetOccupied ->
                        feedback.showError("That slot is already occupied.")
                    is ReorderOutcome.OutOfRange ->
                        feedback.showError("That slot is outside the grid.")
                }
            },
            onDismiss = { reordering = null },
            onDelete = if (target.record == null) null else {
                {
                    reordering = null
                    deletingPeriod = target
                }
            },
        )
    }

    deletingPeriod?.let { target ->
        AppDialog.Confirm(
            title = "Delete Period?",
            body = "This will remove Period ${target.number} from ${target.day.label}.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deletePeriod(target.day, target.number, target.record)
                deletingPeriod = null
                editing = null
            },
            onDismiss = { deletingPeriod = null },
        )
    }

    deletingColumn?.let { number ->
        AppDialog.Confirm(
            title = "Delete Period $number Column?",
            body = "This will remove Period $number and all its scheduled classes " +
                "across all days. Subsequent periods will be shifted down.",
            confirmLabel = "Delete Column",
            onConfirm = {
                viewModel.removeColumn(number)
                deletingColumn = null
            },
            onDismiss = { deletingColumn = null },
        )
    }

    AppFeedbackHost(state = feedback, modifier = Modifier.fillMaxSize())
}

/** Stateless editor: grid, undo/redo bar, Save bar and the discard prompt. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTimetableScreen(
    state: EditTimetableUiState,
    actions: EditActions,
    modifier: Modifier = Modifier,
    showDiscardDialog: Boolean = false,
) {
    val colors = MaterialTheme.jadwalColors
    Surface(modifier = modifier.fillMaxSize(), color = colors.surface) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = {
                    Text(
                        text = "Edit Timetable",
                        style = JadwalType.title17.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = actions.onBack, enabled = !state.saving) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = actions.onUndo, enabled = state.canUndo) {
                        Icon(
                            imageVector = Icons.Rounded.Undo,
                            contentDescription = "Undo",
                            tint = if (state.canUndo) colors.textPrimary else colors.borderMuted,
                        )
                    }
                    IconButton(onClick = actions.onRedo, enabled = state.canRedo) {
                        Icon(
                            imageVector = Icons.Rounded.Redo,
                            contentDescription = "Redo",
                            tint = if (state.canRedo) colors.textPrimary else colors.borderMuted,
                        )
                    }
                    Spacer(modifier = Modifier.width(Dimens.Space.sm))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                EditGrid(
                    periodCount = state.periodCount,
                    days = state.days,
                    onCellClick = actions.onCellClick,
                    onCellLongPress = actions.onCellLongPress,
                    onColumnLongPress = actions.onColumnLongPress,
                    onAddColumn = actions.onAddColumn,
                    onRepair = actions.onRepair,
                )
            }
            SaveBar(
                hasChanges = state.hasChanges,
                saving = state.saving,
                onSave = actions.onSave,
            )
        }
    }

    if (showDiscardDialog) {
        DiscardDialog(
            onDiscard = actions.onDiscard,
            onKeepEditing = actions.onKeepEditing,
        )
    }
}

@Composable
private fun SaveBar(
    hasChanges: Boolean,
    saving: Boolean,
    onSave: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    Column(modifier = Modifier.fillMaxWidth().background(colors.surface)) {
        HorizontalDivider(
            thickness = Dimens.Stroke.hairline,
            color = colors.borderSubtle,
        )
        Box(
            modifier = Modifier.padding(
                start = Dimens.Space.base,
                top = Dimens.Space.sm,
                end = Dimens.Space.base,
                bottom = Dimens.Space.base,
            ),
        ) {
            Button(
                onClick = onSave,
                enabled = hasChanges && !saving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Dimens.Size.button),
                shape = RoundedCornerShape(Dimens.Radius.card),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.action,
                    contentColor = colors.onAction,
                    disabledContainerColor = colors.surfaceContainerHighest,
                    disabledContentColor = colors.borderMuted,
                ),
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(Dimens.Icon.xl)
                            .semantics { contentDescription = "Saving" },
                        color = colors.action,
                        strokeWidth = Dimens.Stroke.thick,
                    )
                } else {
                    Text(text = "Save", style = JadwalType.button)
                }
            }
        }
    }
}
