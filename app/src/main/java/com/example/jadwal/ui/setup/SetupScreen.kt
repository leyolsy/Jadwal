package com.example.jadwal.ui.setup

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.CopyAll
import androidx.compose.material.icons.rounded.CropRotate
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimetableJson
import com.example.jadwal.domain.ValidationResult
import com.example.jadwal.domain.TimetableValidator
import com.example.jadwal.notifications.AppPermissions
import com.example.jadwal.ui.components.AppFeedbackHost
import com.example.jadwal.ui.components.StatCell
import com.example.jadwal.ui.components.rememberAppFeedback
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.Primitives
import com.example.jadwal.ui.theme.jadwalColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** All screen callbacks in one value so the previews stay readable. */
data class SetupActions(
    val onStartPhoto: () -> Unit = {},
    val onTrySample: () -> Unit = {},
    val onManual: () -> Unit = {},
    val onGuide: () -> Unit = {},
    val onToggleStepOne: () -> Unit = {},
    val onContinue: () -> Unit = {},
    val onDoneStepOne: () -> Unit = {},
    val onCopyPrompt: () -> Unit = {},
    val onAssistant: (String) -> Unit = {},
    val onUpload: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onRawChanged: (String) -> Unit = {},
    val onToggleEditor: () -> Unit = {},
    val onClear: () -> Unit = {},
    val onDismissError: () -> Unit = {},
    val onRequestNotifications: () -> Unit = {},
    val onRequestAlarms: () -> Unit = {},
    val onOpenHome: () -> Unit = {},
)

@Composable
fun SetupRoute(
    container: AppContainer,
    onOpenHome: () -> Unit,
) {
    val viewModel: SetupViewModel = viewModel(factory = SetupViewModel.factory(container))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val feedback = rememberAppFeedback()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var lastClipboard by remember { mutableStateOf<String?>(null) }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshPermissions(
            AppPermissions.notificationsEnabled(context),
            AppPermissions.exactAlarmsEnabled(context),
        )
        if (container.timetableRepository.timetable.value != null) {
            container.appScope.launch {
                runCatching { container.scheduler.reconcile() }
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    ImageAlignment.sampledPhoto { context.contentResolver.openInputStream(uri) }
                }.getOrNull()
            }
            if (bytes == null || bytes.isEmpty()) {
                feedback.showError("Could not read the selected image.")
            } else {
                photoBytes = bytes
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                readText(context, uri)
            }
            if (text == null) {
                feedback.showError("Could not read the selected file.")
                return@launch
            }
            when (val result = TimetableValidator.validate(text)) {
                is ValidationResult.Success -> viewModel.loadImported(
                    result.timetable,
                    raw = text,
                    message = "Timetable loaded from file!",
                )
                is ValidationResult.Failure -> viewModel.showError(result.message)
            }
        }
    }

    LaunchedEffect(Unit) {
        val packages = mapOf(
            "Gemini" to "com.google.android.apps.bard",
            "ChatGPT" to "com.openai.chatgpt",
            "Claude" to "com.anthropic.claude",
        )
        val installed = packages.filterValues { packageName ->
            context.packageManager.getLaunchIntentForPackage(packageName) != null
        }.keys
        viewModel.setInstalledAssistants(installed)
    }

    androidx.lifecycle.compose.LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissions(
            AppPermissions.notificationsEnabled(context),
            AppPermissions.exactAlarmsEnabled(context),
        )
        if (container.timetableRepository.timetable.value != null) {
            container.appScope.launch {
                runCatching { container.scheduler.reconcile() }
            }
        }
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        val text = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.text?.takeIf(com.example.jadwal.domain.ImportLimits::accepts)?.toString()?.trim()
        if (!text.isNullOrEmpty() && text != TIMETABLE_PROMPT && com.example.jadwal.domain.ImportLimits.accepts(text) && text != lastClipboard) {
            lastClipboard = text
            when (val result = TimetableValidator.validate(text)) {
                is ValidationResult.Success -> viewModel.loadImported(
                    result.timetable,
                    raw = text,
                    message = "Timetable detected from your clipboard!",
                )
                is ValidationResult.Failure -> Unit
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                SetupEffect.Imported -> {
                    viewModel.refreshPermissions(
                        AppPermissions.notificationsEnabled(context),
                        AppPermissions.exactAlarmsEnabled(context),
                    )
                    if (
                        AppPermissions.notificationsEnabled(context) &&
                        AppPermissions.exactAlarmsEnabled(context)
                    ) {
                        onOpenHome()
                    } else {
                        viewModel.showStepThree()
                    }
                }
                is SetupEffect.Message -> feedback.show(effect.text, effect.kind)
            }
        }
    }

    val actions = SetupActions(
        onStartPhoto = {
            viewModel.leaveWelcome()
            imagePicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        onTrySample = {
            viewModel.leaveWelcome()
            viewModel.loadSample()
        },
        onManual = viewModel::leaveWelcome,
        onGuide = viewModel::showWelcome,
        onToggleStepOne = { viewModel.setStepOneExpanded(true) },
        onContinue = viewModel::completeStepOne,
        onDoneStepOne = { viewModel.setStepOneExpanded(false) },
        onCopyPrompt = {
            copyPrompt(context)
            viewModel.markPromptCopied()
            feedback.showSuccess("Prompt copied to clipboard")
        },
        onAssistant = { name ->
            copyPrompt(context)
            viewModel.markAssistantLaunched(name)
            val launched = launchAssistant(context, name)
            feedback.showSuccess(
                if (launched) "Prompt copied! Opening $name…" else "Prompt copied to clipboard",
            )
        },
        onUpload = {
            filePicker.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
        },
        onImport = viewModel::import,
        onRawChanged = viewModel::onRawChanged,
        onToggleEditor = viewModel::toggleManualEditor,
        onClear = viewModel::clearImported,
        onDismissError = viewModel::dismissError,
        onRequestNotifications = {
            val permission = android.Manifest.permission.POST_NOTIFICATIONS
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermission.launch(permission)
            } else {
                AppPermissions.openNotificationSettings(context)
            }
        },
        onRequestAlarms = {
            AppPermissions.requestExactAlarms(context)
            viewModel.refreshPermissions(
                AppPermissions.notificationsEnabled(context),
                AppPermissions.exactAlarmsEnabled(context),
            )
        },
        onOpenHome = onOpenHome,
    )

    SetupContent(state = state, actions = actions)

    photoBytes?.let { bytes ->
        PhotoAlignmentSheet(
            imageBytes = bytes,
            installedAssistants = state.installedAssistants,
            onDismiss = { photoBytes = null },
            onError = { feedback.showError("Could not share this image. Try another app or select the photo again.") },
            onShare = { name, packageName, sharedBytes ->
                container.shareService.shareImage(
                    fileName = "timetable_${System.currentTimeMillis()}.jpg",
                    bytes = sharedBytes,
                    title = "Share Timetable to $name",
                    text = TIMETABLE_PROMPT,
                    targetPackage = packageName,
                )
            },
            onShared = { name ->
                photoBytes = null
                viewModel.markAssistantLaunched(name)
                feedback.showSuccess(
                    "Prompt copied! Photo shared to $name. Paste the JSON response " +
                        "when you return.",
                )
            },
        )
    }

    AppFeedbackHost(state = feedback, modifier = Modifier.fillMaxSize())
}

@Composable
fun SetupContent(
    state: SetupUiState,
    actions: SetupActions,
) {
    val colors = MaterialTheme.jadwalColors
    Surface(modifier = Modifier.fillMaxSize(), color = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(
                    horizontal = Dimens.Space.base,
                    vertical = Dimens.Space.lg,
                ),
        ) {
            if (state.step == SetupStep.Welcome) {
                SetupWelcome(actions)
            } else {
                BrandHeader(onGuide = actions.onGuide, showGuide = state.step != SetupStep.Three)
                Spacer(modifier = Modifier.height(Dimens.Space.xl))
                StepProgress(current = state.step)
                Spacer(modifier = Modifier.height(Dimens.Space.lg))
                if (state.step == SetupStep.Three) {
                    CompletedSummary()
                    Spacer(modifier = Modifier.height(Dimens.Space.md))
                    PermissionStep(
                        notificationsEnabled = state.notificationsEnabled,
                        alarmsEnabled = state.alarmsEnabled,
                        onRequestNotifications = actions.onRequestNotifications,
                        onRequestAlarms = actions.onRequestAlarms,
                        onOpenHome = actions.onOpenHome,
                    )
                } else {
                    if (state.step == SetupStep.Two && !state.stepOneExpanded) {
                        CollapsedStepOne(state, actions)
                    } else {
                        StepOne(state, actions)
                    }
                    if (state.step == SetupStep.Two) {
                        Spacer(modifier = Modifier.height(Dimens.Space.md))
                        StepTwo(state, actions)
                    }
                }
            }
        }
    }
}

@Composable
private fun BrandHeader(onGuide: () -> Unit, showGuide: Boolean) {
    val colors = MaterialTheme.jadwalColors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(Dimens.Size.brandHeader)
                .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.card)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(Dimens.Size.brandGlyph),
            )
        }
        Spacer(modifier = Modifier.width(Dimens.Space.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Jadwal",
                style = JadwalType.editorialTitle.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Offline timetable tracker",
                style = JadwalType.body,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showGuide) {
            TextButton(onClick = onGuide) {
                Icon(
                    imageVector = Icons.Rounded.HelpOutline,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(Dimens.Icon.mdPlus),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.xxs))
                Text(
                    text = "Guide",
                    style = JadwalType.body12,
                    color = colors.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun SetupWelcome(actions: SetupActions) {
    val colors = MaterialTheme.jadwalColors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(Dimens.Size.brandWelcome)
                    .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.weekStrip))
                    .border(
                        BorderStroke(Dimens.Stroke.thin, colors.action.copy(alpha = 0.25f)),
                        RoundedCornerShape(Dimens.Radius.weekStrip),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = colors.action,
                    modifier = Modifier.size(Dimens.Size.brandGlyphLarge),
                )
            }
            Spacer(modifier = Modifier.width(Dimens.Space.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Jadwal",
                    style = JadwalType.display24.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Offline timetable tracker",
                    style = JadwalType.body,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.height(Dimens.Space.lg))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.sheet))
                .border(
                    BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                    RoundedCornerShape(Dimens.Radius.sheet),
                )
                .padding(Dimens.Space.base),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(Dimens.Size.iconWell32)
                        .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.badge)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = colors.action,
                        modifier = Modifier.size(Dimens.Icon.lg),
                    )
                }
                Spacer(modifier = Modifier.width(Dimens.Space.smPlus))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "How Jadwal Works",
                        style = JadwalType.cardTitle.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Three simple steps to offline bell alerts",
                        style = JadwalType.body12,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.height(Dimens.Space.base))
            GuideStep(
                number = "1",
                icon = Icons.Rounded.CameraAlt,
                title = "Snap your paper schedule",
                description = "Pick or photograph your printed class timetable.",
            )
            GuideDivider()
            GuideStep(
                number = "2",
                icon = Icons.Rounded.AutoAwesome,
                title = "Your AI helper reads it",
                description = "Gemini or ChatGPT turns the picture into classes in seconds.",
            )
            GuideDivider()
            GuideStep(
                number = "3",
                icon = Icons.Rounded.NotificationsActive,
                title = "Get offline bell alerts",
                description = "Never miss a class with exact on-time bell reminders.",
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.md))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    colors.surfaceContainer.copy(alpha = 0.6f),
                    RoundedCornerShape(Dimens.Radius.input),
                )
                .border(
                    BorderStroke(
                        Dimens.Stroke.hairline,
                        colors.borderSubtle.copy(alpha = 0.5f),
                    ),
                    RoundedCornerShape(Dimens.Radius.input),
                )
                .padding(horizontal = Dimens.Space.smPlus, vertical = Dimens.Space.sm),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
        ) {
            TrustPill(Icons.Rounded.CloudOff, "100% Offline", Modifier.weight(1f))
            TrustPill(Icons.Rounded.Bolt, "Instant alerts", Modifier.weight(1f))
            TrustPill(Icons.Rounded.Shield, "No sign-up", Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(Dimens.Space.lg))
        Button(
            onClick = actions.onStartPhoto,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.Size.buttonPrimary),
            shape = RoundedCornerShape(Dimens.Radius.card),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.action,
                contentColor = colors.onAction,
            ),
        ) {
            Icon(
                imageVector = Icons.Rounded.AddAPhoto,
                contentDescription = null,
                modifier = Modifier.size(Dimens.Icon.lgPlus),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.sm))
            Text(
                text = "Start with Schedule Photo",
                style = JadwalType.action145.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.sm))
        OutlinedButton(
            onClick = actions.onTrySample,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.Size.button),
            shape = RoundedCornerShape(Dimens.Radius.card),
            border = BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = colors.surfaceContainer,
                contentColor = colors.textPrimary,
            ),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayCircle,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(Dimens.Icon.lgPlus),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.sm))
            Text(
                text = "Try Demo Schedule",
                style = JadwalType.label14.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.sm))
        TextButton(
            onClick = actions.onManual,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Icon(
                imageVector = Icons.Rounded.Coffee,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(Dimens.Icon.mdPlus),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.xs))
            Text(
                text = "Step-by-step setup or manual import →",
                style = JadwalType.body12.copy(fontWeight = FontWeight.Medium),
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun GuideStep(
    number: String,
    icon: ImageVector,
    title: String,
    description: String,
) {
    val colors = MaterialTheme.jadwalColors
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .size(Dimens.Size.iconWell32)
                .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.badge)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(Dimens.Icon.lg),
            )
        }
        Spacer(modifier = Modifier.width(Dimens.Space.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = JadwalType.body135.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(Dimens.Space.xxs))
            Text(
                text = description,
                style = JadwalType.body12,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun GuideDivider() {
    val colors = MaterialTheme.jadwalColors
    Box(
        modifier = Modifier
            .padding(start = Dimens.Space.mdPlus, top = Dimens.Space.xs, bottom = Dimens.Space.xs)
            .width(Dimens.Stroke.thick)
            .height(Dimens.Space.mdPlus)
            .background(colors.borderSubtle),
    )
}

@Composable
private fun TrustPill(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.jadwalColors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.action,
            modifier = Modifier.size(Dimens.Icon.md),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.xs))
        Text(
            text = text,
            style = JadwalType.caption,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StepProgress(current: SetupStep) {
    val colors = MaterialTheme.jadwalColors
    val index = when (current) {
        SetupStep.Three -> 3
        SetupStep.Two -> 2
        else -> 1
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { step ->
            ProgressCircle(step + 1, reached = index >= step + 1, active = index == step + 1)
            if (step < 2) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = Dimens.Space.xsPlus)
                        .height(Dimens.Stroke.thick)
                        .background(
                            if (index >= step + 2) colors.action else colors.borderSubtle,
                        ),
                )
            }
        }
        Spacer(modifier = Modifier.width(Dimens.Space.sm))
        Text(
            text = "Step $index of 3",
            style = JadwalType.body12.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ProgressCircle(number: Int, reached: Boolean, active: Boolean) {
    val colors = MaterialTheme.jadwalColors
    Box(
        modifier = Modifier
            .size(Dimens.Size.progressCircle)
            .background(
                if (reached) colors.action else colors.surfaceContainerHighest,
                CircleShape,
            )
            .then(
                if (active) {
                    Modifier.border(Dimens.Stroke.thick, colors.surface, CircleShape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = number.toString(),
            style = JadwalType.pill.copy(fontWeight = FontWeight.Bold),
            color = if (reached) colors.onAction else colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun CompletedSummary() {
    val colors = MaterialTheme.jadwalColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.weekStrip))
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                RoundedCornerShape(Dimens.Radius.weekStrip),
            )
            .padding(Dimens.Space.base),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(Dimens.Size.iconWell36)
                .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.input)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(Dimens.Icon.xxl),
            )
        }
        Spacer(modifier = Modifier.width(Dimens.Space.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Schedule Validated",
                style = JadwalType.label14.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Timetable saved offline and ready to use.",
                style = JadwalType.body12,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SetupSteps(
    state: SetupUiState,
    actions: SetupActions = SetupActions(),
) {
    val colors = MaterialTheme.jadwalColors
    Column(modifier = Modifier.fillMaxWidth()) {
        BrandHeader(onGuide = actions.onGuide, showGuide = state.step != SetupStep.Three)
        Spacer(modifier = Modifier.height(Dimens.Space.xl))
        StepProgress(current = state.step)
        Spacer(modifier = Modifier.height(Dimens.Space.lg))
        when (state.step) {
            SetupStep.Three -> {
                CompletedSummary()
                Spacer(modifier = Modifier.height(Dimens.Space.md))
                PermissionStep(
                    notificationsEnabled = state.notificationsEnabled,
                    alarmsEnabled = state.alarmsEnabled,
                    onRequestNotifications = actions.onRequestNotifications,
                    onRequestAlarms = actions.onRequestAlarms,
                    onOpenHome = actions.onOpenHome,
                )
            }
            SetupStep.One, SetupStep.Welcome -> StepOne(state, actions)
            SetupStep.Two -> {
                if (state.stepOneExpanded) StepOne(state, actions) else CollapsedStepOne(state, actions)
                Spacer(modifier = Modifier.height(Dimens.Space.md))
                StepTwo(state, actions)
            }
        }
    }
}

@Composable
private fun StepOne(state: SetupUiState, actions: SetupActions) {
    StepCard(
        stepNumber = "1",
        title = "Choose Assistant",
        body = "Align a timetable photo to share directly, or tap an assistant to " +
            "copy the prompt.",
        complete = state.stepOneComplete,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.jadwalColors.actionSubtle,
                        RoundedCornerShape(Dimens.Radius.weekStrip),
                    )
                    .border(
                        BorderStroke(
                            Dimens.Stroke.thin,
                            MaterialTheme.jadwalColors.action.copy(alpha = 0.25f),
                        ),
                        RoundedCornerShape(Dimens.Radius.weekStrip),
                    )
                    .padding(Dimens.Space.md),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(Dimens.Size.iconWell36)
                            .background(
                                MaterialTheme.jadwalColors.action,
                                RoundedCornerShape(Dimens.Radius.input),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CropRotate,
                            contentDescription = null,
                            tint = MaterialTheme.jadwalColors.onAction,
                            modifier = Modifier.size(Dimens.Icon.xl),
                        )
                    }
                    Spacer(modifier = Modifier.width(Dimens.Space.sm))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Have a timetable photo?",
                            style = JadwalType.action145.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.jadwalColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Align edges, rotate upright & share directly to AI",
                            style = JadwalType.body12,
                            color = MaterialTheme.jadwalColors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(Dimens.Space.md))
                Button(
                    onClick = actions.onStartPhoto,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.Size.button),
                    shape = RoundedCornerShape(Dimens.Radius.input),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.jadwalColors.action,
                        contentColor = MaterialTheme.jadwalColors.onAction,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.Icon.lg),
                    )
                    Spacer(modifier = Modifier.width(Dimens.Space.sm))
                    Text(
                        text = "Pick & Align Timetable Photo",
                        style = JadwalType.body135.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.height(Dimens.Space.sm))
            Row(modifier = Modifier.fillMaxWidth()) {
                QuickActionTile(
                    title = "Upload File",
                    subtitle = ".jadwal or .json",
                    icon = Icons.Rounded.UploadFile,
                    onClick = actions.onUpload,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.sm))
                QuickActionTile(
                    title = "Try Sample",
                    subtitle = "Demo schedule",
                    icon = Icons.Rounded.PlayCircle,
                    onClick = actions.onTrySample,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(Dimens.Space.md))
            Text(
                text = "OR LAUNCH ASSISTANT MANUALLY",
                style = JadwalType.meta.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.jadwalColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(Dimens.Space.sm))
            Row(modifier = Modifier.fillMaxWidth()) {
                AssistantChip(
                    name = "Gemini",
                    icon = Icons.Rounded.AutoAwesome,
                    color = Primitives.brandGemini,
                    installed = "Gemini" in state.installedAssistants,
                    onClick = { actions.onAssistant("Gemini") },
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.sm))
                AssistantChip(
                    name = "ChatGPT",
                    icon = Icons.Rounded.Chat,
                    color = Primitives.brandChatGpt,
                    installed = "ChatGPT" in state.installedAssistants,
                    onClick = { actions.onAssistant("ChatGPT") },
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.sm))
                AssistantChip(
                    name = "Claude",
                    icon = Icons.Rounded.SmartToy,
                    color = Primitives.brandClaude,
                    installed = "Claude" in state.installedAssistants,
                    onClick = { actions.onAssistant("Claude") },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(Dimens.Space.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = actions.onCopyPrompt) {
                    Icon(
                        imageVector = if (state.promptCopied) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.CopyAll
                        },
                        contentDescription = null,
                        tint = if (state.promptCopied) {
                            MaterialTheme.jadwalColors.action
                        } else {
                            MaterialTheme.jadwalColors.textSecondary
                        },
                        modifier = Modifier.size(Dimens.Icon.mdPlus),
                    )
                    Spacer(modifier = Modifier.width(Dimens.Space.xs))
                    Text(
                        text = if (state.promptCopied) "Copied" else "Copy prompt",
                        style = JadwalType.body12,
                        color = if (state.promptCopied) {
                            MaterialTheme.jadwalColors.action
                        } else {
                            MaterialTheme.jadwalColors.textSecondary
                        },
                        maxLines = 1,
                    )
                }
                TextButton(
                    onClick = if (state.step == SetupStep.One) {
                        actions.onContinue
                    } else {
                        actions.onDoneStepOne
                    },
                ) {
                    Icon(
                        imageVector = if (state.step == SetupStep.One) {
                            Icons.Rounded.KeyboardArrowDown
                        } else {
                            Icons.Rounded.KeyboardArrowUp
                        },
                        contentDescription = null,
                        tint = MaterialTheme.jadwalColors.action,
                        modifier = Modifier.size(Dimens.Icon.base),
                    )
                    Spacer(modifier = Modifier.width(Dimens.Space.xs))
                    Text(
                        text = if (state.step == SetupStep.One) "Continue →" else "Done",
                        style = JadwalType.body12.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.jadwalColors.action,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    Row(
        modifier = modifier
            .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.card))
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                RoundedCornerShape(Dimens.Radius.card),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "$title, $subtitle" }
            .padding(Dimens.Space.smPlus),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(Dimens.Size.iconWell32)
                .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.badge)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(Dimens.Icon.basePlus),
            )
        }
        Spacer(modifier = Modifier.width(Dimens.Space.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = JadwalType.body12.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = JadwalType.caption,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AssistantChip(
    name: String,
    icon: ImageVector,
    color: Color,
    installed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    Column(
        modifier = modifier
            .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.card))
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                RoundedCornerShape(Dimens.Radius.card),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "$name (${if (installed) "App" else "Web"})" }
            .padding(vertical = Dimens.Space.md, horizontal = Dimens.Space.xsPlus),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(Dimens.Size.iconWell36)
                .background(colors.surface, RoundedCornerShape(Dimens.Radius.input))
                .border(
                    BorderStroke(
                        Dimens.Stroke.hairline,
                        colors.borderSubtle.copy(alpha = 0.6f),
                    ),
                    RoundedCornerShape(Dimens.Radius.input),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(Dimens.Icon.xxl),
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.sm))
        Text(
            text = name,
            style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.xs))
        Text(
            text = if (installed) "App" else "Web",
            style = JadwalType.micro.copy(fontWeight = FontWeight.Bold),
            color = if (installed) colors.action else colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun CollapsedStepOne(state: SetupUiState, actions: SetupActions) {
    val colors = MaterialTheme.jadwalColors
    val subtitle = when {
        state.launchedAssistant != null -> "Prompt shared with ${state.launchedAssistant}"
        state.parsed != null -> "Schedule loaded for ${state.parsed.teacher}"
        state.stepOneComplete -> "Prompt copied to clipboard"
        else -> "Assistant & photo step complete"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.weekStrip))
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                RoundedCornerShape(Dimens.Radius.weekStrip),
            )
            .clickable(role = Role.Button, onClick = actions.onToggleStepOne)
            .semantics {
                contentDescription = "Step 1: Choose Assistant, Completed. " +
                    "Tap to change assistant."
            }
            .padding(horizontal = Dimens.Space.base, vertical = Dimens.Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(Dimens.Size.collapsedIcon)
                .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.badge)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = colors.action,
                modifier = Modifier.size(Dimens.Icon.lg),
            )
        }
        Spacer(modifier = Modifier.width(Dimens.Space.md))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Step 1: Assistant & Photo",
                    style = JadwalType.body135.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
                Text(
                    text = "DONE",
                    style = JadwalType.microCapsBadge,
                    color = colors.action,
                    maxLines = 1,
                    modifier = Modifier
                        .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.handle))
                        .padding(
                            horizontal = Dimens.Size.collapseBadgePadH,
                            vertical = Dimens.Size.collapseBadgePadV,
                        ),
                )
            }
            Text(
                text = subtitle,
                style = JadwalType.body12,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(onClick = actions.onToggleStepOne) {
            Text(
                text = "Change",
                style = JadwalType.body12.copy(fontWeight = FontWeight.SemiBold),
                color = colors.action,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StepTwo(state: SetupUiState, actions: SetupActions) {
    val colors = MaterialTheme.jadwalColors
    StepCard(
        stepNumber = "2",
        title = "Review & Import",
        body = if (state.parsed != null) {
            "Timetable verified! Review the schedule details below and tap Import."
        } else {
            "Copy the assistant's reply and reopen Jadwal — we'll automatically grab " +
                "it from your clipboard."
        },
        complete = false,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (state.parsed != null) {
                ParsedPreview(state.parsed)
                Spacer(modifier = Modifier.height(Dimens.Space.md))
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            colors.surfaceContainer,
                            RoundedCornerShape(Dimens.Radius.card),
                        )
                        .border(
                            BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                            RoundedCornerShape(Dimens.Radius.card),
                        )
                        .padding(Dimens.Space.base),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(Dimens.Size.statusDot)
                                .background(colors.action, CircleShape),
                        )
                        Spacer(modifier = Modifier.width(Dimens.Space.sm))
                        Text(
                            text = "Waiting for timetable data…",
                            style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.height(Dimens.Space.xs))
                    Text(
                        text = "Copy the response from your AI and reopen Jadwal — your " +
                            "timetable will be detected automatically.",
                        style = JadwalType.body12,
                        color = colors.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(Dimens.Space.md))
            }

            state.error?.let { message ->
                ErrorBox(message, actions.onDismissError)
                Spacer(modifier = Modifier.height(Dimens.Space.md))
            }

            Button(
                onClick = actions.onImport,
                enabled = !state.processing && (state.parsed != null || state.rawText.isNotBlank()),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.Size.button),
                shape = RoundedCornerShape(Dimens.Radius.input),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.action,
                    contentColor = colors.onAction,
                    disabledContainerColor = colors.surfaceContainerHighest,
                    disabledContentColor = colors.borderMuted,
                ),
            ) {
                if (state.processing) {
                    CircularProgressIndicator(
                        strokeWidth = Dimens.Stroke.thick,
                        color = colors.onAction,
                        modifier = Modifier.size(Dimens.Icon.lg),
                    )
                    Spacer(modifier = Modifier.width(Dimens.Space.sm))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.Icon.lg),
                    )
                    Spacer(modifier = Modifier.width(Dimens.Space.sm))
                }
                Text(
                    text = when {
                        state.processing -> "Importing…"
                        state.parsed != null -> "Import This Schedule"
                        else -> "Import Timetable"
                    },
                    style = JadwalType.label14.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(Dimens.Space.sm))
            TextButton(
                onClick = actions.onToggleEditor,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Icon(
                    imageVector = if (state.showManualEditor) {
                        Icons.Rounded.KeyboardArrowUp
                    } else {
                        Icons.Rounded.Code
                    },
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(Dimens.Icon.base),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.xs))
                Text(
                    text = if (state.showManualEditor) {
                        "Hide raw text input"
                    } else {
                        "Paste raw text or upload file"
                    },
                    style = JadwalType.body12,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state.showManualEditor) {
                Spacer(modifier = Modifier.height(Dimens.Space.sm))
                OutlinedTextField(
                    value = state.rawText,
                    onValueChange = actions.onRawChanged,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.processing,
                    minLines = 3,
                    maxLines = 6,
                    textStyle = JadwalType.body12,
                    placeholder = {
                        Text(
                            text = "Paste timetable JSON here…",
                            style = JadwalType.body12,
                            color = colors.textSecondary,
                        )
                    },
                    shape = RoundedCornerShape(Dimens.Radius.input),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.action,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedContainerColor = colors.surfaceContainer,
                        unfocusedContainerColor = colors.surfaceContainer,
                        cursorColor = colors.action,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                    ),
                )
                Spacer(modifier = Modifier.height(Dimens.Space.xs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = actions.onUpload, enabled = !state.processing) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = null,
                            tint = colors.action,
                            modifier = Modifier.size(Dimens.Icon.base),
                        )
                        Spacer(modifier = Modifier.width(Dimens.Space.xs))
                        Text(
                            text = "Upload .jadwal / .json",
                            style = JadwalType.body12.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.action,
                            maxLines = 1,
                        )
                    }
                    if (state.parsed != null) {
                        TextButton(onClick = actions.onClear) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = colors.danger,
                                modifier = Modifier.size(Dimens.Icon.base),
                            )
                            Spacer(modifier = Modifier.width(Dimens.Space.xs))
                            Text(
                                text = "Clear",
                                style = JadwalType.body12,
                                color = colors.danger,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParsedPreview(timetable: Timetable) {
    val colors = MaterialTheme.jadwalColors
    val activeDays = DayKey.entries.filter { timetable.periods(it).isNotEmpty() }
    val total = DayKey.entries.sumOf { timetable.periods(it).size }
    val firstStart = activeDays.firstOrNull()?.let { timetable.periods(it).firstOrNull()?.start }
    val lastEnd = activeDays.lastOrNull()?.let { timetable.periods(it).lastOrNull()?.end }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.card))
            .border(
                BorderStroke(Dimens.Stroke.medium, colors.action.copy(alpha = 0.35f)),
                RoundedCornerShape(Dimens.Radius.card),
            )
            .padding(Dimens.Space.base),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(Dimens.Size.iconWell36)
                    .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.badge)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.School,
                    contentDescription = null,
                    tint = colors.action,
                    modifier = Modifier.size(Dimens.Icon.xl),
                )
            }
            Spacer(modifier = Modifier.width(Dimens.Space.md))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = timetable.teacher,
                        style = JadwalType.cardTitle.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(Dimens.Space.sm))
                    Text(
                        text = "VERIFIED",
                        style = JadwalType.micro.copy(fontWeight = FontWeight.Bold),
                        color = colors.action,
                        maxLines = 1,
                        modifier = Modifier
                            .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.handle))
                            .padding(
                                horizontal = Dimens.Size.classroomChipPadH,
                                vertical = Dimens.Size.collapseBadgePadV,
                            ),
                    )
                }
                Text(
                    text = "Ready to import offline",
                    style = JadwalType.body12,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.height(Dimens.Space.md))
        Row(modifier = Modifier.fillMaxWidth()) {
            StatCell(
                label = "Classes",
                value = "$total periods",
            )
            Spacer(modifier = Modifier.width(Dimens.Space.sm))
            StatCell(
                label = "Days",
                value = "${activeDays.size} (${activeDays.joinToString(", ") { it.label.take(3) }})",
                maxLines = 2,
            )
        }
        if (firstStart != null && lastEnd != null) {
            Spacer(modifier = Modifier.height(Dimens.Space.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(Dimens.Icon.md),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
                Text(
                    text = "Daily span: ${firstStart.format()} – ${lastEnd.format()}",
                    style = JadwalType.body12,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ErrorBox(message: String, onDismiss: () -> Unit) {
    val colors = MaterialTheme.jadwalColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = LiveRegionMode.Assertive
                contentDescription = message
            }
            .background(colors.dangerSubtle, RoundedCornerShape(Dimens.Radius.input))
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.danger.copy(alpha = 0.4f)),
                RoundedCornerShape(Dimens.Radius.input),
            )
            .padding(Dimens.Space.base),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = colors.danger,
            modifier = Modifier.size(Dimens.Icon.xl),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.smPlus))
        Text(
            text = message,
            style = JadwalType.body,
            color = colors.danger,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.sm))
        TextButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss error",
                tint = colors.danger,
                modifier = Modifier.size(Dimens.Icon.lg),
            )
        }
    }
}

@Composable
private fun PermissionStep(
    notificationsEnabled: Boolean,
    alarmsEnabled: Boolean,
    onRequestNotifications: () -> Unit,
    onRequestAlarms: () -> Unit,
    onOpenHome: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    StepCard(
        stepNumber = "3",
        title = "Class Reminders",
        body = "Jadwal alerts you before each period starts. Works completely offline " +
            "without draining battery.",
        complete = false,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            PermissionButton(
                label = if (notificationsEnabled) {
                    "Notifications enabled"
                } else {
                    "Enable Notifications"
                },
                icon = if (notificationsEnabled) {
                    Icons.Rounded.CheckCircle
                } else {
                    Icons.Rounded.Notifications
                },
                enabled = !notificationsEnabled,
                onClick = onRequestNotifications,
            )
            Spacer(modifier = Modifier.height(Dimens.Space.sm))
            PermissionButton(
                label = if (alarmsEnabled) "Exact alarms enabled" else "Enable Alarms",
                icon = if (alarmsEnabled) Icons.Rounded.CheckCircle else Icons.Rounded.Alarm,
                enabled = !alarmsEnabled,
                onClick = onRequestAlarms,
            )
            Spacer(modifier = Modifier.height(Dimens.Space.md))
            TextButton(
                onClick = onOpenHome,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(
                    text = "Start using Jadwal →",
                    style = JadwalType.label14.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.action,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PermissionButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.Size.button),
        shape = RoundedCornerShape(Dimens.Radius.input),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.action,
            contentColor = colors.onAction,
            disabledContainerColor = colors.surfaceContainerHighest,
            disabledContentColor = colors.textSecondary,
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(Dimens.Icon.lg),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.sm))
        Text(
            text = label,
            style = JadwalType.label14.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StepCard(
    stepNumber: String,
    title: String,
    body: String,
    complete: Boolean,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.sheet))
            .border(
                BorderStroke(
                    Dimens.Stroke.thin,
                    if (complete) colors.action.copy(alpha = 0.35f) else colors.borderSubtle,
                ),
                RoundedCornerShape(Dimens.Radius.sheet),
            )
            .padding(Dimens.Space.base),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(Dimens.Size.stepChip)
                    .background(colors.action, RoundedCornerShape(Dimens.Radius.badge)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stepNumber,
                    style = JadwalType.body.copy(fontWeight = FontWeight.Bold),
                    color = colors.onAction,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(Dimens.Space.smPlus))
            Text(
                text = title,
                style = JadwalType.cardTitle.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.sm))
        Text(
            text = body,
            style = JadwalType.body,
            color = colors.textSecondary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.base))
        content()
    }
}

private fun copyPrompt(context: Context) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Jadwal prompt", TIMETABLE_PROMPT))
}

private fun launchAssistant(context: Context, name: String): Boolean {
    val packageName = when (name) {
        "Gemini" -> "com.google.android.apps.bard"
        "ChatGPT" -> "com.openai.chatgpt"
        "Claude" -> "com.anthropic.claude"
        else -> null
    }
    val url = when (name) {
        "Gemini" -> "https://gemini.google.com/"
        "ChatGPT" -> "https://chatgpt.com/"
        "Claude" -> "https://claude.ai/"
        else -> return false
    }
    val appIntent = packageName?.let { context.packageManager.getLaunchIntentForPackage(it) }
    return try {
        if (appIntent != null) {
            context.startActivity(appIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        true
    } catch (_: Exception) {
        false
    }
}

private fun readText(context: Context, uri: Uri): String? = runCatching {
    com.example.jadwal.data.FileIntake.readStream(uri, context.contentResolver)
}.getOrNull()
