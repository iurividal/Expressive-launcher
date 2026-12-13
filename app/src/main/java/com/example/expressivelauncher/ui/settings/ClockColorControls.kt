package com.example.expressivelauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.expressivelauncher.R
import com.example.expressivelauncher.data.LockScreenOptions
import com.example.expressivelauncher.ui.theme.LocalThemeSpec
import kotlin.math.roundToInt

@Composable
internal fun ClockColorControls(
    options: LockScreenOptions,
    ink: Color = MaterialTheme.colorScheme.onSurface,
    accent: Color = MaterialTheme.colorScheme.primary,
    showTitle: Boolean = true,
    onChange: (LockScreenOptions) -> Unit,
) {
    var picker by remember { mutableStateOf(false) }
    val custom = options.clockColor != 0
    val current = if (custom) Color(options.clockColor) else accent
    val title = stringResource(R.string.clock_color)
    val themeSpec = LocalThemeSpec.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (showTitle) Text(title, style = MaterialTheme.typography.labelLarge, color = ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(false, true).forEach { theme ->
                FilterChip(
                    selected = !custom && options.useAccent == theme,
                    onClick = { onChange(options.copy(clockColor = 0, useAccent = theme)) },
                    label = { Text(stringResource(if (theme) R.string.lock_accent else R.string.clock_auto)) },
                    colors = FilterChipDefaults.filterChipColors(labelColor = ink),
                )
            }
        }
        val swatches = listOf(0xFFFFFFFF, 0xFF171417, 0xFFFFB8CC, 0xFFFFD391, 0xFFA8E6CB, 0xFFA5C8FF, 0xFFCCB7FF)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val perRow = if (maxWidth >= 320.dp) 8 else 4
            val colors = listOf<Long?>(null) + swatches
            Column {
                colors.chunked(perRow).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { argb ->
                            val cell = Modifier.weight(1f).height(48.dp)
                            if (argb == null) {
                                IconButton(onClick = { picker = true }, modifier = cell) {
                                    Icon(
                                        Icons.Rounded.Palette, stringResource(R.string.pick_color),
                                        tint = if (custom) current else ink,
                                        modifier = Modifier.border(1.dp, ink.copy(alpha = .4f), CircleShape).padding(5.dp),
                                    )
                                }
                            } else {
                                val color = Color(argb)
                                val selected = options.clockColor == argb.toInt()
                                val hex = remember(argb) { "#%06X".format(argb and 0xffffff) }
                                Box(
                                    cell.clip(CircleShape).semantics { contentDescription = "$title $hex" }
                                        .selectable(selected, role = Role.RadioButton) {
                                            onChange(options.copy(clockColor = argb.toInt(), useAccent = false))
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        Modifier.size(32.dp).background(color, CircleShape)
                                            .border(1.dp, ink.copy(alpha = .28f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) Icon(Icons.Rounded.Check, null,
                                            tint = if (color.luminance() > .45f) Color.Black else Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (themeSpec.glass) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.opacity), Modifier.weight(1f), color = ink, style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.lock_percent, (options.clockOpacity * 100).roundToInt()), color = ink,
                    style = MaterialTheme.typography.labelMedium)
            }
            Slider(value = options.clockOpacity, onValueChange = { onChange(options.copy(clockOpacity = it)) },
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = ink.copy(alpha = .18f)))
        } else if (themeSpec.accentChrome) {
            val label = stringResource(R.string.lock_clock_blur)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), color = ink, style = MaterialTheme.typography.labelLarge)
                val percent = (options.clockBlur * 100).roundToInt()
                Text(
                    if (percent == 0) stringResource(R.string.perm_off) else stringResource(R.string.lock_percent, percent),
                    color = ink,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Slider(
                value = options.clockBlur,
                onValueChange = { onChange(options.copy(clockBlur = it)) },
                modifier = Modifier.semantics { contentDescription = label },
                steps = 9,
                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = ink.copy(alpha = .18f)),
            )
        }
    }
    if (picker) ColorPickerDialog(current.toArgb(), onDismiss = { picker = false }) {
        picker = false
        onChange(options.copy(clockColor = it, useAccent = false))
    }
}
