package com.vm.fileexplorer.feature.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.CropLandscape
import androidx.compose.material.icons.outlined.CropPortrait
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FlipToFront
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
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
import kotlin.math.abs
import kotlin.math.roundToInt

private data class CanvasLayerItem(
    val id: Int,
    val bitmap: Bitmap,
    val imageBitmap: ImageBitmap,
    val centerXNorm: Float,
    val centerYNorm: Float,
    val widthNorm: Float,
    val rotationDeg: Int = 0
) {
    val effectiveAspect: Float
        get() {
            val base = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
            return if (rotationDeg % 180 == 0) base else 1f / base
        }
}

/**
 * Pure-Kotlin Blank Canvas Studio for combining Aadhaar Front + Back + Signature
 * (or any multiple photos) onto one page, with popular print sizes (A4, A5, Letter, Legal,
 * 4x6, 5x7, 8x10, 1:1), Portrait/Landscape toggle, center alignment guides, Duplicate layer,
 * tap-to-select, drag-to-move, aspect-locked corner resize handle, and JPG/native PDF export.
 */
@Composable
fun CanvasCollageDialog(
    initialSourcePath: String? = null,
    onDismiss: () -> Unit,
    onSaved: (File) -> Unit,
    onError: () -> Unit
) {
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var pageSpec by remember { mutableStateOf(PageSizeSpec.A4) }
    var isLandscape by remember { mutableStateOf(false) }
    var exportAsPdf by remember { mutableStateOf(false) }
    var dpi by remember { mutableIntStateOf(300) }
    var targetKb by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }

    var nextId by remember { mutableIntStateOf(1) }
    val layers = remember { mutableStateListOf<CanvasLayerItem>() }
    var selectedId by remember { mutableStateOf<Int?>(null) }
    var croppingLayerId by remember { mutableStateOf<Int?>(null) }
    var showVGuide by remember { mutableStateOf(false) }
    var showHGuide by remember { mutableStateOf(false) }

    fun addBitmap(bmp: Bitmap, yHint: Float = 0.5f) {
        val id = nextId++
        val item = CanvasLayerItem(
            id = id,
            bitmap = bmp,
            imageBitmap = bmp.asImageBitmap(),
            centerXNorm = 0.5f,
            centerYNorm = yHint.coerceIn(0.18f, 0.82f),
            widthNorm = 0.62f
        )
        layers.add(item)
        selectedId = id
    }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                uris.mapNotNull { decodeSafeUriBitmap(context, it, maxDim = 1800) }
            }
            val baseOffset = layers.size
            loaded.forEachIndexed { idx, bmp ->
                val yHint = 0.25f + (((baseOffset + idx) % 4) * 0.18f)
                addBitmap(bmp, yHint)
            }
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
                        text = stringResource(R.string.canvas_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.primary.copy(alpha = 0.12f),
                        border = BorderStroke(0.5.dp, colors.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = !saving) { multiPicker.launch("image/*") }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Outlined.AddPhotoAlternate,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.canvas_add_photo),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.primary
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    VmTonalActionPill(
                        label = if (exportAsPdf) "PDF" else "JPG",
                        icon = Icons.Outlined.Save,
                        enabled = layers.isNotEmpty(),
                        loading = saving,
                        onClick = {
                            saving = true
                            val snapshot = layers.toList()
                            val spec = pageSpec
                            val land = isLandscape
                            val asPdf = exportAsPdf
                            val exportDpi = dpi
                            val exportTargetKb = targetKb
                            scope.launch {
                                val savedFile = withContext(Dispatchers.IO) {
                                    exportCanvas(
                                        context = context,
                                        layers = snapshot,
                                        spec = spec,
                                        landscape = land,
                                        asPdf = asPdf,
                                        dpi = exportDpi,
                                        targetKb = exportTargetKb
                                    )
                                }
                                saving = false
                                if (savedFile != null) onSaved(savedFile) else onError()
                            }
                        }
                    )
                }

                // Studio Paper Canvas Stage
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(androidx.compose.ui.graphics.Color(0xFF13161B))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val (pw, ph) = pageSpec.dimensions(isLandscape)
                    val pageAspect = pw / ph
                    BoxWithConstraints(
                        modifier = Modifier
                            .aspectRatio(pageAspect)
                            .shadow(12.dp, RoundedCornerShape(4.dp))
                            .clip(RoundedCornerShape(4.dp))
                            .background(androidx.compose.ui.graphics.Color.White)
                            .pointerInput(Unit) {
                                detectTapGestures { selectedId = null }
                            }
                    ) {
                        val canvasWPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                        val canvasHPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                        if (layers.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = androidx.compose.ui.graphics.Color(0xFF98A2B3),
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = stringResource(R.string.canvas_empty_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = androidx.compose.ui.graphics.Color(0xFF667085),
                                    textAlign = TextAlign.Center
                                )
                                if (initialSourcePath != null) {
                                    Spacer(Modifier.height(12.dp))
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = colors.primary.copy(alpha = 0.12f),
                                        border = BorderStroke(0.5.dp, colors.primary.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                scope.launch {
                                                    val bmp = withContext(Dispatchers.IO) {
                                                        decodeSafeFileBitmap(initialSourcePath, maxDim = 1800)
                                                    }
                                                    if (bmp != null) addBitmap(bmp, 0.35f)
                                                }
                                            }
                                    ) {
                                        Text(
                                            text = stringResource(R.string.canvas_insert_current),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.primary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }

                        layers.forEach { layer ->
                            val isSelected = layer.id == selectedId
                            val itemWPx = (layer.widthNorm * canvasWPx).coerceAtLeast(36f)
                            val itemHPx = (itemWPx / layer.effectiveAspect).coerceAtLeast(24f)
                            val leftPx = (layer.centerXNorm * canvasWPx - itemWPx / 2f)
                            val topPx = (layer.centerYNorm * canvasHPx - itemHPx / 2f)

                            val itemWDp = with(density) { itemWPx.toDp() }
                            val itemHDp = with(density) { itemHPx.toDp() }

                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                                    .size(itemWDp, itemHDp)
                                    .pointerInput(layer.id) {
                                        detectTapGestures { selectedId = layer.id }
                                    }
                                    .pointerInput(layer.id, canvasWPx, canvasHPx) {
                                        detectDragGestures(
                                            onDragStart = { selectedId = layer.id },
                                            onDragEnd = {
                                                showVGuide = false
                                                showHGuide = false
                                            },
                                            onDragCancel = {
                                                showVGuide = false
                                                showHGuide = false
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                val idx = layers.indexOfFirst { it.id == layer.id }
                                                if (idx >= 0) {
                                                    val cur = layers[idx]
                                                    var nx = (cur.centerXNorm + dragAmount.x / canvasWPx)
                                                        .coerceIn(0.08f, 0.92f)
                                                    var ny = (cur.centerYNorm + dragAmount.y / canvasHPx)
                                                        .coerceIn(0.06f, 0.94f)
                                                    if (abs(nx - 0.5f) < 0.022f) {
                                                        nx = 0.5f
                                                        showVGuide = true
                                                    } else {
                                                        showVGuide = false
                                                    }
                                                    if (abs(ny - 0.5f) < 0.018f) {
                                                        ny = 0.5f
                                                        showHGuide = true
                                                    } else {
                                                        showHGuide = false
                                                    }
                                                    layers[idx] = cur.copy(centerXNorm = nx, centerYNorm = ny)
                                                }
                                            }
                                        )
                                    }
                            ) {
                                Image(
                                    bitmap = layer.imageBitmap,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { rotationZ = layer.rotationDeg.toFloat() }
                                )

                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .border(1.5.dp, colors.primary)
                                    )
                                    // Corner resize handle (aspect ratio locked!)
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .offset(x = 10.dp, y = 10.dp)
                                            .size(24.dp)
                                            .shadow(3.dp, CircleShape)
                                            .clip(CircleShape)
                                            .background(colors.primary)
                                            .pointerInput(layer.id, canvasWPx) {
                                                detectDragGestures { change, dragAmount ->
                                                    change.consume()
                                                    val idx = layers.indexOfFirst { it.id == layer.id }
                                                    if (idx >= 0) {
                                                        val cur = layers[idx]
                                                        val delta = (dragAmount.x + dragAmount.y * 0.6f) / canvasWPx
                                                        layers[idx] = cur.copy(
                                                            widthNorm = (cur.widthNorm + delta).coerceIn(0.14f, 0.98f)
                                                        )
                                                    }
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.OpenInFull,
                                            contentDescription = null,
                                            tint = androidx.compose.ui.graphics.Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    // Quick remove handle
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 9.dp, y = (-9).dp)
                                            .size(22.dp)
                                            .shadow(2.dp, CircleShape)
                                            .clip(CircleShape)
                                            .background(androidx.compose.ui.graphics.Color(0xFFD92D20))
                                            .clickable {
                                                layers.removeAll { it.id == layer.id }
                                                selectedId = null
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = null,
                                            tint = androidx.compose.ui.graphics.Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Subtle snapping alignment guide lines while dragging near center
                        if (showVGuide || showHGuide) {
                            val guideColor = colors.primary.copy(alpha = 0.75f)
                            ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                if (showVGuide) {
                                    drawLine(
                                        color = guideColor,
                                        start = Offset(size.width / 2f, 0f),
                                        end = Offset(size.width / 2f, size.height),
                                        strokeWidth = 2f,
                                        pathEffect = dash
                                    )
                                }
                                if (showHGuide) {
                                    drawLine(
                                        color = guideColor,
                                        start = Offset(0f, size.height / 2f),
                                        end = Offset(size.width, size.height / 2f),
                                        strokeWidth = 2f,
                                        pathEffect = dash
                                    )
                                }
                            }
                        }
                    }
                }

                // Selected Layer Quick Actions (only visible when a photo is selected)
                val activeLayer = layers.firstOrNull { it.id == selectedId }
                if (activeLayer != null) {
                    Surface(
                        color = colors.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = VmDimens.space3, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VmEditorActionTile(
                                icon = Icons.Outlined.Crop,
                                label = stringResource(R.string.photo_edit_crop_short),
                                onClick = { croppingLayerId = activeLayer.id },
                                modifier = Modifier.weight(1f)
                            )
                            VmEditorActionTile(
                                icon = Icons.AutoMirrored.Outlined.RotateRight,
                                label = stringResource(R.string.photo_edit_short_right),
                                onClick = {
                                    val idx = layers.indexOfFirst { it.id == activeLayer.id }
                                    if (idx >= 0) layers[idx] = layers[idx].copy(rotationDeg = (layers[idx].rotationDeg + 90) % 360)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            VmEditorActionTile(
                                icon = Icons.Outlined.ContentCopy,
                                label = stringResource(R.string.canvas_duplicate),
                                onClick = {
                                    val cloneId = nextId++
                                    val copy = activeLayer.copy(
                                        id = cloneId,
                                        centerXNorm = (activeLayer.centerXNorm + 0.04f).coerceAtMost(0.90f),
                                        centerYNorm = (activeLayer.centerYNorm + 0.06f).coerceAtMost(0.90f)
                                    )
                                    layers.add(copy)
                                    selectedId = cloneId
                                },
                                modifier = Modifier.weight(1f)
                            )
                            VmEditorActionTile(
                                icon = Icons.Outlined.FlipToFront,
                                label = stringResource(R.string.canvas_front),
                                onClick = {
                                    val idx = layers.indexOfFirst { it.id == activeLayer.id }
                                    if (idx >= 0 && idx < layers.lastIndex) {
                                        val moved = layers.removeAt(idx)
                                        layers.add(moved)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            VmEditorActionTile(
                                icon = Icons.Outlined.CenterFocusStrong,
                                label = stringResource(R.string.canvas_center),
                                onClick = {
                                    val idx = layers.indexOfFirst { it.id == activeLayer.id }
                                    if (idx >= 0) layers[idx] = layers[idx].copy(centerXNorm = 0.5f)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            VmEditorActionTile(
                                icon = Icons.Outlined.DeleteOutline,
                                label = stringResource(R.string.canvas_remove),
                                onClick = {
                                    layers.removeAll { it.id == activeLayer.id }
                                    selectedId = null
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Clean Bottom Controls Dock
                Surface(
                    color = colors.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = VmDimens.space4, vertical = VmDimens.space3),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Row 1: Scrollable popular page sizes + borderless Portrait/Landscape toggle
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
                                        selected = pageSpec == spec,
                                        onClick = { pageSpec = spec },
                                        modifier = Modifier.widthIn(min = 56.dp)
                                    )
                                }
                            }
                            if (!pageSpec.isSquare) {
                                IconButton(
                                    onClick = { isLandscape = !isLandscape },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isLandscape) Icons.Outlined.CropLandscape else Icons.Outlined.CropPortrait,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                        // Row 2: Output format + DPI
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VmEditorChip(
                                label = "JPG",
                                selected = !exportAsPdf,
                                onClick = { exportAsPdf = false },
                                modifier = Modifier.weight(1f)
                            )
                            VmEditorChip(
                                label = "PDF",
                                selected = exportAsPdf,
                                onClick = { exportAsPdf = true },
                                modifier = Modifier.weight(1f)
                            )
                            if (!exportAsPdf) {
                                listOf(150 to "150", 200 to "200", 300 to "300").forEach { (d, lbl) ->
                                    VmEditorChip(
                                        label = "$lbl DPI",
                                        selected = dpi == d,
                                        onClick = { dpi = d },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        if (!exportAsPdf) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    null to stringResource(R.string.photo_edit_kb_auto),
                                    100 to "≤100K",
                                    200 to "≤200K",
                                    500 to "≤500K"
                                ).forEach { (kb, label) ->
                                    VmEditorChip(
                                        label = label,
                                        selected = targetKb == kb,
                                        onClick = { targetKb = kb },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        // Subtle save destination hint
                        Text(
                            text = if (exportAsPdf) "Documents/VMFileExplorer" else "Pictures/VMFileExplorer",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    val cropTarget = layers.firstOrNull { it.id == croppingLayerId }
    if (cropTarget != null) {
        VmCropOverlayDialog(
            previewBitmap = cropTarget.imageBitmap,
            sourceWidthPx = cropTarget.bitmap.width,
            sourceHeightPx = cropTarget.bitmap.height,
            rotationDeg = cropTarget.rotationDeg,
            onDismiss = { croppingLayerId = null },
            onApply = { l, t, r, b ->
                val idx = layers.indexOfFirst { it.id == cropTarget.id }
                if (idx >= 0) {
                    val cur = layers[idx]
                    val oriented = if (cur.rotationDeg % 360 != 0) {
                        val mtx = Matrix().apply { postRotate(cur.rotationDeg.toFloat()) }
                        Bitmap.createBitmap(cur.bitmap, 0, 0, cur.bitmap.width, cur.bitmap.height, mtx, true)
                    } else {
                        cur.bitmap
                    }
                    val cropped = cropBitmapNormalized(oriented, l, t, r, b)
                    if (oriented !== cur.bitmap && oriented !== cropped) oriented.recycle()
                    layers[idx] = cur.copy(
                        bitmap = cropped,
                        imageBitmap = cropped.asImageBitmap(),
                        rotationDeg = 0
                    )
                }
                croppingLayerId = null
            }
        )
    }
}

private fun decodeSafeFileBitmap(path: String, maxDim: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    var sample = 1
    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
}.getOrNull()

private fun decodeSafeUriBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    var sample = 1
    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}.getOrNull()

private fun exportCanvas(
    context: Context,
    layers: List<CanvasLayerItem>,
    spec: PageSizeSpec,
    landscape: Boolean,
    asPdf: Boolean,
    dpi: Int,
    targetKb: Int?
): File? = runCatching {
    val (baseW, pageH) = spec.exportPx(landscape)
    val (pdfW, pdfH) = spec.pdfPoints(landscape)
    val out = Bitmap.createBitmap(baseW, pageH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(Color.WHITE)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    for (layer in layers) {
        val src = if (layer.rotationDeg % 360 != 0) {
            val mtx = Matrix().apply { postRotate(layer.rotationDeg.toFloat()) }
            Bitmap.createBitmap(layer.bitmap, 0, 0, layer.bitmap.width, layer.bitmap.height, mtx, true)
        } else {
            layer.bitmap
        }
        val drawW = layer.widthNorm * baseW
        val aspect = src.width.toFloat() / src.height.toFloat().coerceAtLeast(1f)
        val drawH = drawW / aspect
        val left = layer.centerXNorm * baseW - drawW / 2f
        val top = layer.centerYNorm * pageH - drawH / 2f
        canvas.drawBitmap(src, null, RectF(left, top, left + drawW, top + drawH), paint)
        if (src !== layer.bitmap) src.recycle()
    }

    val dir = PhotoExportUtils.getDefaultExportDir(isPdf = asPdf)
    val slug = spec.name.lowercase()
    val result = if (asPdf) {
        val outFile = uniqueOutputFile(dir, "vm_$slug", "sheet", "pdf")
        PhotoExportUtils.saveBitmapAsPdf(context, out, outFile, pdfW, pdfH)
    } else {
        val outFile = uniqueOutputFile(dir, "vm_$slug", "sheet", "jpg")
        val bytes = PhotoExportUtils.compressWithOptions(
            bitmap = out,
            format = ExportFormat.JPG,
            quality = 92,
            targetKb = targetKb,
            dpi = dpi
        )
        PhotoExportUtils.saveBytesAndScan(context, outFile, bytes, "image/jpeg")
    }
    out.recycle()
    result
}.getOrNull()
