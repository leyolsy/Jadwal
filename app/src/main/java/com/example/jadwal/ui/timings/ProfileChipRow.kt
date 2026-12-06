package com.example.jadwal.ui.timings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.jadwal.domain.TimingProfile
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import com.example.jadwal.ui.theme.jadwalColors

/** Horizontal profile chooser with applied-state and create/import affordances. */
@Composable
fun ProfileChipRow(
    profiles: List<TimingProfile>,
    selectedId: String?,
    activeProfileId: String?,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.jadwalColors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(
                start = Dimens.Space.base,
                top = Dimens.Space.sm,
                end = Dimens.Space.base,
                bottom = Dimens.Space.sm,
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "PROFILES",
                style = JadwalType.sectionHeader,
                color = colors.textSecondary,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "${profiles.size} saved",
                style = JadwalType.meta,
                color = colors.textSecondary,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.height(Dimens.Space.sm))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            profiles.forEach { profile ->
                ProfileChip(
                    name = profile.name,
                    selected = profile.id == selectedId,
                    applied = profile.id == activeProfileId,
                    onClick = { onSelect(profile.id) },
                )
                Spacer(modifier = Modifier.width(Dimens.Space.sm))
            }
            ActionChip(
                label = "Add New",
                icon = Icons.Rounded.Add,
                onClick = onAdd,
            )
            Spacer(modifier = Modifier.width(Dimens.Space.sm))
            ActionChip(
                label = "Import",
                icon = Icons.Rounded.FileDownload,
                onClick = onImport,
            )
        }
    }
}

@Composable
private fun ProfileChip(
    name: String,
    selected: Boolean,
    applied: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    val shape = RoundedCornerShape(Dimens.Radius.input)
    val borderColor = when {
        selected -> colors.action
        applied -> colors.action.copy(alpha = 0.4f)
        else -> colors.borderSubtle
    }

    Row(
        modifier = Modifier
            .heightIn(min = Dimens.Size.touchTarget)
            .clip(shape)
            .background(if (selected) colors.action else colors.surfaceContainer, shape)
            .border(
                BorderStroke(
                    if (selected || applied) Dimens.Stroke.medium else Dimens.Stroke.thin,
                    borderColor,
                ),
                shape,
            )
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = Dimens.Space.md, vertical = Dimens.Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (applied) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Applied profile",
                tint = if (selected) colors.onAction else colors.action,
                modifier = Modifier.size(Dimens.Icon.md),
            )
            Spacer(modifier = Modifier.width(Dimens.Space.xs))
        }
        Text(
            text = name,
            style = JadwalType.body.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) colors.onAction else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.jadwalColors
    val shape = RoundedCornerShape(Dimens.Radius.input)

    Row(
        modifier = Modifier
            .heightIn(min = Dimens.Size.touchTarget)
            .clip(shape)
            .background(colors.action.copy(alpha = 0.1f), shape)
            .border(
                BorderStroke(Dimens.Stroke.thin, colors.action.copy(alpha = 0.3f)),
                shape,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Dimens.Space.md, vertical = Dimens.Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.action,
            modifier = Modifier.size(Dimens.Icon.base),
        )
        Spacer(modifier = Modifier.width(Dimens.Space.xs))
        Text(
            text = label,
            style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
            color = colors.action,
            maxLines = 1,
        )
    }
}
