package com.example.jadwal.ui.timings

import android.content.ClipboardManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/**
 * Paste-a-profile intake. Pre-fills from the clipboard when the text looks like
 * a profile; [onInspect] owns parsing so this stays a pure input surface.
 */
@Composable
fun ImportProfileDialog(
    onInspect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    val context = LocalContext.current
    var raw by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (raw.isNotEmpty()) return@LaunchedEffect
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        val clip = clipboard?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
            ?.trim()
            .orEmpty()
        if (looksLikeProfile(clip)) raw = clip
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(Dimens.Radius.sheet),
        title = {
            Text(
                text = "Import Timing Profile",
                style = JadwalType.dialogTitle.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Paste a shared Jadwal timing profile link or import code below:",
                    style = JadwalType.body,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(Dimens.Space.md))
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 3,
                    textStyle = JadwalType.body12,
                    placeholder = {
                        Text(
                            text = "jadwal://profile?data=... or JADWAL_PROFILE:...",
                            style = JadwalType.body12,
                            color = colors.borderMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    shape = RoundedCornerShape(Dimens.Radius.input),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedContainerColor = colors.surfaceContainer,
                        unfocusedContainerColor = colors.surfaceContainer,
                        cursorColor = colors.action,
                        focusedBorderColor = colors.action,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedPlaceholderColor = colors.borderMuted,
                        unfocusedPlaceholderColor = colors.borderMuted,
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
                onClick = { onInspect(raw.trim()) },
                enabled = raw.isNotBlank(),
                shape = RoundedCornerShape(Dimens.Radius.input),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.action,
                    contentColor = colors.onAction,
                ),
            ) {
                Text(
                    text = "Inspect",
                    style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        },
    )
}

private fun looksLikeProfile(text: String): Boolean {
    val value = text.trim()
    return value.contains("jadwal://") ||
        value.contains("JADWAL_PROFILE:") ||
        value.contains("http") ||
        value.startsWith("{")
}
