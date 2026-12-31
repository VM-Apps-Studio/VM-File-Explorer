package com.vm.fileexplorer.feature.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropLandscape
import androidx.compose.material.icons.outlined.CropPortrait
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.components.VmSwitch
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class EditTab { TRANSFORM, ADJUST, EXPORT, PRINT }

private enum class CropPreset(val ratio: Float?, val labelRes: Int) {
    ORIGINAL(null, R.string.photo_edit_crop_original),
    SQUARE(1f, R.string.photo_edit_crop_1_1),
    PASSPORT(35f / 45f, R.string.photo_edit_crop_passport),
    SIGNATURE(3f / 1f, R.string.photo_edit_crop_sign),
    RATIO_4_3(4f / 3f, R.string.photo_edit_crop_4_3),
    RATIO_16_9(16f / 9f, R.string.photo_edit_crop_16_9)
}

private enum class DragZone { NONE, TL, TR, BL, BR, MOVE }

/**
 * Cumulative normalized crop rectangle stored in memory (0..1 relative to the original source)
 * so Apply Crop updates the preview & all tabs immediately with ZERO disk writes until final Save.
 */
private data class NormRect(val left: Float = 0f, val top: Float = 0f, val right: Float = 1f, val bottom: Float = 1f) {
    val width: Float get() = (right - left).coerceAtLeast(0.01f)
    val height: Float get() = (bottom - top).coerceAtLeast(0.01f)
    val isFull: Boolean get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f
}

@Composable
fun PhotoQuickEditDialog(
    sourcePath: String,
    previewBitmap: ImageBitmap,
    onDismiss: () -> Unit,
    onSaved: (File) -> Unit,
    onError: () -> Unit
) {
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val defaultFormat = remember(sourcePath) {
        when (File(sourcePath).extension.lowercase()) {
            "png" -> ExportFormat.PNG
            "webp" -> ExportFormat.WEBP
            else -> ExportFormat.JPG
        }
    }

    val srcDims = remember(sourcePath) {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourcePath, opts)
        (opts.outWidth.coerceAtLeast(1)) to (opts.outHeight.coerceAtLeast(1))
    }

    // Working image preview kept purely in memory for real non-destructive Crop -> Apply!
    var baseWorkingBmp by remember(previewBitmap) { mutableStateOf(previewBitmap) }
    var appliedCrop by remember { mutableStateOf(NormRect()) }
    var appliedTransformBmp by remember { mutableStateOf<Bitmap?>(null) }

    var activeTab by remember { mutableStateOf(EditTab.TRANSFORM) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var flipH by remember { mutableStateOf(false) }
    var flipV by remember { mutableStateOf(false) }
    var cropPreset by remember { mutableStateOf(CropPreset.ORIGINAL) }

    // Interactive free-crop session state (active only while adjusting crop box)
    var showFreeCrop by remember { mutableStateOf(false) }
    var cropLeft by remember { mutableFloatStateOf(0.06f) }
    var cropTop by remember { mutableFloatStateOf(0.06f) }
    var cropRight by remember { mutableFloatStateOf(0.94f) }
    var cropBottom by remember { mutableFloatStateOf(0.94f) }
    var activeDragZone by remember { mutableStateOf(DragZone.NONE) }

    // Adjust controls
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }

    // Export / Form controls
    var exportFormat by remember(defaultFormat) { mutableStateOf(defaultFormat) }
    var quality by remember { mutableFloatStateOf(90f) }
    var targetKb by remember { mutableStateOf<Int?>(null) }
    var maxEdgePx by remember { mutableIntStateOf(0) }
    var useCustomPx by remember { mutableStateOf(false) }
    var lockRatio by remember { mutableStateOf(true) }
    var customWText by remember { mutableStateOf(srcDims.first.toString()) }
    var customHText by remember { mutableStateOf(srcDims.second.toString()) }
    var dpi by remember { mutableIntStateOf(0) }

    // Dynamic Print Sheet controls (ALL standard paper sizes + passport variations!)
    var printPageSpec by remember { mutableStateOf(PageSizeSpec.A4) }
    var printLandscape by remember { mutableStateOf(false) }
    var passportSpec by remember { mutableStateOf(PassportSizeSpec.INDIA_35X45) }
    var printRows by remember { mutableIntStateOf(2) }
    var printCols by remember { mutableIntStateOf(5) }
    var showCutBorder by remember { mutableStateOf(true) }
    var showCanvasStudio by remember { mutableStateOf(false) }

    var saving by remember { mutableStateOf(false) }

    val colorMatrix = remember(brightness, contrast, saturation) {
        buildAdjustmentMatrix(brightness, contrast, saturation)
    }
    val composeFilter = remember(colorMatrix) {
        ColorFilter.colorMatrix(
            androidx.compose.ui.graphics.ColorMatrix(colorMatrix.array)
        )
    }

    // Current working pixel dimensions (reflecting applied crop + rotation)
    val workingDims = remember(srcDims, appliedCrop, rotationDeg, cropPreset, appliedTransformBmp) {
        val baked = appliedTransformBmp
        if (baked != null) {
            val w = baked.width
            val h = baked.height
            if (rotationDeg % 180 == 0) w to h else h to w
        } else {
            val w = (srcDims.first * appliedCrop.width).roundToInt().coerceAtLeast(1)
            val h = (srcDims.second * appliedCrop.height).roundToInt().coerceAtLeast(1)
            if (rotationDeg % 180 == 0) w to h else h to w
        }
    }

    val effectiveRatio = remember(workingDims, cropPreset) {
        cropPreset.ratio ?: (workingDims.first.toFloat() / workingDims.second.toFloat().coerceAtLeast(1f))
    }

    // Current live preview bitmap (after applied crop + rotation/flip — zero disk write!)
    val displayPreview = remember(baseWorkingBmp, appliedTransformBmp) {
        appliedTransformBmp?.asImageBitmap() ?: baseWorkingBmp
    }

    // Apply current Free Crop box directly to in-memory working bitmap!
    fun applyFreeCrop() {
        val cropNorm = NormRect(cropLeft, cropTop, cropRight, cropBottom)
        scope.launch {
            val newBmp = withContext(Dispatchers.IO) {
                val base = appliedTransformBmp ?: renderTransformedBitmap(
                    sourcePath = sourcePath,
                    rotationDeg = rotationDeg,
                    flipH = flipH,
                    flipV = flipV,
                    cropRatio = null,
                    brightness = 0f,
                    contrast = 1f,
                    saturation = 1f
                ) ?: return@withContext null

                // Bake current rotation/flip first if not yet baked
                val oriented = if (appliedTransformBmp != null && (rotationDeg != 0 || flipH || flipV)) {
                    val mtx = Matrix().apply {
                        postRotate(rotationDeg.toFloat())
                        postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
                    }
                    Bitmap.createBitmap(base, 0, 0, base.width, base.height, mtx, true)
                } else {
                    base
                }

                val x = (cropNorm.left.coerceIn(0f, 0.95f) * oriented.width).roundToInt()
                val y = (cropNorm.top.coerceIn(0f, 0.95f) * oriented.height).roundToInt()
                val cw = (cropNorm.width * oriented.width).roundToInt().coerceIn(1, oriented.width - x)
                val ch = (cropNorm.height * oriented.height).roundToInt().coerceIn(1, oriented.height - y)
                val cropped = Bitmap.createBitmap(oriented, x, y, cw, ch)
                if (oriented !== base && oriented !== cropped) oriented.recycle()
                cropped
            }
            if (newBmp != null) {
                appliedTransformBmp = newBmp
                rotationDeg = 0
                flipH = false
                flipV = false
                cropPreset = CropPreset.ORIGINAL
                appliedCrop = cropNorm
                customWText = newBmp.width.toString()
                customHText = newBmp.height.toString()
                showFreeCrop = false
            }
        }
    }

    fun fitCropBoxToRatio(targetRatio: Float) {
        val imgRatio = displayPreview.width.toFloat() / displayPreview.height.toFloat().coerceAtLeast(1f)
        val orientedRatio = if (rotationDeg % 180 == 0) imgRatio else 1f / imgRatio
        if (orientedRatio > targetRatio) {
            val wFrac = (targetRatio / orientedRatio).coerceIn(0.16f, 1f)
            cropLeft = (1f - wFrac) / 2f
            cropRight = 1f - cropLeft
            cropTop = 0f
            cropBottom = 1f
        } else {
            val hFrac = (orientedRatio / targetRatio).coerceIn(0.16f, 1f)
            cropTop = (1f - hFrac) / 2f
            cropBottom = 1f - cropTop
            cropLeft = 0f
            cropRight = 1f
        }
    }

    fun triggerPrintSave(asPdf: Boolean) {
        saving = true
        scope.launch {
            val savedFile = withContext(Dispatchers.IO) {
                savePhotoPrintSheet(
                    context = context,
                    sourcePath = sourcePath,
                    bakedBitmap = appliedTransformBmp,
                    rotationDeg = rotationDeg,
                    flipH = flipH,
                    flipV = flipV,
                    cropRatio = cropPreset.ratio,
                    brightness = brightness,
                    contrast = contrast,
                    saturation = saturation,
                    pageSpec = printPageSpec,
                    landscape = printLandscape,
                    passportSpec = passportSpec,
                    rows = printRows,
                    cols = printCols,
                    showCutBorder = showCutBorder,
                    asPdf = asPdf
                )
            }
            saving = false
            if (savedFile != null) onSaved(savedFile) else onError()
        }
    }

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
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
                // Sleek Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VmDimens.space2, vertical = VmDimens.space2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(enabled = !saving, onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = null, tint = colors.textPrimary)
                    }
                    Text(
                        text = stringResource(R.string.photo_edit_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = !saving,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        onClick = {
                            appliedTransformBmp = null
                            appliedCrop = NormRect()
                            rotationDeg = 0
                            flipH = false
                            flipV = false
                            cropPreset = CropPreset.ORIGINAL
                            showFreeCrop = false
                            brightness = 0f
                            contrast = 1f
                            saturation = 1f
                            exportFormat = defaultFormat
                            quality = 90f
                            targetKb = null
                            maxEdgePx = 0
                            useCustomPx = false
                            customWText = srcDims.first.toString()
                            customHText = srcDims.second.toString()
                            dpi = 0
                            printPageSpec = PageSizeSpec.A4
                            printLandscape = false
                            passportSpec = PassportSizeSpec.INDIA_35X45
                            printRows = 2
                            printCols = 5
                            showCutBorder = true
                        }
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.photo_edit_reset), style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        enabled = !saving && !showFreeCrop,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp),
                        onClick = {
                            if (activeTab == EditTab.PRINT) {
                                triggerPrintSave(asPdf = false)
                                return@Button
                            }
                            saving = true
                            val customW = if (useCustomPx) customWText.toIntOrNull()?.coerceIn(16, 6000) else null
                            val customH = if (useCustomPx) customHText.toIntOrNull()?.coerceIn(16, 6000) else null
                            scope.launch {
                                val savedFile = withContext(Dispatchers.IO) {
                                    saveEditedPhoto(
                                        context = context,
                                        sourcePath = sourcePath,
                                        bakedBitmap = appliedTransformBmp,
                                        rotationDeg = rotationDeg,
                                        flipH = flipH,
                                        flipV = flipV,
                                        cropRatio = cropPreset.ratio,
                                        brightness = brightness,
                                        contrast = contrast,
                                        saturation = saturation,
                                        format = exportFormat,
                                        quality = quality.toInt().coerceIn(15, 100),
                                        maxEdgePx = if (useCustomPx) 0 else maxEdgePx,
                                        customWidthPx = customW,
                                        customHeightPx = customH,
                                        targetKb = targetKb,
                                        dpi = dpi
                                    )
                                }
                                saving = false
                                if (savedFile != null) onSaved(savedFile) else onError()
                            }
                        }
                    ) {
                        if (saving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = colors.onPrimary
                            )
                        } else {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (activeTab == EditTab.PRINT) {
                                "${printPageSpec.label} JPG"
                            } else {
                                stringResource(R.string.photo_edit_save)
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Live Preview Stage
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF101216))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (activeTab == EditTab.PRINT) {
                        DynamicPrintPreviewSheet(
                            previewBitmap = displayPreview,
                            rotationDeg = rotationDeg,
                            flipH = flipH,
                            flipV = flipV,
                            colorFilter = composeFilter,
                            pageSpec = printPageSpec,
                            landscape = printLandscape,
                            passportSpec = passportSpec,
                            rows = printRows,
                            cols = printCols,
                            showCutBorder = showCutBorder
                        )
                    } else if (activeTab == EditTab.TRANSFORM && showFreeCrop) {
                        val imgRatio = (displayPreview.width.toFloat() / displayPreview.height.toFloat().coerceAtLeast(1f)).let {
                            if (rotationDeg % 180 == 0) it else 1f / it
                        }
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            // Live crop dimension readout badge
                            val estW = (workingDims.first * (cropRight - cropLeft)).roundToInt().coerceAtLeast(1)
                            val estH = (workingDims.second * (cropBottom - cropTop)).roundToInt().coerceAtLeast(1)
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "$estW × $estH px",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))

                            // Unclipped crop stage so L-shaped corner handles NEVER get cut off!
                            BoxWithConstraints(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .aspectRatio(imgRatio)
                            ) {
                                val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                                val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                                val minSpan = 0.14f
                                val accentColor = colors.primary

                                Image(
                                    bitmap = displayPreview,
                                    contentDescription = null,
                                    contentScale = ContentScale.FillBounds,
                                    colorFilter = composeFilter,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            rotationZ = rotationDeg.toFloat()
                                            scaleX = if (flipH) -1f else 1f
                                            scaleY = if (flipV) -1f else 1f
                                        }
                                )

                                // Single unified gesture surface: corners resize, inside box moves!
                                ComposeCanvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(boxW, boxH) {
                                            val hitPx = 64f
                                            detectDragGestures(
                                                onDragStart = { start ->
                                                    val lx = cropLeft * boxW
                                                    val rx = cropRight * boxW
                                                    val ty = cropTop * boxH
                                                    val by = cropBottom * boxH
                                                    activeDragZone = when {
                                                        abs(start.x - lx) < hitPx && abs(start.y - ty) < hitPx -> DragZone.TL
                                                        abs(start.x - rx) < hitPx && abs(start.y - ty) < hitPx -> DragZone.TR
                                                        abs(start.x - lx) < hitPx && abs(start.y - by) < hitPx -> DragZone.BL
                                                        abs(start.x - rx) < hitPx && abs(start.y - by) < hitPx -> DragZone.BR
                                                        start.x in lx..rx && start.y in ty..by -> DragZone.MOVE
                                                        else -> DragZone.NONE
                                                    }
                                                },
                                                onDragEnd = { activeDragZone = DragZone.NONE },
                                                onDragCancel = { activeDragZone = DragZone.NONE },
                                                onDrag = { change, drag ->
                                                    val dx = drag.x / boxW
                                                    val dy = drag.y / boxH
                                                    when (activeDragZone) {
                                                        DragZone.TL -> {
                                                            change.consume()
                                                            cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSpan)
                                                            cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSpan)
                                                        }
                                                        DragZone.TR -> {
                                                            change.consume()
                                                            cropRight = (cropRight + dx).coerceIn(cropLeft + minSpan, 1f)
                                                            cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSpan)
                                                        }
                                                        DragZone.BL -> {
                                                            change.consume()
                                                            cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSpan)
                                                            cropBottom = (cropBottom + dy).coerceIn(cropTop + minSpan, 1f)
                                                        }
                                                        DragZone.BR -> {
                                                            change.consume()
                                                            cropRight = (cropRight + dx).coerceIn(cropLeft + minSpan, 1f)
                                                            cropBottom = (cropBottom + dy).coerceIn(cropTop + minSpan, 1f)
                                                        }
                                                        DragZone.MOVE -> {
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
                                                        DragZone.NONE -> Unit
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

                                    // Outside dim scrim
                                    drawRect(scrim, Offset.Zero, Size(size.width, t))
                                    drawRect(scrim, Offset(0f, b), Size(size.width, size.height - b))
                                    drawRect(scrim, Offset(0f, t), Size(l, b - t))
                                    drawRect(scrim, Offset(r, t), Size(size.width - r, b - t))

                                    // Crisp hairline border
                                    drawRect(
                                        color = Color.White.copy(alpha = 0.9f),
                                        topLeft = Offset(l, t),
                                        size = Size(r - l, b - t),
                                        style = Stroke(width = 2.5f)
                                    )

                                    // Subtle rule-of-thirds grid
                                    val gridC = Color.White.copy(alpha = 0.35f)
                                    val cw = (r - l) / 3f
                                    val ch = (b - t) / 3f
                                    drawLine(gridC, Offset(l + cw, t), Offset(l + cw, b), 1.2f)
                                    drawLine(gridC, Offset(l + cw * 2, t), Offset(l + cw * 2, b), 1.2f)
                                    drawLine(gridC, Offset(l, t + ch), Offset(r, t + ch), 1.2f)
                                    drawLine(gridC, Offset(l, t + ch * 2), Offset(r, t + ch * 2), 1.2f)

                                    // Snapseed / Google Photos style crisp L-shaped corner brackets
                                    val arm = minOf(36f, (r - l) * 0.28f, (b - t) * 0.28f)
                                    val sw = 7.5f
                                    val bc = Color.White
                                    // Top-Left
                                    drawLine(bc, Offset(l, t), Offset(l + arm, t), sw, StrokeCap.Square)
                                    drawLine(bc, Offset(l, t), Offset(l, t + arm), sw, StrokeCap.Square)
                                    // Top-Right
                                    drawLine(bc, Offset(r - arm, t), Offset(r, t), sw, StrokeCap.Square)
                                    drawLine(bc, Offset(r, t), Offset(r, t + arm), sw, StrokeCap.Square)
                                    // Bottom-Left
                                    drawLine(bc, Offset(l, b), Offset(l + arm, b), sw, StrokeCap.Square)
                                    drawLine(bc, Offset(l, b - arm), Offset(l, b), sw, StrokeCap.Square)
                                    // Bottom-Right
                                    drawLine(bc, Offset(r - arm, b), Offset(r, b), sw, StrokeCap.Square)
                                    drawLine(bc, Offset(r, b - arm), Offset(r, b), sw, StrokeCap.Square)

                                    // Active corner highlight dot while dragging
                                    if (activeDragZone != DragZone.NONE && activeDragZone != DragZone.MOVE) {
                                        val pt = when (activeDragZone) {
                                            DragZone.TL -> Offset(l, t)
                                            DragZone.TR -> Offset(r, t)
                                            DragZone.BL -> Offset(l, b)
                                            DragZone.BR -> Offset(r, b)
                                            else -> Offset.Zero
                                        }
                                        drawCircle(accentColor.copy(alpha = 0.45f), radius = 18f, center = pt)
                                    }
                                }
                            }
                        }
                    } else {
                        val cropRatio = cropPreset.ratio
                        val previewMod = Modifier
                            .then(if (cropRatio != null) Modifier.aspectRatio(cropRatio) else Modifier.fillMaxSize())
                            .clip(RoundedCornerShape(8.dp))
                            .graphicsLayer {
                                rotationZ = rotationDeg.toFloat()
                                scaleX = if (flipH) -1f else 1f
                                scaleY = if (flipV) -1f else 1f
                            }
                        Image(
                            bitmap = displayPreview,
                            contentDescription = null,
                            contentScale = if (cropRatio != null) ContentScale.Crop else ContentScale.Fit,
                            colorFilter = composeFilter,
                            modifier = previewMod
                        )
                    }
                }

                // Bottom Control Dock
                Surface(
                    color = colors.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = VmDimens.space4, vertical = VmDimens.space3),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VmEditorTabStrip(
                            items = listOf(
                                Triple(EditTab.TRANSFORM, stringResource(R.string.photo_edit_tab_transform), null),
                                Triple(EditTab.ADJUST, stringResource(R.string.photo_edit_tab_adjust), null),
                                Triple(EditTab.EXPORT, stringResource(R.string.photo_edit_tab_export), null),
                                Triple(EditTab.PRINT, stringResource(R.string.photo_edit_tab_print), null)
                            ),
                            selected = activeTab,
                            onSelect = {
                                if (it != EditTab.TRANSFORM) showFreeCrop = false
                                activeTab = it
                            }
                        )

                        when (activeTab) {
                            EditTab.TRANSFORM -> {
                                if (showFreeCrop) {
                                    // Dedicated clean Crop Action Bar: Cancel | Apply crop (in-memory, zero file saved yet!)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = colors.surfaceVariant.copy(alpha = 0.55f),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { showFreeCrop = false }
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Outlined.Close, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text(stringResource(R.string.photo_edit_crop_cancel), style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                                            }
                                        }
                                        Button(
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp),
                                            onClick = { applyFreeCrop() }
                                        ) {
                                            Icon(Icons.Outlined.Check, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text(stringResource(R.string.photo_edit_crop_apply), style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                    // Quick ratio helpers inside Free Crop mode
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(
                                            null to stringResource(R.string.photo_edit_free_crop),
                                            1f to "1:1",
                                            (35f / 45f) to stringResource(R.string.photo_edit_crop_passport),
                                            3f to stringResource(R.string.photo_edit_crop_sign)
                                        ).forEach { (r, label) ->
                                            VmEditorChip(
                                                label = label,
                                                selected = false,
                                                onClick = {
                                                    if (r == null) {
                                                        cropLeft = 0.05f; cropTop = 0.05f
                                                        cropRight = 0.95f; cropBottom = 0.95f
                                                    } else {
                                                        fitCropBoxToRatio(r)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        VmEditorActionTile(
                                            icon = Icons.AutoMirrored.Outlined.RotateLeft,
                                            label = stringResource(R.string.photo_edit_short_left),
                                            onClick = { rotationDeg = (rotationDeg + 270) % 360 },
                                            modifier = Modifier.weight(1f)
                                        )
                                        VmEditorActionTile(
                                            icon = Icons.AutoMirrored.Outlined.RotateRight,
                                            label = stringResource(R.string.photo_edit_short_right),
                                            onClick = { rotationDeg = (rotationDeg + 90) % 360 },
                                            modifier = Modifier.weight(1f)
                                        )
                                        VmEditorActionTile(
                                            icon = Icons.Outlined.Flip,
                                            label = stringResource(R.string.photo_edit_short_flip_h),
                                            active = flipH,
                                            onClick = { flipH = !flipH },
                                            modifier = Modifier.weight(1f)
                                        )
                                        VmEditorActionTile(
                                            icon = Icons.Outlined.Flip,
                                            label = stringResource(R.string.photo_edit_short_flip_v),
                                            active = flipV,
                                            iconRotationDeg = 90f,
                                            onClick = { flipV = !flipV },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(CropPreset.ORIGINAL, CropPreset.SQUARE, CropPreset.PASSPORT).forEach { preset ->
                                            VmEditorChip(
                                                label = stringResource(preset.labelRes),
                                                selected = cropPreset == preset,
                                                onClick = { cropPreset = preset },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(CropPreset.SIGNATURE, CropPreset.RATIO_4_3, CropPreset.RATIO_16_9).forEach { preset ->
                                            VmEditorChip(
                                                label = stringResource(preset.labelRes),
                                                selected = cropPreset == preset,
                                                onClick = { cropPreset = preset },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        VmEditorChip(
                                            label = stringResource(R.string.photo_edit_free_crop),
                                            selected = false,
                                            onClick = {
                                                cropLeft = 0.06f; cropTop = 0.06f
                                                cropRight = 0.94f; cropBottom = 0.94f
                                                showFreeCrop = true
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            EditTab.ADJUST -> {
                                VmEditorSliderRow(
                                    label = stringResource(R.string.photo_edit_brightness),
                                    valueText = "${brightness.toInt()}",
                                    value = brightness,
                                    range = -80f..80f,
                                    onChange = { brightness = it }
                                )
                                VmEditorSliderRow(
                                    label = stringResource(R.string.photo_edit_contrast),
                                    valueText = "${(contrast * 100).toInt()}%",
                                    value = contrast,
                                    range = 0.5f..1.8f,
                                    onChange = { contrast = it }
                                )
                                VmEditorSliderRow(
                                    label = stringResource(R.string.photo_edit_saturation),
                                    valueText = "${(saturation * 100).toInt()}%",
                                    value = saturation,
                                    range = 0f..2f,
                                    onChange = { saturation = it }
                                )
                            }

                            EditTab.EXPORT -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ExportFormat.entries.forEach { fmt ->
                                        VmEditorChip(
                                            label = fmt.label,
                                            selected = exportFormat == fmt,
                                            onClick = { exportFormat = fmt },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                if (exportFormat.supportsQuality) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(
                                            null to stringResource(R.string.photo_edit_kb_auto),
                                            20 to "≤20K",
                                            50 to "≤50K",
                                            100 to "≤100K",
                                            200 to "≤200K"
                                        ).forEach { (kb, label) ->
                                            VmEditorChip(
                                                label = label,
                                                selected = targetKb == kb,
                                                onClick = { targetKb = kb },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    if (targetKb == null) {
                                        VmEditorSliderRow(
                                            label = "${exportFormat.label} • ${stringResource(R.string.photo_edit_quality_short)}",
                                            valueText = "${quality.toInt()}%",
                                            value = quality,
                                            range = 40f..100f,
                                            onChange = { quality = it }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(0 to "Orig", 1920 to "1920", 1280 to "1280", 800 to "800").forEach { (edge, label) ->
                                        VmEditorChip(
                                            label = label,
                                            selected = !useCustomPx && maxEdgePx == edge,
                                            onClick = {
                                                useCustomPx = false
                                                maxEdgePx = edge
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    VmEditorChip(
                                        label = stringResource(R.string.photo_edit_custom_px),
                                        selected = useCustomPx,
                                        onClick = {
                                            useCustomPx = true
                                            val w = workingDims.first
                                            customWText = w.toString()
                                            customHText = (w / effectiveRatio).roundToInt().coerceAtLeast(16).toString()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (useCustomPx) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CompactPxField(
                                            label = "W (px)",
                                            value = customWText,
                                            onValueChange = { raw ->
                                                val digits = raw.filter { it.isDigit() }.take(4)
                                                customWText = digits
                                                val w = digits.toIntOrNull()
                                                if (lockRatio && w != null && w > 0) {
                                                    customHText = (w / effectiveRatio).roundToInt().coerceAtLeast(1).toString()
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { lockRatio = !lockRatio },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (lockRatio) Icons.Outlined.Link else Icons.Outlined.LinkOff,
                                                contentDescription = null,
                                                tint = if (lockRatio) colors.primary else colors.textSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        CompactPxField(
                                            label = "H (px)",
                                            value = customHText,
                                            onValueChange = { raw ->
                                                val digits = raw.filter { it.isDigit() }.take(4)
                                                customHText = digits
                                                val h = digits.toIntOrNull()
                                                if (lockRatio && h != null && h > 0) {
                                                    customWText = (h * effectiveRatio).roundToInt().coerceAtLeast(1).toString()
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                if (exportFormat != ExportFormat.WEBP) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(0 to "DPI: Orig", 72 to "72", 150 to "150", 200 to "200", 300 to "300").forEach { (d, lbl) ->
                                            VmEditorChip(
                                                label = lbl,
                                                selected = dpi == d,
                                                onClick = { dpi = d },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                                val summaryParts = buildList {
                                    add(exportFormat.label)
                                    if (useCustomPx) {
                                        add("${customWText.ifBlank { "?" }}×${customHText.ifBlank { "?" }} px")
                                    } else if (maxEdgePx > 0) {
                                        add("max ${maxEdgePx} px")
                                    } else {
                                        add("${workingDims.first}×${workingDims.second} px")
                                    }
                                    if (exportFormat.supportsQuality && targetKb != null) add("≤ ${targetKb} KB")
                                    if (exportFormat != ExportFormat.WEBP && dpi > 0) add("$dpi DPI")
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.primary.copy(alpha = 0.08f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = summaryParts.joinToString("  •  "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }

                            EditTab.PRINT -> {
                                // 1. Dynamic Page Size Selector (A4, A5, Letter, Legal, 4x6, 5x7, 8x10, 1:1) + Orientation
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        PageSizeSpec.entries.forEach { spec ->
                                            VmEditorChip(
                                                label = spec.label,
                                                selected = printPageSpec == spec,
                                                onClick = { printPageSpec = spec },
                                                modifier = Modifier.width(60.dp)
                                            )
                                        }
                                    }
                                    if (!printPageSpec.isSquare) {
                                        IconButton(
                                            onClick = { printLandscape = !printLandscape },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (printLandscape) Icons.Outlined.CropLandscape else Icons.Outlined.CropPortrait,
                                                contentDescription = null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                    }
                                }
                                // 2. Passport Photo Size Variations (India 35x45, US 2x2", PAN 25x35, Stamp 20x25)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PassportSizeSpec.entries.forEach { ps ->
                                        VmEditorChip(
                                            label = ps.label,
                                            selected = passportSpec == ps,
                                            onClick = { passportSpec = ps },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                // 3. Rows / Lines (1..6)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.photo_edit_print_lines),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        modifier = Modifier.width(46.dp)
                                    )
                                    (1..6).forEach { r ->
                                        VmEditorChip(
                                            label = "$r",
                                            selected = printRows == r,
                                            onClick = { printRows = r },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                // 4. Columns / per row (2..6)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.photo_edit_print_cols),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        modifier = Modifier.width(46.dp)
                                    )
                                    (2..6).forEach { c ->
                                        VmEditorChip(
                                            label = "$c",
                                            selected = printCols == c,
                                            onClick = { printCols = c },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                // 5. Cut border + dynamic PDF export pill
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Outlined.GridOn, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = stringResource(R.string.photo_edit_cut_border),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    VmSwitch(checked = showCutBorder, onCheckedChange = { showCutBorder = it })
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = colors.primary.copy(alpha = 0.14f),
                                        border = BorderStroke(0.5.dp, colors.primary.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable(enabled = !saving) { triggerPrintSave(asPdf = true) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Outlined.PictureAsPdf, null, tint = colors.primary, modifier = Modifier.size(15.dp))
                                            Text(
                                                text = "${printPageSpec.label} PDF",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.primary
                                            )
                                        }
                                    }
                                }
                                // 6. Document Canvas Studio card
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = !saving) { showCanvasStudio = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.primary.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Outlined.DashboardCustomize, null, tint = colors.primary, modifier = Modifier.size(17.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(stringResource(R.string.canvas_title), style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                                            Text(
                                                text = stringResource(R.string.canvas_subtitle),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCanvasStudio) {
        CanvasCollageDialog(
            initialSourcePath = sourcePath,
            onDismiss = { showCanvasStudio = false },
            onSaved = { file ->
                showCanvasStudio = false
                onSaved(file)
            },
            onError = {
                showCanvasStudio = false
                onError()
            }
        )
    }
}

@Composable
private fun DynamicPrintPreviewSheet(
    previewBitmap: ImageBitmap,
    rotationDeg: Int,
    flipH: Boolean,
    flipV: Boolean,
    colorFilter: ColorFilter,
    pageSpec: PageSizeSpec,
    landscape: Boolean,
    passportSpec: PassportSizeSpec,
    rows: Int,
    cols: Int,
    showCutBorder: Boolean
) {
    val safeRows = rows.coerceIn(1, 6)
    val safeCols = cols.coerceIn(2, 6)
    val (pw, ph) = pageSpec.dimensions(landscape)
    Box(
        modifier = Modifier
            .aspectRatio(pw / ph)
            .shadow(10.dp, RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .background(Color.White)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            repeat(safeRows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    repeat(safeCols) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(passportSpec.aspectRatio)
                                .then(
                                    if (showCutBorder) Modifier.border(0.5.dp, Color(0xFFB8C0CC))
                                    else Modifier
                                )
                        ) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                colorFilter = colorFilter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        rotationZ = rotationDeg.toFloat()
                                        scaleX = if (flipH) -1f else 1f
                                        scaleY = if (flipV) -1f else 1f
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactPxField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.55f)),
        modifier = modifier.height(38.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                cursorBrush = SolidColor(colors.primary),
                textStyle = TextStyle(
                    color = colors.textPrimary,
                    fontSize = MaterialTheme.typography.labelLarge.fontSize,
                    fontWeight = FontWeight.SemiBold
                ),
                modifier = Modifier.width(56.dp)
            )
        }
    }
}

private fun buildAdjustmentMatrix(brightness: Float, contrast: Float, saturation: Float): ColorMatrix {
    val sat = ColorMatrix().apply { setSaturation(saturation) }
    val translate = (-0.5f * contrast + 0.5f) * 255f + brightness
    val bc = ColorMatrix(
        floatArrayOf(
            contrast, 0f, 0f, 0f, translate,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        )
    )
    return ColorMatrix().apply {
        postConcat(sat)
        postConcat(bc)
    }
}

private fun renderTransformedBitmap(
    sourcePath: String,
    bakedBitmap: Bitmap? = null,
    rotationDeg: Int,
    flipH: Boolean,
    flipV: Boolean,
    cropRatio: Float?,
    brightness: Float,
    contrast: Float,
    saturation: Float
): Bitmap? = runCatching {
    val raw: Bitmap
    val ownsRaw: Boolean
    if (bakedBitmap != null && !bakedBitmap.isRecycled) {
        raw = bakedBitmap
        ownsRaw = false
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourcePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sample = 1
        while (bounds.outWidth / sample > 3072 || bounds.outHeight / sample > 3072) sample *= 2
        raw = BitmapFactory.decodeFile(sourcePath, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return@runCatching null
        ownsRaw = true
    }

    val mtx = Matrix().apply {
        postRotate(rotationDeg.toFloat())
        postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
    }
    var working = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, mtx, true)
    if (ownsRaw && working !== raw) raw.recycle()

    if (cropRatio != null) {
        val w = working.width
        val h = working.height
        val curRatio = w.toFloat() / h.toFloat()
        val (cw, ch) = if (curRatio > cropRatio) {
            ((h * cropRatio).toInt().coerceIn(1, w)) to h
        } else {
            w to ((w / cropRatio).toInt().coerceIn(1, h))
        }
        val x = ((w - cw) / 2).coerceAtLeast(0)
        val y = ((h - ch) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(working, x, y, cw, ch)
        if (cropped !== working) working.recycle()
        working = cropped
    }

    val out = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(buildAdjustmentMatrix(brightness, contrast, saturation))
    }
    canvas.drawBitmap(working, 0f, 0f, paint)
    working.recycle()
    out
}.getOrNull()

private fun saveEditedPhoto(
    context: Context,
    sourcePath: String,
    bakedBitmap: Bitmap?,
    rotationDeg: Int,
    flipH: Boolean,
    flipV: Boolean,
    cropRatio: Float?,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    format: ExportFormat,
    quality: Int,
    maxEdgePx: Int,
    customWidthPx: Int?,
    customHeightPx: Int?,
    targetKb: Int?,
    dpi: Int
): File? = runCatching {
    val srcFile = File(sourcePath)
    if (!srcFile.exists()) return@runCatching null
    var out = renderTransformedBitmap(
        sourcePath = sourcePath,
        bakedBitmap = bakedBitmap,
        rotationDeg = rotationDeg,
        flipH = flipH,
        flipV = flipV,
        cropRatio = cropRatio,
        brightness = brightness,
        contrast = contrast,
        saturation = saturation
    ) ?: return@runCatching null

    if (customWidthPx != null && customHeightPx != null) {
        val scaled = Bitmap.createScaledBitmap(out, customWidthPx, customHeightPx, true)
        if (scaled !== out) out.recycle()
        out = scaled
    } else if (maxEdgePx > 0 && (out.width > maxEdgePx || out.height > maxEdgePx)) {
        val scale = maxEdgePx.toFloat() / maxOf(out.width, out.height).toFloat()
        val nw = (out.width * scale).toInt().coerceAtLeast(1)
        val nh = (out.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(out, nw, nh, true)
        if (scaled !== out) out.recycle()
        out = scaled
    }

    val bytes = PhotoExportUtils.compressWithOptions(
        bitmap = out,
        format = format,
        quality = quality,
        targetKb = targetKb,
        dpi = dpi
    )
    out.recycle()

    val parent = srcFile.parentFile ?: return@runCatching null
    val outFile = uniqueOutputFile(parent, srcFile.nameWithoutExtension, "edited", format.ext)
    PhotoExportUtils.saveBytesAndScan(context, outFile, bytes, format.mime)
}.getOrNull()

private fun savePhotoPrintSheet(
    context: Context,
    sourcePath: String,
    bakedBitmap: Bitmap?,
    rotationDeg: Int,
    flipH: Boolean,
    flipV: Boolean,
    cropRatio: Float?,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    pageSpec: PageSizeSpec,
    landscape: Boolean,
    passportSpec: PassportSizeSpec,
    rows: Int,
    cols: Int,
    showCutBorder: Boolean,
    asPdf: Boolean
): File? = runCatching {
    val srcFile = File(sourcePath)
    if (!srcFile.exists()) return@runCatching null
    val base = renderTransformedBitmap(
        sourcePath = sourcePath,
        bakedBitmap = bakedBitmap,
        rotationDeg = rotationDeg,
        flipH = flipH,
        flipV = flipV,
        cropRatio = cropRatio,
        brightness = brightness,
        contrast = contrast,
        saturation = saturation
    ) ?: return@runCatching null

    val sheet = PhotoExportUtils.renderPhotoPrintSheet(
        source = base,
        pageSpec = pageSpec,
        landscape = landscape,
        passportSpec = passportSpec,
        rows = rows,
        cols = cols,
        showCutBorder = showCutBorder,
        outputLongPx = 2480
    )
    base.recycle()

    val dir = PhotoExportUtils.getDefaultExportDir(isPdf = asPdf)
    val pageSlug = pageSpec.name.lowercase()
    val result = if (asPdf) {
        val (pdfW, pdfH) = pageSpec.pdfPoints(landscape)
        val outFile = uniqueOutputFile(dir, "${srcFile.nameWithoutExtension}_$pageSlug", "${rows}x${cols}", "pdf")
        PhotoExportUtils.saveBitmapAsPdf(context, sheet, outFile, pdfW, pdfH)
    } else {
        val outFile = uniqueOutputFile(dir, "${srcFile.nameWithoutExtension}_$pageSlug", "${rows}x${cols}", "jpg")
        val bytes = PhotoExportUtils.compressWithOptions(
            bitmap = sheet,
            format = ExportFormat.JPG,
            quality = 92,
            targetKb = null,
            dpi = 300
        )
        PhotoExportUtils.saveBytesAndScan(context, outFile, bytes, "image/jpeg")
    }
    sheet.recycle()
    result
}.getOrNull()
