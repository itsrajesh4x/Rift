package com.dipesht16.riftwalls.ui.components

import android.content.Context
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import com.dipesht16.riftwalls.data.model.WallpaperConfig
import com.dipesht16.riftwalls.service.ClockGlassRenderer
import com.dipesht16.riftwalls.ui.theme.FontHelper

private const val CLOCK = "clock"
private const val DATE = "date"
private const val MAIN_TEXT = "main_text"

/**
 * One-finger drag & drop of clock, date and texts directly on the Studio preview.
 * Taps and two-finger photo zoom/pan are left untouched.
 */
fun Modifier.layerDrag(
    context: Context,
    config: () -> WallpaperConfig,
    onConfigChanged: (WallpaperConfig) -> Unit
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val w = size.width
        val h = size.height
        if (w <= 0 || h <= 0) return@awaitEachGesture
        val start = config()
        val target = hitTest(context, start, w, h, down.position.x, down.position.y, 12f * density)
            ?: return@awaitEachGesture
        var dragging = false
        while (true) {
            val event = awaitPointerEvent()
            if (event.changes.size > 1) break
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                if (dragging) change.consume()
                break
            }
            val delta = change.position - down.position
            if (!dragging && delta.getDistance() > viewConfiguration.touchSlop) dragging = true
            if (dragging) {
                onConfigChanged(move(config(), start, target, delta.x / w, delta.y / h))
                change.consume()
            }
        }
    }
}

private fun move(current: WallpaperConfig, start: WallpaperConfig, target: String, dx: Float, dy: Float): WallpaperConfig =
    when (target) {
        // Clock X is stored at half scale around 0.48 (see ClockGlassRenderer.clockBox)
        CLOCK -> current.copy(
            horizontalPos = (start.horizontalPos + dx / 2f).coerceIn(0.23f, 0.73f),
            verticalPos = (start.verticalPos + dy).coerceIn(0f, 0.95f)
        )
        DATE -> current.copy(
            dateHorizontalPos = (start.dateHorizontalPos + dx).coerceIn(0f, 1f),
            dateVerticalPos = (start.dateVerticalPos + dy).coerceIn(0f, 0.97f)
        )
        MAIN_TEXT -> current.copy(
            customTextHorizontalPos = (start.customTextHorizontalPos + dx).coerceIn(0f, 1f),
            customTextVerticalPos = (start.customTextVerticalPos + dy).coerceIn(0f, 0.97f)
        )
        else -> {
            val origin = start.textLayers.firstOrNull { it.id == target }
            if (origin == null) current else current.copy(
                textLayers = current.textLayers.map {
                    if (it.id == target) it.copy(
                        x = (origin.x + dx).coerceIn(0f, 1f),
                        y = (origin.y + dy).coerceIn(0f, 0.97f)
                    ) else it
                }
            )
        }
    }

/** Returns the topmost draggable element under the finger, or null. */
private fun hitTest(
    context: Context, config: WallpaperConfig, w: Int, h: Int,
    px: Float, py: Float, slop: Float
): String? {
    fun textBox(text: String, font: String, size: Float, x: Float, y: Float): RectF {
        val paint = Paint().apply {
            textSize = size * w
            typeface = FontHelper.getTypeface(context, font)
        }
        val halfW = paint.measureText(text) / 2f
        val fm = paint.fontMetrics
        return RectF(x * w - halfW, y * h, x * w + halfW, y * h + fm.descent - fm.ascent)
    }

    // Listed bottom-to-top, then searched from the top
    val boxes = mutableListOf<Triple<String, String, RectF>>()
    val timeText = formatPreviewClock(config.clockFormat, config.is24HourFormat)
    boxes += Triple(
        CLOCK, config.clockLayer,
        ClockGlassRenderer.clockBox(w, h, config, FontHelper.getTypeface(context, config.fontFamily), timeText)
    )
    if (config.showDate) {
        // Approximate width: any date string of this format is close enough for touch
        val sample = formatPreviewDate(config.dateFormat, config.dateAllCaps, config.dateLocale)
        var box = textBox(sample, config.dateFont, config.dateFontSize, config.dateHorizontalPos, config.dateVerticalPos)
        if (config.dateOrientation != "horizontal") {
            val cx = box.centerX()
            val cy = box.centerY()
            box = RectF(cx - box.height() / 2f, cy - box.width() / 2f, cx + box.height() / 2f, cy + box.width() / 2f)
        }
        boxes += Triple(DATE, config.dateLayer, box)
    }
    if (config.customTextEnabled && config.customText.isNotBlank()) {
        boxes += Triple(
            MAIN_TEXT, config.customTextLayer,
            textBox(config.customText, config.customTextFont, config.customTextSize,
                config.customTextHorizontalPos, config.customTextVerticalPos)
        )
    }
    config.textLayers.filter { it.text.isNotBlank() }.forEach {
        boxes += Triple(it.id, it.layer, textBox(it.text, it.font, it.size, it.x, it.y))
    }
    return boxes
        .sortedBy { if (it.second == "in_front") 1 else 0 }
        .lastOrNull {
            val r = it.third
            px >= r.left - slop && px <= r.right + slop && py >= r.top - slop && py <= r.bottom + slop
        }?.first
}
