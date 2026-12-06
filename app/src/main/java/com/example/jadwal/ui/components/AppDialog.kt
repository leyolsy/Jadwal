package com.example.jadwal.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/** Canonical confirm dialog; one source for every destructive prompt (sketch §3.7). */
object AppDialog {
    @Composable
    fun Confirm(
        title: String,
        body: String,
        confirmLabel: String,
        onConfirm: () -> Unit,
        onDismiss: () -> Unit,
        cancelLabel: String = "Cancel",
        danger: Boolean = true,
        modifier: Modifier = Modifier,
    ) {
        val colors = MaterialTheme.jadwalColors
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = modifier,
            containerColor = colors.surface,
            shape = RoundedCornerShape(Dimens.Radius.sheet),
            title = {
                Text(
                    text = title,
                    style = JadwalType.dialogTitle.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                )
            },
            text = {
                Text(
                    text = body,
                    style = JadwalType.body,
                    color = colors.textSecondary,
                )
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(cancelLabel, style = JadwalType.body)
                }
            },
            confirmButton = {
                if (danger) {
                    TextButton(onClick = onConfirm) {
                        Text(
                            text = confirmLabel,
                            style = JadwalType.body.copy(fontWeight = FontWeight.Bold),
                            color = colors.danger,
                        )
                    }
                } else {
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.action,
                            contentColor = colors.onAction,
                        ),
                    ) {
                        Text(
                            text = confirmLabel,
                            style = JadwalType.body.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            },
        )
    }
}
