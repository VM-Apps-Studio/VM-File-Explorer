package com.vm.fileexplorer.feature.viewer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs

/**
 * Pure math result for focal-point zoom + clamped pan.
 */
data class ZoomTransform(
    val scale: Float,
    val offset: Offset
)

/**
 * Computes a new scale and offset such that the point under [centroid] stays
 * pinned in place during pinch-to-zoom or double-tap zoom, while clamping
 * the resulting pan offset so content cannot drift into empty space.
 */
fun computeFocalZoom(
    containerSize: IntSize,
    oldScale: Float,
    targetScale: Float,
    oldOffset: Offset,
    centroid: Offset,
    pan: Offset = Offset.Zero,
    minScale: Float = 1f,
    maxScale: Float = 5f
): ZoomTransform {
    val newScale = targetScale.coerceIn(minScale, maxScale)
    if (newScale <= 1.001f || containerSize.width <= 0 || containerSize.height <= 0) {
        return ZoomTransform(scale = 1f, offset = Offset.Zero)
    }

    val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
    val focalFromCenter = centroid - center
    val scaleFactor = newScale / oldScale.coerceAtLeast(0.01f)

    // Keep the content point under `centroid` anchored under `centroid`
    val rawOffset = (oldOffset - focalFromCenter) * scaleFactor + focalFromCenter + pan

    val maxX = (containerSize.width * (newScale - 1f)) / 2f
    val maxY = (containerSize.height * (newScale - 1f)) / 2f

    return ZoomTransform(
        scale = newScale,
        offset = Offset(
            x = rawOffset.x.coerceIn(-maxX, maxX),
            y = rawOffset.y.coerceIn(-maxY, maxY)
        )
    )
}

/**
 * Detects ONLY two-finger pinch gestures and reports zoom scale changes.
 * Single-finger drags and taps are never consumed, so normal vertical and
 * horizontal scrolling remain completely smooth and responsive.
 */
fun Modifier.pinchScaleGesture(
    currentScale: () -> Float,
    minScale: Float = 0.75f,
    maxScale: Float = 2.4f,
    onScaleChange: (Float) -> Unit
): Modifier = pointerInput(minScale, maxScale) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
            val pressedCount = event.changes.count { it.pressed }
            if (pressedCount >= 2) {
                val zoom = event.calculateZoom()
                if (zoom.isFinite() && abs(zoom - 1f) > 0.005f) {
                    val next = (currentScale() * zoom).coerceIn(minScale, maxScale)
                    onScaleChange(next)
                    event.changes.forEach { it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
    }
}

/**
 * Detects two-finger pinch + pan with focal centroid without hijacking
 * single-finger scrolling when scale is at 1x.
 */
fun Modifier.focalPinchZoom(
    currentScale: () -> Float,
    onTransform: (centroid: Offset, pan: Offset, zoom: Float) -> Unit
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
            val pressedCount = event.changes.count { it.pressed }
            if (pressedCount >= 2) {
                val zoom = event.calculateZoom()
                val centroid = event.calculateCentroid(useCurrent = false)
                val currentCentroid = event.calculateCentroid(useCurrent = true)
                val pan = if (centroid != Offset.Unspecified && currentCentroid != Offset.Unspecified) {
                    currentCentroid - centroid
                } else {
                    Offset.Zero
                }
                if (zoom.isFinite() && (abs(zoom - 1f) > 0.003f || pan != Offset.Zero)) {
                    onTransform(
                        if (currentCentroid != Offset.Unspecified) currentCentroid else Offset.Zero,
                        pan,
                        zoom
                    )
                    event.changes.forEach { it.consume() }
                }
            } else if (pressedCount == 1 && currentScale() > 1.05f) {
                val ch = event.changes.first()
                val delta = ch.position - ch.previousPosition
                if (delta != Offset.Zero) {
                    onTransform(ch.position, delta, 1f)
                    ch.consume()
                }
            }
        } while (event.changes.any { it.pressed })
    }
}

/**
 * Computes uniform column widths (in dp) across all rows so every table row
 * aligns into a clean, straight grid instead of brick-like staggered cells.
 */
fun computeUniformColumnWidthsDp(
    rows: List<List<String>>,
    minDp: Int = 88,
    maxDp: Int = 220
): List<Int> {
    if (rows.isEmpty()) return emptyList()
    val colCount = rows.maxOfOrNull { it.size } ?: 0
    if (colCount == 0) return emptyList()
    return (0 until colCount).map { col ->
        val maxLen = rows.maxOfOrNull { row ->
            val cell = row.getOrNull(col).orEmpty()
            cell.split('\n').maxOfOrNull { it.length } ?: cell.length
        } ?: 0
        // ~7.5dp per average char + 24dp horizontal padding
        (maxLen * 8 + 24).coerceIn(minDp, maxDp)
    }
}
