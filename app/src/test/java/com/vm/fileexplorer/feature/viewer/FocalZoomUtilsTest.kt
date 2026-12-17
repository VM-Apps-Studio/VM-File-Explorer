package com.vm.fileexplorer.feature.viewer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FocalZoomUtilsTest {

    @Test
    fun computeFocalZoom_resetsOffsetAt1x() {
        val result = computeFocalZoom(
            containerSize = IntSize(1000, 2000),
            oldScale = 2f,
            targetScale = 1f,
            oldOffset = Offset(120f, -80f),
            centroid = Offset(200f, 300f)
        )
        assertEquals(1f, result.scale, 0.001f)
        assertEquals(Offset.Zero, result.offset)
    }

    @Test
    fun computeFocalZoom_clampsToBounds() {
        val result = computeFocalZoom(
            containerSize = IntSize(1000, 2000),
            oldScale = 2f,
            targetScale = 2f,
            oldOffset = Offset(5000f, -5000f),
            centroid = Offset(500f, 1000f)
        )
        assertEquals(500f, result.offset.x, 0.01f)
        assertEquals(-1000f, result.offset.y, 0.01f)
    }

    @Test
    fun computeFocalZoom_keepsCentroidStable() {
        val size = IntSize(1000, 1000)
        val center = Offset(500f, 500f)
        val centroid = Offset(200f, 200f)
        val result = computeFocalZoom(
            containerSize = size,
            oldScale = 1f,
            targetScale = 2f,
            oldOffset = Offset.Zero,
            centroid = centroid
        )
        // Zooming into top-left should shift image RIGHT & DOWN (positive offset)
        assertTrue(result.offset.x > center.x - centroid.x - 1f)
        assertTrue(result.offset.y > center.y - centroid.y - 1f)
    }

    @Test
    fun computeUniformColumnWidthsDp_alignsAllRows() {
        val rows = listOf(
            listOf("Q", "Answer"),
            listOf("Who built UPI", "National Payments Corporation of India")
        )
        val widths = computeUniformColumnWidthsDp(rows)
        assertEquals(2, widths.size)
        assertTrue(widths[0] in 88..220)
        assertTrue(widths[1] >= widths[0])
        assertTrue(widths[1] <= 220)
    }
}
