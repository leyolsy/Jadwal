package com.example.jadwal.ui.setup

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropRotate
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.jadwal.ui.components.AppSheet
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.Primitives
import com.example.jadwal.ui.theme.jadwalColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PhotoAlignmentSheet(
    imageBytes: ByteArray,
    installedAssistants: Set<String>,
    onDismiss: () -> Unit,
    onShared: (String) -> Unit,
    onError: () -> Unit = {},
    onShare: (name: String, packageName: String?, bytes: ByteArray) -> Boolean = { _, _, _ -> false },
) {
    val colors = MaterialTheme.jadwalColors
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val bitmap by androidx.compose.runtime.produceState<Bitmap?>(null, imageBytes) {
        value = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) }
    }
    var quarterTurns by remember { mutableStateOf(0) }
    var showGrid by remember { mutableStateOf(true) }
    var sharingTarget by remember { mutableStateOf<String?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val boundaryMargin = with(LocalDensity.current) { 40.dp.toPx() }
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val viewfinderHeight = (screenHeight * 0.33f).dp.coerceIn(
        Dimens.Size.viewfinderMin,
        Dimens.Size.viewfinderMax,
    )
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(0.6f, 4f)
        scale = nextScale
        val maxX = (viewportSize.width * (nextScale - 1f) / 2f + boundaryMargin)
            .coerceAtLeast(boundaryMargin)
        val maxY = (viewportSize.height * (nextScale - 1f) / 2f + boundaryMargin)
            .coerceAtLeast(boundaryMargin)
        offset = Offset(
            (offset.x + panChange.x).coerceIn(-maxX, maxX),
            (offset.y + panChange.y).coerceIn(-maxY, maxY),
        )
    }

    AppSheet(onDismissRequest = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(Dimens.Size.iconWell38)
                    .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.input)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CropRotate,
                    contentDescription = null,
                    tint = colors.action,
                    modifier = Modifier.size(Dimens.Icon.xl),
                )
            }
            Spacer(modifier = Modifier.width(Dimens.Space.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Align Timetable Photo",
                    style = JadwalType.cardTitle.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Ensure columns are upright and readable",
                    style = JadwalType.body12,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(Dimens.Size.touchTarget)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(Dimens.Icon.xl),
                )
            }
        }
        Spacer(modifier = Modifier.height(Dimens.Space.md))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(viewfinderHeight)
                .clipToBounds()
                .background(
                    colors.surfaceContainerHighest.copy(alpha = 0.35f),
                    RoundedCornerShape(Dimens.Radius.sheet),
                )
                .border(
                    BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                    RoundedCornerShape(Dimens.Radius.sheet),
                )
                .onSizeChanged { viewportSize = it }
                .transformable(transformState),
            contentAlignment = Alignment.Center,
        ) {
            bitmap?.let { preview ->
                androidx.compose.foundation.Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = "Timetable photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y,
                            rotationZ = quarterTurns * 90f,
                        ),
                )
            }
            AlignmentOverlay(showGrid = showGrid)

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(Dimens.Space.sm)
                    .background(
                        colors.surface.copy(alpha = 0.94f),
                        RoundedCornerShape(Dimens.Radius.pill),
                    )
                    .border(
                        BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                        RoundedCornerShape(Dimens.Radius.pill),
                    )
                    .padding(horizontal = Dimens.Space.sm, vertical = Dimens.Space.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViewfinderButton(
                    icon = Icons.Rounded.RotateRight,
                    label = "${(quarterTurns % 4) * 90}°",
                    description = "Rotate 90° clockwise",
                    onClick = {
                        quarterTurns = (quarterTurns + 1) % 4
                        scale = 1f
                        offset = Offset.Zero
                    },
                )
                VerticalDivider()
                ViewfinderButton(
                    icon = if (showGrid) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
                    label = "Grid",
                    description = if (showGrid) "Hide grid" else "Show alignment grid",
                    active = showGrid,
                    onClick = { showGrid = !showGrid },
                )
                VerticalDivider()
                ViewfinderButton(
                    icon = Icons.Rounded.RestartAlt,
                    label = "Reset",
                    description = "Reset view and angle",
                    onClick = {
                        quarterTurns = 0
                        scale = 1f
                        offset = Offset.Zero
                    },
                )
            }
        }
        Spacer(modifier = Modifier.height(Dimens.Space.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space.xs),
        ) {
            GuidanceChip(Icons.Rounded.CheckCircle, "Level & straight", Modifier.weight(1f))
            GuidanceChip(Icons.Rounded.AspectRatio, "All days visible", Modifier.weight(1f))
            GuidanceChip(Icons.Rounded.WbSunny, "Clear lighting", Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(Dimens.Space.md))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.actionSubtle, RoundedCornerShape(Dimens.Radius.input))
                .border(
                    BorderStroke(Dimens.Stroke.thin, colors.action.copy(alpha = 0.2f)),
                    RoundedCornerShape(Dimens.Radius.input),
                )
                .padding(horizontal = Dimens.Space.md, vertical = Dimens.Space.smPlus),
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
                text = "The prompt will be automatically copied to your clipboard " +
                    "when you share.",
                style = JadwalType.body12.copy(fontWeight = FontWeight.Medium),
                color = colors.action,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.lg))

        Text(
            text = "SHARE PHOTO & PROMPT TO:",
            style = JadwalType.meta.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Space.sm),
        ) {
            ShareTile(
                name = "Gemini",
                icon = Icons.Rounded.AutoAwesome,
                tint = Primitives.brandGemini,
                installed = "Gemini" in installedAssistants,
                loading = sharingTarget == "Gemini",
                onClick = {
                    if (sharingTarget == null) scope.launch {
                        sharingTarget = "Gemini"
                        val bytes = rotatedBytes(bitmap, quarterTurns)
                        copyPrompt(context)
                        val done = bytes != null && onShare(
                            "Gemini",
                            if ("Gemini" in installedAssistants) {
                                "com.google.android.apps.bard"
                            } else {
                                null
                            },
                            bytes,
                        )
                        sharingTarget = null
                        if (done) onShared("Gemini") else onError()
                    }
                },
                modifier = Modifier.weight(1f),
            )
            ShareTile(
                name = "ChatGPT",
                icon = Icons.Rounded.Chat,
                tint = Primitives.brandChatGpt,
                installed = "ChatGPT" in installedAssistants,
                loading = sharingTarget == "ChatGPT",
                onClick = {
                    if (sharingTarget == null) scope.launch {
                        sharingTarget = "ChatGPT"
                        val bytes = rotatedBytes(bitmap, quarterTurns)
                        copyPrompt(context)
                        val done = bytes != null && onShare(
                            "ChatGPT",
                            if ("ChatGPT" in installedAssistants) {
                                "com.openai.chatgpt"
                            } else {
                                null
                            },
                            bytes,
                        )
                        sharingTarget = null
                        if (done) onShared("ChatGPT") else onError()
                    }
                },
                modifier = Modifier.weight(1f),
            )
            ShareTile(
                name = "Claude",
                icon = Icons.Rounded.SmartToy,
                tint = Primitives.brandClaude,
                installed = "Claude" in installedAssistants,
                loading = sharingTarget == "Claude",
                onClick = {
                    if (sharingTarget == null) scope.launch {
                        sharingTarget = "Claude"
                        val bytes = rotatedBytes(bitmap, quarterTurns)
                        copyPrompt(context)
                        val done = bytes != null && onShare(
                            "Claude",
                            if ("Claude" in installedAssistants) {
                                "com.anthropic.claude"
                            } else {
                                null
                            },
                            bytes,
                        )
                        sharingTarget = null
                        if (done) onShared("Claude") else onError()
                    }
                },
                modifier = Modifier.weight(1f),
            )
            ShareTile(
                name = "More",
                icon = Icons.Rounded.Share,
                tint = colors.action,
                installed = true,
                loading = sharingTarget == "More",
                onClick = {
                    if (sharingTarget == null) scope.launch {
                        sharingTarget = "More"
                        val bytes = rotatedBytes(bitmap, quarterTurns)
                        copyPrompt(context)
                        val done = bytes != null && onShare("More", null, bytes)
                        sharingTarget = null
                        if (done) onShared("More") else onError()
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AlignmentOverlay(showGrid: Boolean) {
    val colors = MaterialTheme.jadwalColors
    Canvas(modifier = Modifier.fillMaxSize()) {
        val grid = colors.action.copy(alpha = 0.22f)
        val tick = Dimens.Size.gridTick.toPx()
        val inset = Dimens.Size.viewfinderPad.toPx()
        val stroke = Dimens.Stroke.extraHeavy.toPx()
        if (showGrid) {
            drawLine(grid, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), stroke)
            drawLine(
                grid,
                Offset(size.width * 2f / 3f, 0f),
                Offset(size.width * 2f / 3f, size.height),
                stroke,
            )
            drawLine(grid, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), stroke)
            drawLine(
                grid,
                Offset(0f, size.height * 2f / 3f),
                Offset(size.width, size.height * 2f / 3f),
                stroke,
            )
        }
        val corner = colors.action
        drawLine(corner, Offset(inset, inset), Offset(inset + tick, inset), stroke)
        drawLine(corner, Offset(inset, inset), Offset(inset, inset + tick), stroke)
        drawLine(
            corner,
            Offset(size.width - inset, inset),
            Offset(size.width - inset - tick, inset),
            stroke,
        )
        drawLine(
            corner,
            Offset(size.width - inset, inset),
            Offset(size.width - inset, inset + tick),
            stroke,
        )
        drawLine(
            corner,
            Offset(inset, size.height - inset),
            Offset(inset + tick, size.height - inset),
            stroke,
        )
        drawLine(
            corner,
            Offset(inset, size.height - inset),
            Offset(inset, size.height - inset - tick),
            stroke,
        )
        drawLine(
            corner,
            Offset(size.width - inset, size.height - inset),
            Offset(size.width - inset - tick, size.height - inset),
            stroke,
        )
        drawLine(
            corner,
            Offset(size.width - inset, size.height - inset),
            Offset(size.width - inset, size.height - inset - tick),
            stroke,
        )
    }
}

@Composable
private fun ViewfinderButton(
    icon: ImageVector,
    label: String,
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
) {
    val colors = MaterialTheme.jadwalColors
    Row(
        modifier = Modifier
            .heightIn(min = Dimens.Size.touchTarget)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = Dimens.Space.smPlus, vertical = Dimens.Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) colors.action else colors.textPrimary,
            modifier = Modifier.size(Dimens.Icon.base),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.xs))
        Text(
            text = label,
            style = JadwalType.body12.copy(fontWeight = FontWeight.SemiBold),
            color = if (active) colors.action else colors.textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun VerticalDivider() {
    Box(
        modifier = Modifier
            .width(Dimens.Stroke.thin)
            .height(Dimens.Icon.lg)
            .background(MaterialTheme.jadwalColors.borderSubtle),
    )
}

@Composable
private fun GuidanceChip(icon: ImageVector, label: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.jadwalColors
    Row(
        modifier = modifier
            .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.badge))
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                RoundedCornerShape(Dimens.Radius.badge),
            )
            .padding(horizontal = Dimens.Space.xsPlus, vertical = Dimens.Space.xsPlus),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.action,
            modifier = Modifier.size(Dimens.Icon.smPlus),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.xs))
        Text(
            text = label,
            style = JadwalType.caption.copy(fontWeight = FontWeight.Medium),
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ShareTile(
    name: String,
    icon: ImageVector,
    tint: Color,
    installed: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors
    Column(
        modifier = modifier
            .heightIn(min = Dimens.Size.shareTileMinHeight)
            .background(colors.surfaceContainer, RoundedCornerShape(Dimens.Radius.card))
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.borderSubtle),
                RoundedCornerShape(Dimens.Radius.card),
            )
            .clickable(enabled = !loading, onClick = onClick)
            .semantics { contentDescription = "Share to $name (${if (installed) "App" else "Web"})" }
            .padding(horizontal = Dimens.Space.xs, vertical = Dimens.Space.xsPlus),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                strokeWidth = Dimens.Stroke.thick,
                color = colors.action,
                modifier = Modifier.size(Dimens.Icon.lg),
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(Dimens.Size.shareIcon),
            )
            Spacer(modifier = Modifier.height(Dimens.Space.xxs))
            Text(
                text = name,
                style = JadwalType.caption.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private suspend fun rotatedBytes(bitmap: Bitmap?, quarterTurns: Int): ByteArray? =
    withContext(Dispatchers.Default) { ImageAlignment.rotateJpeg(bitmap, quarterTurns) }

private fun copyPrompt(context: android.content.Context) {
    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(
        android.content.ClipData.newPlainText("Jadwal prompt", TIMETABLE_PROMPT),
    )
}
