package com.example.jadwal.ui.edit

import androidx.compose.runtime.Composable
import com.example.jadwal.ui.components.AppDialog

/** Back-out confirmation when the draft differs from the saved timetable. */
@Composable
fun DiscardDialog(
    onDiscard: () -> Unit,
    onKeepEditing: () -> Unit,
) {
    AppDialog.Confirm(
        title = "Unsaved Changes",
        body = "You have unsaved changes. Do you want to discard them?",
        confirmLabel = "Discard",
        cancelLabel = "Keep Editing",
        onConfirm = onDiscard,
        onDismiss = onKeepEditing,
    )
}
