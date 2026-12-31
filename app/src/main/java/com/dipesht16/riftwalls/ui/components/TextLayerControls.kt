package com.dipesht16.riftwalls.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dipesht16.riftwalls.data.model.TextItem
import com.dipesht16.riftwalls.data.model.WallpaperConfig
import com.dipesht16.riftwalls.ui.theme.AppColors
import java.util.UUID
import kotlin.math.roundToInt

private const val MAX_TEXTS = 10

private val animations = listOf(
    "off", "fade", "rise", "drop", "slide_left", "slide_right", "pop",
    "elastic", "zoom_focus", "expand_x", "curtain", "typewriter", "tilt"
)

@Composable
private fun ChipRow(options: List<Pair<String, String>>, selected: String, enabled: Boolean, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { (key, label) ->
            FilterChip(
                selected = key == selected,
                enabled = enabled,
                onClick = { onSelect(key) },
                label = { Text(label, fontSize = 12.sp) }
            )
        }
    }
}

@Composable
private fun LayerPicker(title: String, selected: String, enabled: Boolean, onSelect: (String) -> Unit) {
    Text(title, color = AppColors.TextPrimary, fontSize = 13.sp)
    ChipRow(listOf("behind_subject" to "Behind subject", "in_front" to "In front"), selected, enabled, onSelect)
}

@Composable
fun TextLayersSection(
    config: WallpaperConfig,
    isEnabled: Boolean,
    onConfigChanged: (WallpaperConfig) -> Unit,
    onReplay: () -> Unit
) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val items = config.textLayers
    val selected = items.firstOrNull { it.id == selectedId }

    fun add(item: TextItem) {
        onConfigChanged(config.copy(textLayers = items + item))
        selectedId = item.id
    }

    fun update(change: (TextItem) -> TextItem) {
        onConfigChanged(config.copy(textLayers = items.map { if (it.id == selectedId) change(it) else it }))
    }

    fun shift(step: Int) {
        val from = items.indexOfFirst { it.id == selectedId }
        val to = from + step
        if (from < 0 || to !in items.indices) return
        val list = items.toMutableList()
        list.add(to, list.removeAt(from))
        onConfigChanged(config.copy(textLayers = list))
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Drag the clock, date or any text on the preview to move it.", color = AppColors.TextMuted, fontSize = 12.sp)

        LayerPicker("Clock layer", config.clockLayer, isEnabled) { onConfigChanged(config.copy(clockLayer = it)) }
        LayerPicker("Date layer", config.dateLayer, isEnabled) { onConfigChanged(config.copy(dateLayer = it)) }
        LayerPicker("Main custom text layer", config.customTextLayer, isEnabled) {
            onConfigChanged(config.copy(customTextLayer = it))
        }

        Row {
            TextButton(
                enabled = isEnabled && items.size < MAX_TEXTS,
                onClick = { add(TextItem(id = UUID.randomUUID().toString())) }
            ) { Text("+ Add text") }
            TextButton(
                enabled = isEnabled && items.size < MAX_TEXTS && config.customText.isNotBlank(),
                onClick = {
                    add(
                        TextItem(
                            id = UUID.randomUUID().toString(),
                            text = config.customText,
                            x = config.customTextHorizontalPos,
                            y = (config.customTextVerticalPos + 0.06f).coerceAtMost(0.97f),
                            size = config.customTextSize,
                            color = config.customTextColor,
                            font = config.customTextFont,
                            allCaps = config.customTextAllCaps,
                            animStyle = config.customTextAnimStyle,
                            animDurationMs = config.customTextAnimDurationMs,
                            animDelayMs = config.customTextAnimDelayMs,
                            layer = config.customTextLayer
                        )
                    )
                }
            ) { Text("Duplicate main text") }
        }

        if (items.isNotEmpty()) {
            ChipRow(
                items.mapIndexed { i, it -> it.id to "${i + 1}. ${it.text.take(12).ifBlank { "(empty)" }}" },
                selectedId.orEmpty(), isEnabled
            ) { selectedId = it }
        }

        if (selected != null) {
            OutlinedTextField(
                value = selected.text,
                onValueChange = { v -> update { it.copy(text = v.take(48)) } },
                label = { Text("Text") },
                singleLine = true,
                enabled = isEnabled,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = AppColors.TextPrimary,
                    unfocusedTextColor = AppColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                TextButton(
                    enabled = isEnabled && items.size < MAX_TEXTS,
                    onClick = {
                        add(selected.copy(id = UUID.randomUUID().toString(), y = (selected.y + 0.06f).coerceAtMost(0.97f)))
                    }
                ) { Text("Duplicate") }
                TextButton(
                    enabled = isEnabled,
                    onClick = {
                        onConfigChanged(config.copy(textLayers = items.filterNot { it.id == selected.id }))
                        selectedId = null
                    }
                ) { Text("Delete") }
                TextButton(enabled = isEnabled, onClick = { shift(1) }) { Text("Bring up") }
                TextButton(enabled = isEnabled, onClick = { shift(-1) }) { Text("Send down") }
            }
            LayerPicker("Layer", selected.layer, isEnabled) { v -> update { it.copy(layer = v) } }
            StudioToggleRow(
                label = "All Caps",
                subtitle = "Uppercase this text",
                checked = selected.allCaps,
                isEnabled = isEnabled,
                onCheckedChange = { v -> update { it.copy(allCaps = v) } }
            )
            StudioColorPickerRow(
                title = "Color",
                selectedColor = selected.color,
                defaultColor = -1,
                isEnabled = isEnabled,
                onColorSelected = { v -> update { it.copy(color = v) } }
            )
            FontFamilyPickerSection(
                title = "Font",
                selectedFontId = selected.font,
                previewText = selected.text.take(7).ifBlank { "Rift" },
                previewFontSizeSp = 17f,
                isEnabled = isEnabled,
                onReset = { update { it.copy(font = "Roboto") } },
                onFontSelected = { v -> update { it.copy(font = v) } }
            )
            DepthSliderRow(
                label = "Size",
                valueText = "${(selected.size * 100f).roundToInt()}%",
                value = selected.size,
                min = 0.018f,
                max = 0.18f,
                isEnabled = isEnabled,
                onValueChange = { v -> update { it.copy(size = v) } },
                onReset = { update { it.copy(size = 0.05f) } }
            )
            DepthSliderRow(
                label = "Position X",
                valueText = "${(selected.x * 100f).roundToInt()}%",
                value = selected.x,
                min = 0f,
                max = 1f,
                isEnabled = isEnabled,
                onValueChange = { v -> update { it.copy(x = v) } },
                onReset = { update { it.copy(x = 0.5f) } }
            )
            DepthSliderRow(
                label = "Position Y",
                valueText = "${(selected.y * 100f).roundToInt()}%",
                value = selected.y,
                min = 0f,
                max = 1f,
                isEnabled = isEnabled,
                onValueChange = { v -> update { it.copy(y = v) } },
                onReset = { update { it.copy(y = 0.62f) } }
            )
            Text("Animation", color = AppColors.TextPrimary, fontSize = 13.sp)
            ChipRow(
                animations.map { it to it.replace('_', ' ') },
                selected.animStyle, isEnabled
            ) { v -> update { it.copy(animStyle = v) } }
            if (selected.animStyle != "off") {
                DepthSliderRow(
                    label = "Duration",
                    valueText = "${selected.animDurationMs} ms",
                    value = selected.animDurationMs.toFloat(),
                    min = 500f,
                    max = 5000f,
                    isEnabled = isEnabled,
                    onValueChange = { v -> update { it.copy(animDurationMs = v.roundToInt()) } },
                    onReset = { update { it.copy(animDurationMs = 1000) } }
                )
                DepthSliderRow(
                    label = "Start delay",
                    valueText = "${selected.animDelayMs} ms",
                    value = selected.animDelayMs.toFloat(),
                    min = 0f,
                    max = 1500f,
                    isEnabled = isEnabled,
                    onValueChange = { v -> update { it.copy(animDelayMs = v.roundToInt()) } },
                    onReset = { update { it.copy(animDelayMs = 0) } }
                )
                TextButton(enabled = isEnabled, onClick = onReplay) { Text("Replay animation") }
            }
        }
    }
}
