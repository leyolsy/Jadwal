package com.example.jadwal.ui.library

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.domain.SavedTimetable
import com.example.jadwal.ui.components.AppDialog
import com.example.jadwal.ui.components.AppFeedbackHost
import com.example.jadwal.ui.components.AppSheet
import com.example.jadwal.ui.components.rememberAppFeedback
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors
import com.example.jadwal.data.FileIntake
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** All screen callbacks in one value, matching the Home/Edit/Misc convention. */
data class SavedTimetablesActions(
    val onBack: () -> Unit = {},
    val onImportFile: (String, String) -> Unit = { _, _ -> },
    val onSaveCurrent: (String) -> Unit = {},
    val onActivate: (SavedTimetable) -> Unit = {},
    val onRename: (String, String) -> Unit = { _, _ -> },
    val onDuplicate: (SavedTimetable) -> Unit = {},
    val onDelete: (SavedTimetable) -> Unit = {},
    val onShare: (SavedTimetable) -> Unit = {},
    val onSaveToDownloads: (SavedTimetable) -> Unit = {},
    val exportFileName: (SavedTimetable) -> String = { "" },
)

/**
 * Wires the library to [SavedTimetablesViewModel], owns the document picker and
 * the transient name/delete/export prompts.
 */
@Composable
fun SavedTimetablesRoute(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: SavedTimetablesViewModel =
        viewModel(factory = SavedTimetablesViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val feedback = rememberAppFeedback()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val document = withContext(Dispatchers.IO) { readDocument(context, uri) }
            if (document == null) {
                feedback.showError("Could not read the selected file. Choose a timetable under 2 MiB.")
            } else {
                viewModel.importFile(document.first, document.second)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SavedTimetablesEffect.Message -> feedback.show(effect.text, effect.kind)
            }
        }
    }

    SavedTimetablesScreen(
        state = state,
        actions = SavedTimetablesActions(
            onBack = onBack,
            onImportFile = viewModel::importFile,
            onSaveCurrent = viewModel::saveCurrent,
            onActivate = viewModel::activate,
            onRename = viewModel::rename,
            onDuplicate = viewModel::duplicate,
            onDelete = viewModel::delete,
            onShare = viewModel::share,
            onSaveToDownloads = viewModel::saveToDownloads,
            exportFileName = viewModel::exportFileName,
        ),
        onImportClick = {
            picker.launch(
                arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"),
            )
        },
    )

    AppFeedbackHost(state = feedback, modifier = Modifier.fillMaxSize())
}

/** Stateless library list with the pinned active card and the export sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedTimetablesScreen(
    state: SavedTimetablesUiState,
    actions: SavedTimetablesActions,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    var nameDialog by remember { mutableStateOf<NameDialogRequest?>(null) }
    var deleteTarget by remember { mutableStateOf<SavedTimetable?>(null) }
    var exportTarget by remember { mutableStateOf<SavedTimetable?>(null) }

    Surface(modifier = modifier.fillMaxSize(), color = colors.surface) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = {
                    Text(
                        text = "Saved Timetables",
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface),
            )

            if (state.loading) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = colors.action)
                }
            } else {
                val onSaveCurrentClick = {
                    nameDialog = NameDialogRequest(
                        title = "Save Current Timetable",
                        initial = "${state.active?.teacher ?: "My"} Timetable",
                        description = "Save a snapshot of your current timetable so you can switch back anytime:",
                        confirmLabel = "Save Timetable",
                        onConfirm = actions.onSaveCurrent,
                    )
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(Dimens.Space.base),
                ) {
                    if (state.entries.isEmpty()) {
                        item(key = "empty") {
                            EmptyLibrary(
                                onSaveCurrentClick = onSaveCurrentClick,
                                onImportClick = onImportClick,
                            )
                        }
                    } else {
                        item(key = "toolbar") {
                            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm)) {
                                Button(
                                    onClick = onSaveCurrentClick,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(Dimens.Size.touchTarget),
                                    shape = RoundedCornerShape(Dimens.Radius.input),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.actionSubtle,
                                        contentColor = colors.action,
                                    ),
                                    contentPadding = PaddingValues(horizontal = Dimens.Space.sm),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.BookmarkAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(Dimens.Icon.lg),
                                    )
                                    Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
                                    Text(
                                        text = "Save Current",
                                        style = JadwalType.body135.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                OutlinedButton(
                                    onClick = onImportClick,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(Dimens.Size.touchTarget),
                                    shape = RoundedCornerShape(Dimens.Radius.input),
                                    border = BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = colors.textPrimary,
                                    ),
                                    contentPadding = PaddingValues(horizontal = Dimens.Space.sm),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FileOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(Dimens.Icon.lg),
                                    )
                                    Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
                                    Text(
                                        text = "Import File",
                                        style = JadwalType.body135.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        item(key = "header-space") {
                            Spacer(modifier = Modifier.height(Dimens.Space.lg))
                        }
                        item(key = "header") {
                            Text(
                                text = "SAVED TIMETABLES (${state.entries.size})",
                                style = JadwalType.sectionHeader,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        item(key = "header-gap") {
                            Spacer(modifier = Modifier.height(Dimens.Space.sm))
                        }

                        state.active?.let { entry ->
                            item(key = "active-${entry.id}") {
                                ScheduleCard(
                                    entry = entry,
                                    isActive = true,
                                    onActivate = {},
                                    onShare = { actions.onShare(entry) },
                                    onExport = { exportTarget = entry },
                                    onRename = {
                                        nameDialog = NameDialogRequest(
                                            title = "Rename Timetable",
                                            initial = entry.name,
                                            description = null,
                                            confirmLabel = "Save",
                                            onConfirm = { name ->
                                                actions.onRename(entry.id, name)
                                            },
                                        )
                                    },
                                    onDuplicate = { actions.onDuplicate(entry) },
                                    onDelete = { deleteTarget = entry },
                                    canDelete = state.entries.size == 1,
                                    modifier = Modifier.padding(bottom = Dimens.Space.sm),
                                )
                            }
                        }
                        items(items = state.inactive, key = { it.id }) { entry ->
                            ScheduleCard(
                                entry = entry,
                                isActive = false,
                                onActivate = { actions.onActivate(entry) },
                                onShare = { actions.onShare(entry) },
                                onExport = { exportTarget = entry },
                                onRename = {
                                    nameDialog = NameDialogRequest(
                                        title = "Rename Timetable",
                                        initial = entry.name,
                                        description = null,
                                        confirmLabel = "Save",
                                        onConfirm = { name -> actions.onRename(entry.id, name) },
                                    )
                                },
                                onDuplicate = { actions.onDuplicate(entry) },
                                onDelete = { deleteTarget = entry },
                                modifier = Modifier.padding(bottom = Dimens.Space.sm),
                            )
                        }
                    }
                }
            }
        }
    }

    nameDialog?.let { request ->
        ScheduleNameDialog(
            request = request,
            onDismiss = { nameDialog = null },
        )
    }

    deleteTarget?.let { entry ->
        AppDialog.Confirm(
            title = "Delete Timetable?",
            body = "Are you sure you want to delete \"${entry.name}\"? " +
                "This action cannot be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                actions.onDelete(entry)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }

    exportTarget?.let { entry ->
        ExportSheet(
            fileName = actions.exportFileName(entry),
            onShare = { actions.onShare(entry) },
            onSaveToDownloads = { actions.onSaveToDownloads(entry) },
            onDismiss = { exportTarget = null },
        )
    }
}

private data class NameDialogRequest(
    val title: String,
    val initial: String,
    val description: String?,
    val confirmLabel: String,
    val onConfirm: (String) -> Unit,
)

@Composable
private fun ScheduleNameDialog(
    request: NameDialogRequest,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    val focusRequester = remember { FocusRequester() }
    var name by remember(request) { mutableStateOf(request.initial) }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(Dimens.Radius.sheet),
        title = {
            Text(
                text = request.title,
                style = JadwalType.dialogTitle,
                color = colors.textPrimary,
            )
        },
        text = {
            Column {
                request.description?.let { description ->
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = JadwalType.label14,
                    label = { Text("Schedule Name", style = JadwalType.body) },
                    placeholder = {
                        Text(
                            text = "e.g. Term 1, Exam Week",
                            style = JadwalType.body,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    shape = RoundedCornerShape(Dimens.Radius.input),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surfaceContainer,
                        unfocusedContainerColor = colors.surfaceContainer,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedBorderColor = colors.action,
                        unfocusedBorderColor = colors.borderSubtle,
                        cursorColor = colors.action,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", style = JadwalType.body, color = colors.textSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) {
                        request.onConfirm(trimmed)
                        onDismiss()
                    }
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.action,
                    contentColor = colors.onAction,
                ),
            ) {
                Text(
                    text = request.confirmLabel,
                    style = JadwalType.body.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
            }
        },
    )
}

@Composable
private fun EmptyLibrary(
    onSaveCurrentClick: () -> Unit,
    onImportClick: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.weekStrip))
            .padding(Dimens.Space.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(Dimens.Size.iconWell40)
                .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.input)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(Dimens.Icon.xl),
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.md))
        Text(
            text = "No saved timetables yet",
            style = JadwalType.title17.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.xs))
        Text(
            text = "Save a snapshot of your current timetable to switch between schedules anytime, or import one from a file.",
            style = JadwalType.body,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.lg))
        Button(
            onClick = onSaveCurrentClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.Size.touchTarget),
            shape = RoundedCornerShape(Dimens.Radius.input),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.action,
                contentColor = colors.onAction,
            ),
        ) {
            Icon(
                imageVector = Icons.Outlined.BookmarkAdd,
                contentDescription = null,
                modifier = Modifier.size(Dimens.Icon.lg),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
            Text(
                text = "Save Current Timetable",
                style = JadwalType.body135.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.sm))
        OutlinedButton(
            onClick = onImportClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.Size.touchTarget),
            shape = RoundedCornerShape(Dimens.Radius.input),
            border = BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = colors.textPrimary,
            ),
        ) {
            Icon(
                imageVector = Icons.Rounded.FileOpen,
                contentDescription = null,
                modifier = Modifier.size(Dimens.Icon.lg),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
            Text(
                text = "Import File",
                style = JadwalType.body135.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ExportSheet(
    fileName: String,
    onShare: () -> Unit,
    onSaveToDownloads: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    AppSheet(onDismissRequest = onDismiss) {
        Text(
            text = "Export \"$fileName\"",
            style = JadwalType.title17.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.md))
        ExportTile(
            icon = Icons.Rounded.Share,
            title = "Share File…",
            subtitle = "Send via WhatsApp, Drive, Bluetooth, or Email",
            onClick = {
                onShare()
                onDismiss()
            },
        )
        Spacer(modifier = Modifier.height(Dimens.Space.sm))
        ExportTile(
            icon = Icons.Rounded.Download,
            title = "Save to Downloads Folder",
            subtitle = "Download directly into public storage",
            onClick = {
                onSaveToDownloads()
                onDismiss()
            },
        )
    }
}

@Composable
private fun ExportTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.Radius.input))
            .clickable(onClick = onClick)
            .padding(Dimens.Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
                modifier = Modifier.size(Dimens.Icon.xl),
            )
        }
        Spacer(modifier = Modifier.width(Dimens.Space.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = JadwalType.button,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(Dimens.Space.xxs))
            Text(
                text = subtitle,
                style = JadwalType.body12,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Reads a picked document as UTF-8, capped so a wrong file cannot exhaust memory. */
private fun readDocument(context: Context, uri: Uri): Pair<String, String>? {
    return try {
        val displayName = context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }?.takeIf { it.isNotBlank() } ?: "Imported Timetable"

        val text = FileIntake.readStream(uri, context.contentResolver) ?: return null
        displayName to text
    } catch (_: Exception) {
        null
    }
}
