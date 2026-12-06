package com.example.jadwal.ui.update

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.ui.components.FeedbackKind
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors
import com.example.jadwal.update.AppRelease
import com.example.jadwal.update.DeviceArch
import java.util.Locale

/**
 * Modal update surface: changelog, architecture-aware download, progress,
 * install hand-off and the unknown-sources permission gate (sketch §3.7).
 */
@Composable
fun UpdateDialog(
    release: AppRelease,
    container: AppContainer,
    onDismiss: () -> Unit,
    onMessage: (String, FeedbackKind) -> Unit,
) {
    val viewModel: UpdateViewModel = viewModel(
        key = "update-${release.tagName}",
        factory = UpdateViewModel.factory(release, container),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermission()
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                UpdateDialogEffect.Dismiss -> onDismiss()
                is UpdateDialogEffect.Message -> onMessage(effect.text, effect.kind)
            }
        }
    }

    Dialog(
        onDismissRequest = {
            viewModel.cancelIfDownloading()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        UpdateDialogContent(
            release = release,
            state = state,
            onDownload = viewModel::startDownload,
            onCancel = viewModel::cancelDownload,
            onBackground = viewModel::startBackgroundDownload,
            onInstall = viewModel::install,
            onEnableSettings = viewModel::openInstallSettings,
            onOpenRelease = { uriHandler.openUri(release.htmlUrl) },
            onDismiss = {
                viewModel.cancelIfDownloading()
                onDismiss()
            },
        )
    }
}

/** Dialog body without the [Dialog] window so Robolectric can render it directly. */
@Composable
internal fun UpdateDialogContent(
    release: AppRelease,
    state: UpdateDialogState,
    onDownload: (DeviceArch) -> Unit,
    onCancel: () -> Unit,
    onBackground: (DeviceArch) -> Unit,
    onInstall: () -> Unit,
    onEnableSettings: () -> Unit,
    onOpenRelease: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    Surface(
        modifier = Modifier
            .padding(horizontal = Dimens.Space.lg, vertical = Dimens.Space.xl)
            .widthIn(max = Dimens.Size.updateDialogMaxWidth)
            .fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.Radius.updateDialog),
        color = colors.surface,
        border = BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(
                    start = Dimens.Space.lg,
                    top = Dimens.Space.lg,
                    end = Dimens.Space.lg,
                    bottom = Dimens.Space.base,
                ),
        ) {
            UpdateHeader(release)
            Spacer(modifier = Modifier.height(Dimens.Space.base))
            ChangelogBox(release)
            Spacer(modifier = Modifier.height(Dimens.Space.mdPlus))
            AssuranceBox(state)
            Spacer(modifier = Modifier.height(Dimens.Space.base))

            if (!state.canInstall) {
                PermissionBanner(onEnableSettings)
                Spacer(modifier = Modifier.height(Dimens.Space.mdPlus))
            }

            state.error?.let { error ->
                ErrorBox(error)
                Spacer(modifier = Modifier.height(Dimens.Space.md))
            }

            when (state.phase) {
                UpdatePhase.Idle -> IdleActions(
                    release = release,
                    arch = state.arch,
                    onDownload = onDownload,
                    onOpenRelease = onOpenRelease,
                    onDismiss = onDismiss,
                )
                UpdatePhase.Downloading -> DownloadingActions(
                    state = state,
                    onBackground = onBackground,
                    onCancel = onCancel,
                )
                UpdatePhase.Downloaded -> DownloadedActions(
                    arch = state.activeArch,
                    isInstalling = state.isInstalling,
                    onInstall = onInstall,
                    onDownload = onDownload,
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun UpdateHeader(release: AppRelease) {
    val colors = MaterialTheme.jadwalColors
    Row {
        Box(
            modifier = Modifier
                .size(Dimens.Size.updateIconWell)
                .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.card)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdateAlt,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(Dimens.Icon.xxxl),
            )
        }
        Spacer(modifier = Modifier.width(Dimens.Space.mdPlus))
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.chip))
                    .padding(horizontal = Dimens.Space.sm, vertical = Dimens.Space.xxs),
            ) {
                Text(
                    text = "UPDATE AVAILABLE",
                    style = JadwalType.microCapsBadge,
                    color = colors.action,
                )
            }
            Spacer(modifier = Modifier.height(Dimens.Space.xs))
            Text(
                text = "Jadwal ${release.tagName}",
                style = JadwalType.dialogTitle,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(Dimens.Space.xxs))
            Text(
                text = release.releaseName.ifBlank { "A newer version is ready to install" },
                style = JadwalType.bodySmall,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun ChangelogBox(release: AppRelease) {
    val colors = MaterialTheme.jadwalColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = Dimens.Size.updateChangelogMaxHeight)
            .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.weekStrip))
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                RoundedCornerShape(Dimens.Radius.weekStrip),
            )
            .padding(Dimens.Space.mdPlus)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(Dimens.Icon.md),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
            Text(
                text = "WHAT'S NEW",
                style = JadwalType.caption.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                ),
                color = colors.textSecondary,
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.smPlus))
        release.changelogBullets.forEach { bullet ->
            Row(
                modifier = Modifier.padding(bottom = Dimens.Space.sm),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = Dimens.Space.xsPlus)
                        .size(Dimens.Size.tinyDot)
                        .background(colors.action, CircleShape),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.sm))
                Text(
                    text = bullet,
                    style = JadwalType.bodySmall,
                    color = colors.textPrimary,
                )
            }
        }
    }
}

@Composable
private fun AssuranceBox(state: UpdateDialogState) {
    val colors = MaterialTheme.jadwalColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                colors.surfaceContainer.copy(alpha = 0.5f),
                RoundedCornerShape(Dimens.Radius.input),
            )
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                RoundedCornerShape(Dimens.Radius.input),
            )
            .padding(horizontal = Dimens.Space.md, vertical = Dimens.Space.smPlus),
    ) {
        InfoLine(
            icon = Icons.Rounded.CheckCircle,
            text = "Detected ${state.arch.label} architecture for your device.",
            style = JadwalType.metaLarge.copy(fontWeight = FontWeight.Medium),
        )
        Spacer(modifier = Modifier.height(Dimens.Space.xsPlus))
        InfoLine(
            icon = Icons.Rounded.Security,
            text = "Safe update: All saved timetables, widgets, and settings will remain untouched.",
            style = JadwalType.meta,
        )
    }
}

@Composable
private fun InfoLine(icon: ImageVector, text: String, style: TextStyle) {
    val colors = MaterialTheme.jadwalColors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.action,
            modifier = Modifier.size(Dimens.Icon.md),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
        Text(text = text, style = style, color = colors.textSecondary)
    }
}

@Composable
private fun PermissionBanner(onEnableSettings: () -> Unit) {
    val colors = MaterialTheme.jadwalColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.card))
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.action.copy(alpha = 0.4f)),
                RoundedCornerShape(Dimens.Radius.card),
            )
            .padding(Dimens.Space.md),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Rounded.AdminPanelSettings,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(Dimens.Icon.lg),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Permission Required for Install",
                    style = JadwalType.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(Dimens.Space.xxs))
                Text(
                    text = "Android requires permission to install APK updates from within " +
                        "Jadwal. Tap below to enable \"Install unknown apps\" in Settings.",
                    style = JadwalType.metaLarge,
                    color = colors.textSecondary,
                )
            }
        }
        Spacer(modifier = Modifier.height(Dimens.Space.smPlus))
        OutlinedButton(
            onClick = onEnableSettings,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.Size.button),
            shape = RoundedCornerShape(Dimens.Radius.badge),
            border = BorderStroke(Dimens.Stroke.thin, colors.action),
            contentPadding = PaddingValues(
                horizontal = Dimens.Space.md,
                vertical = Dimens.Space.sm,
            ),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(Dimens.Icon.mdPlus),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.xs))
            Text(
                text = "Enable in Settings",
                style = JadwalType.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.action,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ErrorBox(error: String) {
    val colors = MaterialTheme.jadwalColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.input))
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                RoundedCornerShape(Dimens.Radius.input),
            )
            .padding(Dimens.Space.smPlus),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(Dimens.Icon.base),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.sm))
        Text(
            text = error,
            style = JadwalType.metaLarge,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun IdleActions(
    release: AppRelease,
    arch: DeviceArch,
    onDownload: (DeviceArch) -> Unit,
    onOpenRelease: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    val alternateArch = if (arch == DeviceArch.Arm64) DeviceArch.Arm32 else DeviceArch.Arm64
    val download = release.downloadUrlFor(arch)
    val alternate = release.downloadUrlFor(alternateArch)
    if (download != null) {
        PrimaryButton(
            label = "Download Update (${arch.label} APK)",
            icon = Icons.Rounded.Download,
            onClick = { onDownload(arch) },
        )
    } else {
        Text("No compatible APK in this release.", style = JadwalType.bodySmall)
    }
    if (download != null && alternate != null && alternate != download) {
        Spacer(modifier = Modifier.height(Dimens.Space.sm))
        OutlinedButton(
            onClick = { onDownload(alternateArch) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.Size.button),
            shape = RoundedCornerShape(Dimens.Radius.card),
            border = BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
            contentPadding = PaddingValues(
                horizontal = Dimens.Space.md,
                vertical = Dimens.Space.smPlus,
            ),
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(Dimens.Icon.basePlus),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.sm))
            Text(
                text = "Download alternate (${alternateArch.label} APK)",
                style = JadwalType.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
        }
    }
    Spacer(modifier = Modifier.height(Dimens.Space.xsPlus))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
    ) {
        TextButton(
            onClick = {
                onDismiss()
                onOpenRelease()
            },
            modifier = Modifier
                .weight(1f)
                .heightIn(min = Dimens.Size.button),
        ) {
            Text(
                text = "Release page",
                style = JadwalType.body12,
                color = colors.textSecondary,
                textDecoration = TextDecoration.Underline,
                textAlign = TextAlign.Center,
            )
        }
        TextButton(
            onClick = onDismiss,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = Dimens.Size.button),
        ) {
            Text(
                text = "Later",
                style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DownloadingActions(
    state: UpdateDialogState,
    onBackground: (DeviceArch) -> Unit,
    onCancel: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.weekStrip))
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                RoundedCornerShape(Dimens.Radius.weekStrip),
            )
            .padding(Dimens.Space.mdPlus),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state.progress > 0f) {
                CircularProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.size(Dimens.Icon.base),
                    strokeWidth = Dimens.Stroke.thick,
                    color = colors.action,
                    trackColor = colors.borderSubtle,
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.Icon.base),
                    strokeWidth = Dimens.Stroke.thick,
                    color = colors.action,
                )
            }
            Spacer(modifier = Modifier.width(Dimens.Space.smPlus))
            Text(
                text = "Downloading update (${state.activeArch.label.uppercase(Locale.US)})...",
                style = JadwalType.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (state.progress > 0f) {
                    "${(state.progress * 100).toInt()}%"
                } else {
                    "Connecting..."
                },
                style = JadwalType.monoMetric,
                color = colors.action,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.smPlus))
        val progressModifier = Modifier
            .fillMaxWidth()
            .height(Dimens.Size.progressHeight)
            .clip(RoundedCornerShape(Dimens.Radius.progressClip))
        if (state.progress > 0f) {
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = progressModifier,
                color = colors.action,
                trackColor = colors.borderSubtle,
            )
        } else {
            LinearProgressIndicator(
                modifier = progressModifier,
                color = colors.action,
                trackColor = colors.borderSubtle,
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.sm))
        Text(
            text = if (state.totalBytes > 0) {
                "${formatBytes(state.receivedBytes)} / ${formatBytes(state.totalBytes)}"
            } else {
                formatBytes(state.receivedBytes)
            },
            style = JadwalType.metaLarge,
            color = colors.textSecondary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = { onBackground(state.activeArch) },
                modifier = Modifier.heightIn(min = Dimens.Size.button),
            ) {
                Text(
                    text = "Background",
                    style = JadwalType.body12.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.action,
                )
            }
            Spacer(modifier = Modifier.width(Dimens.Space.sm))
            TextButton(
                onClick = onCancel,
                modifier = Modifier.heightIn(min = Dimens.Size.button),
            ) {
                Text(
                    text = "Cancel",
                    style = JadwalType.body12,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun DownloadedActions(
    arch: DeviceArch,
    isInstalling: Boolean,
    onInstall: () -> Unit,
    onDownload: (DeviceArch) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.weekStrip))
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                RoundedCornerShape(Dimens.Radius.weekStrip),
            )
            .padding(Dimens.Space.mdPlus),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(Dimens.Icon.xl),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.sm))
            Text(
                text = "Update downloaded and ready",
                style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.md))
        PrimaryButton(
            label = if (isInstalling) "Launching Installer..." else "Install Update Now",
            icon = Icons.Rounded.InstallMobile,
            onClick = onInstall,
            enabled = !isInstalling,
            showSpinner = isInstalling,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
        ) {
            TextButton(
                onClick = { onDownload(arch) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Dimens.Size.button),
            ) {
                Text(
                    text = "Re-download",
                    style = JadwalType.body12,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Dimens.Size.button),
            ) {
                Text(
                    text = "Done",
                    style = JadwalType.body12.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun PrimaryButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    showSpinner: Boolean = false,
) {
    val colors = MaterialTheme.jadwalColors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.Size.button),
        shape = RoundedCornerShape(Dimens.Radius.card),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.action,
            contentColor = colors.onAction,
            disabledContainerColor = colors.action.copy(alpha = 0.6f),
            disabledContentColor = colors.onAction,
        ),
        contentPadding = PaddingValues(
            horizontal = Dimens.Space.md,
            vertical = Dimens.Space.md,
        ),
    ) {
        if (showSpinner) {
            CircularProgressIndicator(
                modifier = Modifier.size(Dimens.Icon.base),
                strokeWidth = Dimens.Stroke.thick,
                color = colors.onAction,
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.onAction,
                modifier = Modifier.size(Dimens.Icon.lgPlus),
            )
        }
        Spacer(modifier = Modifier.width(Dimens.Space.sm))
        Text(
            text = label,
            style = JadwalType.label14.copy(fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center,
        )
    }
}

/** Matches the source: no decimals under 1 KB, one decimal for KB and MB. */
internal fun formatBytes(bytes: Long): String = when {
    bytes <= 0 -> "0 B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}
