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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.UploadFile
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.jadwal.R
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

    AppFeedbackHost(
        state = feedback,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    )
}

@Composable
fun SetupContent(
    state: SetupUiState,
    actions: SetupActions,
) {
    val colors = MaterialTheme.jadwalColors
    val isLight = colors.surface.luminance() > 0.5f
    val waveAlpha = if (isLight) 0.28f else 0.92f
    Surface(modifier = Modifier.fillMaxSize(), color = colors.surface) {
        if (state.step == SetupStep.Welcome) {
            SetupWelcome(actions)
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(R.drawable.jadwal_setup_wave_top),
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    alpha = waveAlpha,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth(0.58f),
                )
                Image(
                    painter = painterResource(R.drawable.jadwal_setup_wave_bottom),
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    alpha = waveAlpha,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .fillMaxWidth(0.62f),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(
                            horizontal = Dimens.Space.base,
                            vertical = Dimens.Space.lg,
                        ),
                ) {
                    BrandHeader(onGuide = actions.onGuide, showGuide = state.step != SetupStep.Three)
                    Spacer(modifier = Modifier.height(Dimens.Space.lg))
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
}

@Composable
private fun BrandHeader(onGuide: () -> Unit, showGuide: Boolean) {
    val colors = MaterialTheme.jadwalColors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.jadwal_setup_brand_icon),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(Dimens.Size.brandWelcome)
                .clip(RoundedCornerShape(Dimens.Radius.card)),
        )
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
    val isLight = colors.surface.luminance() > 0.5f
    val waveAlpha = if (isLight) 0.22f else 1f

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.jadwal_welcome_wave_top),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            alpha = waveAlpha,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxWidth(0.56f),
        )
        Image(
            painter = painterResource(R.drawable.jadwal_welcome_wave_bottom),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            alpha = waveAlpha,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val minScreenHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minScreenHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.Space.lg, vertical = Dimens.Space.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.jadwal_brand_icon),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(Dimens.Size.brandWelcome + 4.dp),
                    )
                    Spacer(modifier = Modifier.width(Dimens.Space.md))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Jadwal",
                            style = JadwalType.display24.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                lineHeight = 32.sp,
                            ),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Your offline timetable tracker",
                            style = JadwalType.body,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(0.55f, fill = true))
                Spacer(modifier = Modifier.height(Dimens.Space.lg))

                Image(
                    painter = painterResource(R.drawable.jadwal_welcome_calendar),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .widthIn(max = 300.dp),
                )

                Spacer(modifier = Modifier.height(Dimens.Space.lg))

                Text(
                    text = "Plan. Track. Stay on Time.",
                    style = JadwalType.titleLg.copy(fontSize = 21.sp, lineHeight = 28.sp),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(Dimens.Space.xl))

                Button(
                    onClick = actions.onStartPhoto,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = Dimens.Space.lg, vertical = Dimens.Space.md),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.action,
                        contentColor = colors.onAction,
                    ),
                ) {
                    WelcomeActionButtonContent(
                        icon = Icons.Rounded.CameraAlt,
                        label = "Start with Schedule Photo",
                        contentColor = colors.onAction,
                        dividerColor = colors.onAction.copy(alpha = 0.22f),
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Spacer(modifier = Modifier.height(Dimens.Space.mdPlus))

                OutlinedButton(
                    onClick = actions.onTrySample,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = Dimens.Space.lg, vertical = Dimens.Space.md),
                    border = BorderStroke(
                        Dimens.Stroke.thin,
                        colors.action.copy(alpha = if (isLight) 0.55f else 0.45f),
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.surface.copy(alpha = 0.65f),
                        contentColor = colors.textPrimary,
                    ),
                ) {
                    WelcomeActionButtonContent(
                        icon = Icons.Rounded.PlayArrow,
                        label = "Try Demo Schedule",
                        contentColor = colors.textPrimary,
                        dividerColor = colors.action.copy(alpha = 0.35f),
                        fontWeight = FontWeight.Medium,
                    )
                }

                Spacer(modifier = Modifier.weight(1f, fill = true))
                Spacer(modifier = Modifier.height(Dimens.Space.lg))
            }
        }
    }
}

@Composable
private fun WelcomeActionButtonContent(
    icon: ImageVector,
    label: String,
    contentColor: Color,
    dividerColor: Color,
    fontWeight: FontWeight,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(Dimens.Icon.xl),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.mdPlus))
        Box(
            modifier = Modifier
                .width(Dimens.Stroke.thin)
                .height(Dimens.Space.lg)
                .background(dividerColor),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.mdPlus))
        Text(
            text = label,
            style = JadwalType.action145.copy(fontWeight = fontWeight),
            color = contentColor,
            maxLines = 2,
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.Space.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { step ->
            ProgressCircle(step + 1, reached = index >= step + 1)
            if (step < 2) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = Dimens.Space.sm)
                        .height(Dimens.Stroke.thin)
                        .background(
                            if (index >= step + 2) colors.action else colors.borderSubtle,
                        ),
                )
            }
        }
    }
}

@Composable
private fun ProgressCircle(number: Int, reached: Boolean) {
    val colors = MaterialTheme.jadwalColors
    Box(
        modifier = Modifier
            .size(Dimens.Size.progressCircle)
            .background(
                if (reached) colors.action else colors.surfaceContainerHighest,
                CircleShape,
            )
            .then(
                if (!reached) {
                    Modifier.border(Dimens.Stroke.hairline, colors.borderSubtle, CircleShape)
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
    val colors = MaterialTheme.jadwalColors
    Column(modifier = Modifier.fillMaxWidth()) {
        StepCard(
            stepNumber = "1",
            title = "Choose Assistant",
            body = "Align a timetable photo to share directly, or tap an assistant to " +
                "copy the prompt.",
            complete = state.stepOneComplete,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.Radius.scheduleCard))
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                colors.action,
                                colors.action.copy(alpha = 0.85f),
                            ),
                        ),
                    )
                    .clickable(role = Role.Button, onClick = actions.onStartPhoto)
                    .semantics {
                        contentDescription = "Have a timetable photo? Pick and Align"
                    }
                    .padding(horizontal = Dimens.Space.base, vertical = Dimens.Space.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FramedPhotoIcon(
                    tint = colors.onAction,
                    modifier = Modifier.size(Dimens.Size.iconWell36),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Have a timetable photo?",
                        style = JadwalType.titleMd.copy(fontWeight = FontWeight.Bold),
                        color = colors.onAction,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(Dimens.Space.xxs))
                    Text(
                        text = "Pick & Align",
                        style = JadwalType.body12.copy(fontWeight = FontWeight.Medium),
                        color = colors.onAction.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(Dimens.Space.sm))
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = colors.onAction,
                    modifier = Modifier.size(Dimens.Icon.xxxl),
                )
            }
        }

        Spacer(modifier = Modifier.height(Dimens.Space.md))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            QuickActionTile(
                title = "Upload File",
                subtitle = ".jadwal or .json",
                icon = Icons.Rounded.UploadFile,
                onClick = actions.onUpload,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.smPlus))
            QuickActionTile(
                title = "Try Sample",
                subtitle = "Demo schedule",
                icon = Icons.Rounded.PlayCircleOutline,
                onClick = actions.onTrySample,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        Spacer(modifier = Modifier.height(Dimens.Space.lg))

        Text(
            text = "OR LAUNCH ASSISTANT MANUALLY",
            style = JadwalType.sectionHeader,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(Dimens.Space.smPlus))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(RoundedCornerShape(Dimens.Radius.weekStrip))
                .background(colors.surfaceContainer.copy(alpha = 0.92f))
                .border(
                    BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                    RoundedCornerShape(Dimens.Radius.weekStrip),
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssistantChip(
                name = "Gemini",
                installed = "Gemini" in state.installedAssistants,
                onClick = { actions.onAssistant("Gemini") },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                iconContent = { GeminiSparkleIcon(Modifier.size(Dimens.Icon.hugePlus)) },
            )
            Box(
                modifier = Modifier
                    .width(Dimens.Stroke.thin)
                    .fillMaxHeight()
                    .padding(vertical = Dimens.Space.mdPlus)
                    .background(colors.borderSubtle.copy(alpha = 0.65f)),
            )
            AssistantChip(
                name = "ChatGPT",
                installed = "ChatGPT" in state.installedAssistants,
                onClick = { actions.onAssistant("ChatGPT") },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                iconContent = {
                    Icon(
                        imageVector = Icons.Rounded.Chat,
                        contentDescription = null,
                        tint = Primitives.brandChatGpt,
                        modifier = Modifier.size(Dimens.Icon.hugePlus),
                    )
                },
            )
            Box(
                modifier = Modifier
                    .width(Dimens.Stroke.thin)
                    .fillMaxHeight()
                    .padding(vertical = Dimens.Space.mdPlus)
                    .background(colors.borderSubtle.copy(alpha = 0.65f)),
            )
            AssistantChip(
                name = "Claude",
                installed = "Claude" in state.installedAssistants,
                onClick = { actions.onAssistant("Claude") },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                iconContent = {
                    Icon(
                        imageVector = Icons.Rounded.SmartToy,
                        contentDescription = null,
                        tint = Primitives.brandClaude,
                        modifier = Modifier.size(Dimens.Icon.hugePlus),
                    )
                },
            )
        }

        Spacer(modifier = Modifier.height(Dimens.Space.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = actions.onCopyPrompt) {
                Icon(
                    imageVector = if (state.promptCopied) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.ContentCopy
                    },
                    contentDescription = null,
                    tint = if (state.promptCopied) colors.action else colors.textSecondary,
                    modifier = Modifier.size(Dimens.Icon.base),
                )
                Spacer(modifier = Modifier.width(Dimens.Space.xsPlus))
                Text(
                    text = if (state.promptCopied) "Copied" else "Copy prompt",
                    style = JadwalType.body135,
                    color = if (state.promptCopied) colors.action else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(Dimens.Space.sm))
            Box(
                modifier = Modifier
                    .width(Dimens.Stroke.thin)
                    .height(Dimens.Icon.xl)
                    .background(colors.borderSubtle),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.sm))
            TextButton(
                onClick = if (state.step == SetupStep.One) {
                    actions.onContinue
                } else {
                    actions.onDoneStepOne
                },
            ) {
                Text(
                    text = if (state.step == SetupStep.One) "Continue →" else "Done",
                    style = JadwalType.body135.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.action,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FramedPhotoIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 2.2.dp.toPx()
            val inset = stroke / 2f
            val corner = size.minDimension * 0.28f
            val w = size.width
            val h = size.height
            val drawBracket = { p: Path ->
                drawPath(p, color = tint, style = Stroke(width = stroke, cap = StrokeCap.Round))
            }
            // Top-left
            drawBracket(
                Path().apply {
                    moveTo(inset, inset + corner)
                    lineTo(inset, inset + corner * 0.25f)
                    quadraticTo(inset, inset, inset + corner * 0.25f, inset)
                    lineTo(inset + corner, inset)
                },
            )
            // Top-right
            drawBracket(
                Path().apply {
                    moveTo(w - inset - corner, inset)
                    lineTo(w - inset - corner * 0.25f, inset)
                    quadraticTo(w - inset, inset, w - inset, inset + corner * 0.25f)
                    lineTo(w - inset, inset + corner)
                },
            )
            // Bottom-left
            drawBracket(
                Path().apply {
                    moveTo(inset, h - inset - corner)
                    lineTo(inset, h - inset - corner * 0.25f)
                    quadraticTo(inset, h - inset, inset + corner * 0.25f, h - inset)
                    lineTo(inset + corner, h - inset)
                },
            )
            // Bottom-right
            drawBracket(
                Path().apply {
                    moveTo(w - inset - corner, h - inset)
                    lineTo(w - inset - corner * 0.25f, h - inset)
                    quadraticTo(w - inset, h - inset, w - inset, h - inset - corner * 0.25f)
                    lineTo(w - inset, h - inset - corner)
                },
            )
        }
        Icon(
            imageVector = Icons.Rounded.Image,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(Dimens.Icon.xl),
        )
    }
}

@Composable
private fun GeminiSparkleIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.46f
        val path = Path().apply {
            moveTo(cx, cy - r)
            quadraticTo(cx, cy, cx + r, cy)
            quadraticTo(cx, cy, cx, cy + r)
            quadraticTo(cx, cy, cx - r, cy)
            quadraticTo(cx, cy, cx, cy - r)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF4285F4),
                    Color(0xFF9B72CB),
                    Color(0xFFD96570),
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height),
            ),
        )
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
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.Radius.weekStrip))
            .background(colors.surfaceContainer.copy(alpha = 0.92f))
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                RoundedCornerShape(Dimens.Radius.weekStrip),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "$title, $subtitle" }
            .padding(Dimens.Space.base),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.action,
            modifier = Modifier.size(Dimens.Icon.xxxl),
        )
        Spacer(modifier = Modifier.height(Dimens.Space.smPlus))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = JadwalType.label14.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(Dimens.Space.xxs))
                Text(
                    text = subtitle,
                    style = JadwalType.body12,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(Dimens.Space.xs))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(Dimens.Icon.xl),
            )
        }
    }
}

@Composable
private fun AssistantChip(
    name: String,
    installed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconContent: @Composable () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    Column(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "$name (${if (installed) "App" else "Web"})" }
            .padding(vertical = Dimens.Space.base, horizontal = Dimens.Space.xsPlus),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(Dimens.Size.iconWell36),
            contentAlignment = Alignment.Center,
        ) {
            iconContent()
        }
        Spacer(modifier = Modifier.height(Dimens.Space.sm))
        Text(
            text = name,
            style = JadwalType.label14.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.xsPlus))
        Text(
            text = if (installed) "App" else "Web",
            style = JadwalType.micro.copy(fontWeight = FontWeight.SemiBold),
            color = if (installed) colors.action else colors.textSecondary,
            maxLines = 1,
            modifier = Modifier
                .background(
                    colors.surfaceContainerHighest.copy(alpha = 0.85f),
                    RoundedCornerShape(Dimens.Radius.pill),
                )
                .padding(horizontal = Dimens.Space.smPlus, vertical = Dimens.Space.xxs),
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
