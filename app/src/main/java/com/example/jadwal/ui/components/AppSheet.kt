package com.example.jadwal.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.example.jadwal.ui.theme.Dimens
import androidx.compose.material3.MaterialTheme
import com.example.jadwal.ui.theme.jadwalColors

/**
 * Canonical sheet chrome: 90 % max height, surface, top radius 16, drag handle,
 * scrollable body and bottom safe area (sketch §3.7 AppSheet).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        dragHandle = { DragHandle() },
        shape = RoundedCornerShape(topStart = Dimens.Radius.sheet, topEnd = Dimens.Radius.sheet),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(
                    start = Dimens.Space.base,
                    top = Dimens.Space.md,
                    end = Dimens.Space.base,
                    bottom = Dimens.Space.xl,
                ),
            content = content,
        )
    }
}

/** Shared drag handle — 36×4 pill in borderSubtle. */
@Composable
fun DragHandle() {
    val colors = MaterialTheme.jadwalColors
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .padding(top = Dimens.Space.md, bottom = Dimens.Space.xs)
                .size(Dimens.Size.sheetHandleWidth, Dimens.Size.sheetHandleHeight)
                .background(colors.borderSubtle, RoundedCornerShape(Dimens.Radius.handle)),
        )
    }
}
