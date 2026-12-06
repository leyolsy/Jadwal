package com.example.jadwal.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.example.jadwal.ui.theme.Dimens
import com.example.jadwal.ui.theme.JadwalType
import androidx.compose.material3.MaterialTheme
import com.example.jadwal.ui.theme.jadwalColors

/**
 * Shared label/value cell. Must be called inside a [RowScope] because it expands
 * to fill its share of the row, exactly like the Dart `Expanded` return.
 */
@Composable
fun RowScope.StatCell(
    label: String,
    value: String,
    uppercase: Boolean = true,
    labelSize: TextUnit = JadwalType.meta.fontSize,
    maxLines: Int = 1,
) {
    val colors = MaterialTheme.jadwalColors
    Column(modifier = Modifier.weight(1f)) {
        Text(
            text = if (uppercase) label.uppercase() else label,
            style = JadwalType.meta.copy(fontSize = labelSize, fontWeight = FontWeight.SemiBold),
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(Dimens.Space.xxs))
        Text(
            text = value,
            style = JadwalType.body.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
