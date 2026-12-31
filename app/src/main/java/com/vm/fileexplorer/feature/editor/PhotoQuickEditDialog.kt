package com.vm.fileexplorer.feature.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.MediaScannerConnection
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private enum class EditTab { TRANSFORM, ADJUST, EXPORT }

private enum class CropPreset(val ratio: Float?, val labelRes: Int) {
    ORIGINAL(null, R.string.photo_edit_crop_original),
    SQUARE(1f, R.string.photo_edit_crop_1_1),
    RATIO_4_3(4f / 3f, R.string.photo_edit_crop_4_3),
    RATIO_16_9(16f / 9f, R.string.photo_edit_crop_16_9)
}

private enum class ExportFormat(val ext: String, val mime: String, val label: String, val supportsQuality: Boolean) {
    JPG("jpg", "image/jpeg", "JPG", true),
    PNG("png", "image/png", "PNG", false),
    WEBP("webp", "image/webp", "WEBP", true)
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

    var activeTab by remember { mutableStateOf(EditTab.TRANSFORM) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var flipH by remember { mutableStateOf(false) }
    var flipV by remember { mutableStateOf(false) }
    var cropPreset by remember { mutableStateOf(CropPreset.ORIGINAL) }

    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }

    var exportFormat by remember(defaultFormat) { mutableStateOf(defaultFormat) }
    var quality by remember { mutableFloatStateOf(90f) }
    var maxEdgePx by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }

    val colorMatrix = remember(brightness, contrast, saturation) {
        buildAdjustmentMatrix(brightness, contrast, saturation)
    }
    val composeFilter = remember(colorMatrix) {
        ColorFilter.colorMatrix(
            androidx.compose.ui.graphics.ColorMatrix(colorMatrix.array)
        )
    }

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = colors.background,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Slim Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .background(colors.surface)
                        .padding(horizontal = VmDimens.space2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { if (!saving) onDismiss() }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = colors.textPrimary
                        )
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
                            brightness = 0f
                            contrast = 1f
                            saturation = 1f
                            exportFormat = defaultFormat
                            quality = 90f
                            maxEdgePx = 0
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
                            saving = true
                            scope.launch {
                                val savedFile = withContext(Dispatchers.IO) {
                                    saveEditedPhoto(
                                        context = context,
                                        sourcePath = sourcePath,
                                        rotationDeg = rotationDeg,
                                        flipH = flipH,
                                        flipV = flipV,
                                        cropRatio = cropPreset.ratio,
                                        brightness = brightness,
                                        contrast = contrast,
                                        saturation = saturation,
                                        format = exportFormat,
                                        quality = quality.toInt().coerceIn(50, 100),
                                        maxEdgePx = maxEdgePx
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
                        Text(stringResource(R.string.photo_edit_save), style = MaterialTheme.typography.labelLarge)
                    }
                }

                // Live Preview Stage
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF101216))
                        .padding(VmDimens.space3),
                    contentAlignment = Alignment.Center
                ) {
                    val cropRatio = cropPreset.ratio
                    val frameMod = if (cropRatio != null) {
                        Modifier
                            .aspectRatio(cropRatio)
                            .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                            .clip(RoundedCornerShape(6.dp))
                    } else {
                        Modifier
                    }
                    Box(modifier = frameMod, contentAlignment = Alignment.Center) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = null,
                            contentScale = if (cropRatio != null) ContentScale.Crop else ContentScale.Fit,
                            colorFilter = composeFilter,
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

                // Bottom Control Panel (Centralized VmEditorUi)
                Surface(
                    color = colors.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = VmDimens.screenHorizontal, vertical = VmDimens.space3),
                        verticalArrangement = Arrangement.spacedBy(VmDimens.space3)
                    ) {
                        VmEditorTabStrip(
                            items = listOf(
                                Triple(EditTab.TRANSFORM, stringResource(R.string.photo_edit_tab_transform), null),
                                Triple(EditTab.ADJUST, stringResource(R.string.photo_edit_tab_adjust), null),
                                Triple(EditTab.EXPORT, stringResource(R.string.photo_edit_tab_export), null)
                            ),
                            selected = activeTab,
                            onSelect = { activeTab = it }
                        )

                        when (activeTab) {
                            EditTab.TRANSFORM -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
                                ) {
                                    VmEditorActionTile(
                                        icon = Icons.AutoMirrored.Outlined.RotateLeft,
                                        label = stringResource(R.string.photo_edit_short_left),
                                        onClick = { rotationDeg = (rotationDeg - 90) % 360 },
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
                                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
                                ) {
                                    CropPreset.entries.forEach { preset ->
                                        VmEditorChip(
                                            label = stringResource(preset.labelRes),
                                            selected = cropPreset == preset,
                                            onClick = { cropPreset = preset },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            EditTab.ADJUST -> {
                                VmEditorSliderRow(
                                    label = stringResource(R.string.photo_edit_brightness),
                                    valueText = brightness.toInt().toString(),
                                    value = brightness,
                                    range = -100f..100f,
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
                                // Output Format Selector (JPG / PNG / WEBP)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
                                ) {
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
                                    VmEditorSliderRow(
                                        label = "${exportFormat.label} • ${stringResource(R.string.photo_edit_quality_short)}",
                                        valueText = "${quality.toInt()}%",
                                        value = quality,
                                        range = 50f..100f,
                                        onChange = { quality = it }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
                                ) {
                                    listOf(
                                        0 to stringResource(R.string.photo_edit_crop_original),
                                        1920 to "1920px",
                                        1280 to "1280px",
                                        800 to "800px"
                                    ).forEach { (edge, label) ->
                                        VmEditorChip(
                                            label = label,
                                            selected = maxEdgePx == edge,
                                            onClick = { maxEdgePx = edge },
                                            modifier = Modifier.weight(1f)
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

private fun saveEditedPhoto(
    context: Context,
    sourcePath: String,
    rotationDeg: Int,
    flipH: Boolean,
    flipV: Boolean,
    cropRatio: Float?,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    format: ExportFormat,
    quality: Int,
    maxEdgePx: Int
): File? = runCatching {
    val srcFile = File(sourcePath)
    if (!srcFile.exists()) return@runCatching null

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

    if (maxEdgePx > 0 && (working.width > maxEdgePx || working.height > maxEdgePx)) {
        val scale = maxEdgePx.toFloat() / maxOf(working.width, working.height).toFloat()
        val nw = (working.width * scale).toInt().coerceAtLeast(1)
        val nh = (working.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(working, nw, nh, true)
        if (scaled !== working) working.recycle()
        working = scaled
    }

    val out = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(buildAdjustmentMatrix(brightness, contrast, saturation))
    }
    canvas.drawBitmap(working, 0f, 0f, paint)
    working.recycle()

    val parent = srcFile.parentFile ?: return@runCatching null
    val outFile = uniqueOutputFile(parent, srcFile.nameWithoutExtension, "edited", format.ext)
    @Suppress("DEPRECATION")
    val compressFmt = when (format) {
        ExportFormat.JPG -> Bitmap.CompressFormat.JPEG
        ExportFormat.PNG -> Bitmap.CompressFormat.PNG
        ExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
    }
    FileOutputStream(outFile).use { fos ->
        out.compress(compressFmt, if (format.supportsQuality) quality else 100, fos)
    }
    out.recycle()

    MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf(format.mime), null)
    outFile
}.getOrNull()
