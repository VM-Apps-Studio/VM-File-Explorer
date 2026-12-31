package com.vm.fileexplorer.feature.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class CropDragZone { NONE, TL, TR, BL, BR, MOVE }

/**
 * Single centralized, calm free-crop dialog shared by BOTH PhotoQuickEditDialog
 * and CanvasCollageDialog.
 *
 * Top bar: [× Cancel]   [W × H px]   [✓ Apply]
 * Zero bloated bottom Cancel/Apply pill buttons — only compact ratio chips.
 */
@Composable
internal fun VmCropOverlayDialog(
    previewBitmap: ImageBitmap,
    sourceWidthPx: Int,
    sourceHeightPx: Int,
    rotationDeg: Int = 0,
    flipH: Boolean = false,
    flipV: Boolean = false,
    colorFilter: ColorFilter? = null,
    onDismiss: () -> Unit,
    onApply: (left: Float, top: Float, right: Float, bottom: Float) -> Unit
) {
    val colors = LocalVmColors.current

    var cropLeft by remember { mutableFloatStateOf(0.06f) }
    var cropTop by remember { mutableFloatStateOf(0.06f) }
    var cropRight by remember { mutableFloatStateOf(0.94f) }
    var cropBottom by remember { mutableFloatStateOf(0.94f) }
    var activeZone by remember { mutableStateOf(CropDragZone.NONE) }

    val orientedW = if (rotationDeg % 180 == 0) sourceWidthPx else sourceHeightPx
    val orientedH = if (rotationDeg % 180 == 0) sourceHeightPx else sourceWidthPx
    val imgRatio = (previewBitmap.width.toFloat() / previewBitmap.height.toFloat().coerceAtLeast(1f)).let {
        if (rotationDeg % 180 == 0) it else 1f / it
    }
    val estW = (orientedW * (cropRight - cropLeft)).roundToInt().coerceAtLeast(1)
    val estH = (orientedH * (cropBottom - cropTop)).roundToInt().coerceAtLeast(1)

    fun fitToRatio(targetRatio: Float) {
        if (imgRatio > targetRatio) {
            val wFrac = (targetRatio / imgRatio).coerceIn(0.16f, 1f)
            cropLeft = (1f - wFrac) / 2f
            cropRight = 1f - cropLeft
            cropTop = 0f
            cropBottom = 1f
        } else {
            val hFrac = (imgRatio / targetRatio).coerceIn(0.16f, 1f)
            cropTop = (1f - hFrac) / 2f
            cropBottom = 1f - cropTop
            cropLeft = 0f
            cropRight = 1f
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = colors.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Clean, calm Snapseed-style Top Bar: [×]   [W × H px]   [✓]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VmDimens.space2, vertical = VmDimens.space2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.photo_edit_crop_cancel),
                            tint = colors.textPrimary
                        )
                    }
                    Text(
                        text = "$estW × $estH px",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = 0.14f))
                            .clickable { onApply(cropLeft, cropTop, cropRight, cropBottom) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = stringResource(R.string.photo_edit_crop_apply),
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Unclipped dark studio crop stage with white L-shaped corner brackets
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF101216))
                        .padding(horizontal = 22.dp, vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BoxWithConstraints(modifier = Modifier.aspectRatio(imgRatio)) {
                        val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                        val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                        val minSpan = 0.14f
                        val accentColor = colors.primary

                        Image(
                            bitmap = previewBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            colorFilter = colorFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    rotationZ = rotationDeg.toFloat()
                                    scaleX = if (flipH) -1f else 1f
                                    scaleY = if (flipV) -1f else 1f
                                }
                        )

                        ComposeCanvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(boxW, boxH) {
                                    val hitPx = 68f
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val lx = cropLeft * boxW
                                            val rx = cropRight * boxW
                                            val ty = cropTop * boxH
                                            val by = cropBottom * boxH
                                            activeZone = when {
                                                abs(start.x - lx) < hitPx && abs(start.y - ty) < hitPx -> CropDragZone.TL
                                                abs(start.x - rx) < hitPx && abs(start.y - ty) < hitPx -> CropDragZone.TR
                                                abs(start.x - lx) < hitPx && abs(start.y - by) < hitPx -> CropDragZone.BL
                                                abs(start.x - rx) < hitPx && abs(start.y - by) < hitPx -> CropDragZone.BR
                                                start.x in lx..rx && start.y in ty..by -> CropDragZone.MOVE
                                                else -> CropDragZone.NONE
                                            }
                                        },
                                        onDragEnd = { activeZone = CropDragZone.NONE },
                                        onDragCancel = { activeZone = CropDragZone.NONE },
                                        onDrag = { change, drag ->
                                            val dx = drag.x / boxW
                                            val dy = drag.y / boxH
                                            when (activeZone) {
                                                CropDragZone.TL -> {
                                                    change.consume()
                                                    cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSpan)
                                                    cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSpan)
                                                }
                                                CropDragZone.TR -> {
                                                    change.consume()
                                                    cropRight = (cropRight + dx).coerceIn(cropLeft + minSpan, 1f)
                                                    cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSpan)
                                                }
                                                CropDragZone.BL -> {
                                                    change.consume()
                                                    cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSpan)
                                                    cropBottom = (cropBottom + dy).coerceIn(cropTop + minSpan, 1f)
                                                }
                                                CropDragZone.BR -> {
                                                    change.consume()
                                                    cropRight = (cropRight + dx).coerceIn(cropLeft + minSpan, 1f)
                                                    cropBottom = (cropBottom + dy).coerceIn(cropTop + minSpan, 1f)
                                                }
                                                CropDragZone.MOVE -> {
                                                    change.consume()
                                                    val w = cropRight - cropLeft
                                                    val h = cropBottom - cropTop
                                                    val nl = (cropLeft + dx).coerceIn(0f, 1f - w)
                                                    val nt = (cropTop + dy).coerceIn(0f, 1f - h)
                                                    cropLeft = nl
                                                    cropTop = nt
                                                    cropRight = nl + w
                                                    cropBottom = nt + h
                                                }
                                                CropDragZone.NONE -> Unit
                                            }
                                        }
                                    )
                                }
                        ) {
                            val l = cropLeft * size.width
                            val t = cropTop * size.height
                            val r = cropRight * size.width
                            val b = cropBottom * size.height
                            val scrim = Color.Black.copy(alpha = 0.56f)

                            drawRect(scrim, Offset.Zero, Size(size.width, t))
                            drawRect(scrim, Offset(0f, b), Size(size.width, size.height - b))
                            drawRect(scrim, Offset(0f, t), Size(l, b - t))
                            drawRect(scrim, Offset(r, t), Size(size.width - r, b - t))

                            drawRect(
                                color = Color.White.copy(alpha = 0.9f),
                                topLeft = Offset(l, t),
                                size = Size(r - l, b - t),
                                style = Stroke(width = 2.5f)
                            )

                            val gridC = Color.White.copy(alpha = 0.35f)
                            val cw = (r - l) / 3f
                            val ch = (b - t) / 3f
                            drawLine(gridC, Offset(l + cw, t), Offset(l + cw, b), 1.2f)
                            drawLine(gridC, Offset(l + cw * 2, t), Offset(l + cw * 2, b), 1.2f)
                            drawLine(gridC, Offset(l, t + ch), Offset(r, t + ch), 1.2f)
                            drawLine(gridC, Offset(l, t + ch * 2), Offset(r, t + ch * 2), 1.2f)

                            val arm = minOf(36f, (r - l) * 0.28f, (b - t) * 0.28f)
                            val sw = 7.5f
                            val bc = Color.White
                            drawLine(bc, Offset(l, t), Offset(l + arm, t), sw, StrokeCap.Square)
                            drawLine(bc, Offset(l, t), Offset(l, t + arm), sw, StrokeCap.Square)
                            drawLine(bc, Offset(r - arm, t), Offset(r, t), sw, StrokeCap.Square)
                            drawLine(bc, Offset(r, t), Offset(r, t + arm), sw, StrokeCap.Square)
                            drawLine(bc, Offset(l, b), Offset(l + arm, b), sw, StrokeCap.Square)
                            drawLine(bc, Offset(l, b - arm), Offset(l, b), sw, StrokeCap.Square)
                            drawLine(bc, Offset(r - arm, b), Offset(r, b), sw, StrokeCap.Square)
                            drawLine(bc, Offset(r, b - arm), Offset(r, b), sw, StrokeCap.Square)

                            if (activeZone != CropDragZone.NONE && activeZone != CropDragZone.MOVE) {
                                val pt = when (activeZone) {
                                    CropDragZone.TL -> Offset(l, t)
                                    CropDragZone.TR -> Offset(r, t)
                                    CropDragZone.BL -> Offset(l, b)
                                    CropDragZone.BR -> Offset(r, b)
                                    else -> Offset.Zero
                                }
                                drawCircle(accentColor.copy(alpha = 0.45f), radius = 18f, center = pt)
                            }
                        }
                    }
                }

                // Single slim ratio chip strip (zero giant Cancel/Apply pills!)
                Surface(
                    color = colors.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = VmDimens.space4, vertical = VmDimens.space3),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            null to stringResource(R.string.photo_edit_free_crop),
                            1f to "1:1",
                            (35f / 45f) to stringResource(R.string.photo_edit_crop_passport),
                            3f to stringResource(R.string.photo_edit_crop_sign)
                        ).forEach { (ratio, label) ->
                            VmEditorChip(
                                label = label,
                                selected = false,
                                onClick = {
                                    if (ratio == null) {
                                        cropLeft = 0.04f; cropTop = 0.04f
                                        cropRight = 0.96f; cropBottom = 0.96f
                                    } else {
                                        fitToRatio(ratio)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Helper to slice a [Bitmap] using normalized crop coordinates (0..1).
 */
internal fun cropBitmapNormalized(
    source: Bitmap,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float
): Bitmap {
    val x = (left.coerceIn(0f, 0.95f) * source.width).roundToInt()
    val y = (top.coerceIn(0f, 0.95f) * source.height).roundToInt()
    val cw = ((right.coerceIn(0.05f, 1f) - left.coerceIn(0f, 0.95f)) * source.width).roundToInt().coerceIn(1, source.width - x)
    val ch = ((bottom.coerceIn(0.05f, 1f) - top.coerceIn(0f, 0.95f)) * source.height).roundToInt().coerceIn(1, source.height - y)
    return Bitmap.createBitmap(source, x, y, cw, ch)
}
