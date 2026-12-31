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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Flip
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
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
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

    var activeTab by remember { mutableStateOf(EditTab.TRANSFORM) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var flipH by remember { mutableStateOf(false) }
    var flipV by remember { mutableStateOf(false) }
    var cropPreset by remember { mutableStateOf(CropPreset.ORIGINAL) }
    var cropLeft by remember { mutableFloatStateOf(0f) }
    var cropTop by remember { mutableFloatStateOf(0f) }
    var cropRight by remember { mutableFloatStateOf(1f) }
    var cropBottom by remember { mutableFloatStateOf(1f) }
    var showFreeCrop by remember { mutableStateOf(false) }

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

    // A4 Passport print sheet controls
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

    // Current effective aspect ratio after rotation + crop
    val effectiveRatio = remember(srcDims, rotationDeg, cropPreset) {
        cropPreset.ratio ?: run {
            val w = srcDims.first.toFloat()
            val h = srcDims.second.toFloat()
            if (rotationDeg % 180 == 0) w / h else h / w
        }
    }

    fun triggerPrintSave(asPdf: Boolean) {
        saving = true
        scope.launch {
            val savedFile = withContext(Dispatchers.IO) {
                saveA4PassportSheet(
                    context = context,
                    sourcePath = sourcePath,
                    rotationDeg = rotationDeg,
                    flipH = flipH,
                    flipV = flipV,
                    brightness = brightness,
                    contrast = contrast,
                    saturation = saturation,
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
                            rotationDeg = 0
                            flipH = false
                            flipV = false
                            cropPreset = CropPreset.ORIGINAL
                            cropLeft = 0f; cropTop = 0f; cropRight = 1f; cropBottom = 1f; showFreeCrop = false
                            brightness = 0f
                            contrast = 1f
                            saturation = 1f
                            exportFormat = defaultFormat
                            quality = 90f
                            targetKb = null
                            maxEdgePx = 0
                            useCustomPx = false
                            dpi = 0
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
                        enabled = !saving,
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
                                        rotationDeg = rotationDeg,
                                        flipH = flipH,
                                        flipV = flipV,
                                        cropRatio = cropPreset.ratio,
                                        freeCropRect = if (showFreeCrop) floatArrayOf(cropLeft, cropTop, cropRight, cropBottom) else null,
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
                            text = if (activeTab == EditTab.PRINT) "A4 JPG" else stringResource(R.string.photo_edit_save),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Live Preview Stage (shows Photo preview OR live A4 Passport grid!)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF101216))
                        .padding(VmDimens.space3),
                    contentAlignment = Alignment.Center
                ) {
                    if (activeTab == EditTab.PRINT) {
                        A4PassportPreviewSheet(
                            previewBitmap = previewBitmap,
                            rotationDeg = rotationDeg,
                            flipH = flipH,
                            flipV = flipV,
                            colorFilter = composeFilter,
                            rows = printRows,
                            cols = printCols,
                            showCutBorder = showCutBorder
                        )
                    } else if (activeTab == EditTab.TRANSFORM && showFreeCrop) {
                        val imgRatio = (previewBitmap.width.toFloat() / previewBitmap.height.toFloat().coerceAtLeast(1f)).let {
                            if (rotationDeg % 180 == 0) it else 1f / it
                        }
                        BoxWithConstraints(
                            modifier = Modifier
                                .aspectRatio(imgRatio)
                                .clip(RoundedCornerShape(8.dp))
                        ) {
                            val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                            val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                            val density = LocalDensity.current

                            Image(
                                bitmap = previewBitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                colorFilter = composeFilter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        rotationZ = rotationDeg.toFloat()
                                        scaleX = if (flipH) -1f else 1f
                                        scaleY = if (flipV) -1f else 1f
                                    }
                            )

                            // Translucent scrim + rule-of-thirds crop frame
                            val cropBorderColor = colors.primary
                            ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                                val l = cropLeft * size.width
                                val t = cropTop * size.height
                                val r = cropRight * size.width
                                val b = cropBottom * size.height
                                val scrim = Color.Black.copy(alpha = 0.52f)
                                drawRect(scrim, Offset.Zero, Size(size.width, t))
                                drawRect(scrim, Offset(0f, b), Size(size.width, size.height - b))
                                drawRect(scrim, Offset(0f, t), Size(l, b - t))
                                drawRect(scrim, Offset(r, t), Size(size.width - r, b - t))
                                // Border
                                drawRect(
                                    color = Color.White,
                                    topLeft = Offset(l, t),
                                    size = Size(r - l, b - t),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
                                )
                                // Subtle thirds grid
                                val gridC = Color.White.copy(alpha = 0.45f)
                                val cw = (r - l) / 3f
                                val ch = (b - t) / 3f
                                drawLine(gridC, Offset(l + cw, t), Offset(l + cw, b), 1.5f)
                                drawLine(gridC, Offset(l + cw * 2, t), Offset(l + cw * 2, b), 1.5f)
                                drawLine(gridC, Offset(l, t + ch), Offset(r, t + ch), 1.5f)
                                drawLine(gridC, Offset(l, t + ch * 2), Offset(r, t + ch * 2), 1.5f)
                            }

                            val handleSizeDp = 24.dp
                            val halfPx = with(density) { (handleSizeDp / 2).toPx() }
                            val minSpan = 0.14f

                            @Composable
                            fun CropHandle(
                                xNorm: Float,
                                yNorm: Float,
                                onDragDelta: (Float, Float) -> Unit
                            ) {
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                (xNorm * boxW - halfPx).roundToInt(),
                                                (yNorm * boxH - halfPx).roundToInt()
                                            )
                                        }
                                        .size(handleSizeDp)
                                        .shadow(2.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(cropBorderColor)
                                        .border(2.dp, Color.White, CircleShape)
                                        .pointerInput(boxW, boxH) {
                                            detectDragGestures { change, drag ->
                                                change.consume()
                                                onDragDelta(drag.x / boxW, drag.y / boxH)
                                            }
                                        }
                                )
                            }

                            // 4 corner handles
                            CropHandle(cropLeft, cropTop) { dx, dy ->
                                cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSpan)
                                cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSpan)
                            }
                            CropHandle(cropRight, cropTop) { dx, dy ->
                                cropRight = (cropRight + dx).coerceIn(cropLeft + minSpan, 1f)
                                cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minSpan)
                            }
                            CropHandle(cropLeft, cropBottom) { dx, dy ->
                                cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minSpan)
                                cropBottom = (cropBottom + dy).coerceIn(cropTop + minSpan, 1f)
                            }
                            CropHandle(cropRight, cropBottom) { dx, dy ->
                                cropRight = (cropRight + dx).coerceIn(cropLeft + minSpan, 1f)
                                cropBottom = (cropBottom + dy).coerceIn(cropTop + minSpan, 1f)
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
                            bitmap = previewBitmap,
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
                            onSelect = { activeTab = it }
                        )

                        when (activeTab) {
                            EditTab.TRANSFORM -> {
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
                                // Crop presets in 2 balanced rows (includes Passport & Signature!)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(CropPreset.ORIGINAL, CropPreset.SQUARE, CropPreset.PASSPORT).forEach { preset ->
                                        VmEditorChip(
                                            label = stringResource(preset.labelRes),
                                            selected = !showFreeCrop && cropPreset == preset,
                                            onClick = { showFreeCrop = false; cropPreset = preset },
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
                                            selected = !showFreeCrop && cropPreset == preset,
                                            onClick = {
                                                showFreeCrop = false
                                                cropPreset = preset
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    VmEditorChip(
                                        label = stringResource(R.string.photo_edit_free_crop),
                                        selected = showFreeCrop,
                                        onClick = {
                                            showFreeCrop = !showFreeCrop
                                            if (showFreeCrop) {
                                                cropPreset = CropPreset.ORIGINAL
                                                cropLeft = 0.08f; cropTop = 0.08f
                                                cropRight = 0.92f; cropBottom = 0.92f
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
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
                                // Format selector (JPG / PNG / WEBP)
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

                                // Target KB Compression (for JPG & WEBP)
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

                                // Resize presets + Custom W x H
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
                                            val w = customWText.toIntOrNull() ?: srcDims.first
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
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                            modifier = Modifier.size(36.dp)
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

                                // DPI selector (JPG & PNG)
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

                                // Crisp output summary pill
                                val summaryParts = buildList {
                                    add(exportFormat.label)
                                    if (useCustomPx) {
                                        val w = customWText.ifBlank { "?" }
                                        val h = customHText.ifBlank { "?" }
                                        add("${w}×${h} px")
                                    } else if (maxEdgePx > 0) {
                                        add("max ${maxEdgePx} px")
                                    } else {
                                        add("${srcDims.first}×${srcDims.second} px")
                                    }
                                    if (exportFormat.supportsQuality && targetKb != null) {
                                        add("≤ ${targetKb} KB")
                                    }
                                    if (exportFormat != ExportFormat.WEBP && dpi > 0) {
                                        add("$dpi DPI")
                                    }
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
                                // Rows / Lines selector (1 to 6 lines on A4!)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.photo_edit_print_lines),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        modifier = Modifier.width(50.dp)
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
                                // Photos per row (3 to 6)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.photo_edit_print_cols),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        modifier = Modifier.width(50.dp)
                                    )
                                    (3..6).forEach { c ->
                                        VmEditorChip(
                                            label = "$c / row",
                                            selected = printCols == c,
                                            onClick = { printCols = c },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                // Cut border + Export PDF/JPG row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.GridOn,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.photo_edit_cut_border),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    VmSwitch(
                                        checked = showCutBorder,
                                        onCheckedChange = { showCutBorder = it }
                                    )
                                    Spacer(Modifier.width(4.dp))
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
                                            Icon(
                                                Icons.Outlined.PictureAsPdf,
                                                contentDescription = null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "A4 PDF",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.primary
                                            )
                                        }
                                    }
                                }

                                // Sleek Blank Canvas Studio Entry Card (Aadhaar Front + Back + Sign)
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
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.primary.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Outlined.DashboardCustomize,
                                                contentDescription = null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.canvas_title),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = colors.textPrimary
                                            )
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
private fun A4PassportPreviewSheet(
    previewBitmap: ImageBitmap,
    rotationDeg: Int,
    flipH: Boolean,
    flipV: Boolean,
    colorFilter: ColorFilter,
    rows: Int,
    cols: Int,
    showCutBorder: Boolean
) {
    val safeRows = rows.coerceIn(1, 6)
    val safeCols = cols.coerceIn(3, 6)
    Box(
        modifier = Modifier
            .aspectRatio(210f / 297f)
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
                                .aspectRatio(35f / 45f)
                                .then(
                                    if (showCutBorder) {
                                        Modifier.border(0.5.dp, Color(0xFFB8C0CC))
                                    } else {
                                        Modifier
                                    }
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
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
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
    rotationDeg: Int,
    flipH: Boolean,
    flipV: Boolean,
    cropRatio: Float?,
    freeCropRect: FloatArray? = null,
    brightness: Float,
    contrast: Float,
    saturation: Float
): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(sourcePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    var sample = 1
    while (bounds.outWidth / sample > 3072 || bounds.outHeight / sample > 3072) sample *= 2
    val raw = BitmapFactory.decodeFile(sourcePath, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: return@runCatching null

    val mtx = Matrix().apply {
        postRotate(rotationDeg.toFloat())
        postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
    }
    var working = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, mtx, true)
    if (working !== raw) raw.recycle()

    if (freeCropRect != null && freeCropRect.size == 4) {
        val w = working.width
        val h = working.height
        val x = (freeCropRect[0].coerceIn(0f, 0.95f) * w).roundToInt()
        val y = (freeCropRect[1].coerceIn(0f, 0.95f) * h).roundToInt()
        val cw = ((freeCropRect[2].coerceIn(0.05f, 1f) - freeCropRect[0].coerceIn(0f, 0.95f)) * w).roundToInt().coerceIn(1, w - x)
        val ch = ((freeCropRect[3].coerceIn(0.05f, 1f) - freeCropRect[1].coerceIn(0f, 0.95f)) * h).roundToInt().coerceIn(1, h - y)
        val cropped = Bitmap.createBitmap(working, x, y, cw, ch)
        if (cropped !== working) working.recycle()
        working = cropped
    } else if (cropRatio != null) {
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
    rotationDeg: Int,
    flipH: Boolean,
    flipV: Boolean,
    cropRatio: Float?,
    freeCropRect: FloatArray? = null,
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
        rotationDeg = rotationDeg,
        flipH = flipH,
        flipV = flipV,
        cropRatio = cropRatio,
        freeCropRect = freeCropRect,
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

private fun saveA4PassportSheet(
    context: Context,
    sourcePath: String,
    rotationDeg: Int,
    flipH: Boolean,
    flipV: Boolean,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    rows: Int,
    cols: Int,
    showCutBorder: Boolean,
    asPdf: Boolean
): File? = runCatching {
    val srcFile = File(sourcePath)
    if (!srcFile.exists()) return@runCatching null
    val base = renderTransformedBitmap(
        sourcePath = sourcePath,
        rotationDeg = rotationDeg,
        flipH = flipH,
        flipV = flipV,
        cropRatio = 35f / 45f,
        brightness = brightness,
        contrast = contrast,
        saturation = saturation
    ) ?: return@runCatching null

    val sheet = PhotoExportUtils.renderA4PassportSheet(
        source = base,
        rows = rows,
        cols = cols,
        showCutBorder = showCutBorder,
        outputWidthPx = 2480
    )
    base.recycle()

    val dir = PhotoExportUtils.getDefaultExportDir(isPdf = asPdf)
    val result = if (asPdf) {
        val outFile = uniqueOutputFile(dir, "${srcFile.nameWithoutExtension}_a4", "${rows}x${cols}", "pdf")
        PhotoExportUtils.saveBitmapAsPdf(context, sheet, outFile, 595, 842)
    } else {
        val outFile = uniqueOutputFile(dir, "${srcFile.nameWithoutExtension}_a4", "${rows}x${cols}", "jpg")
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
