package com.vm.fileexplorer.feature.viewer

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.viewinterop.AndroidView
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenuItem
import com.vm.fileexplorer.core.ui.components.VmDropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.snapshotFlow
import com.vm.fileexplorer.data.local.ScrollMemory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.pm.PackageInfoCompat
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.components.ErrorStateView
import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.core.ui.components.LoadingStateView
import com.vm.fileexplorer.core.ui.components.SmartAutoScrollTitle
import com.vm.fileexplorer.core.ui.components.VmSoftTextField
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmShapes
import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.FileShareHelper
import com.vm.fileexplorer.data.filesystem.LocalFileDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import com.vm.fileexplorer.feature.editor.PhotoQuickEditDialog
import com.vm.fileexplorer.feature.editor.AudioQuickEditDialog
import com.vm.fileexplorer.feature.editor.VideoQuickEditDialog

private sealed interface ViewerContent {
    data object Loading : ViewerContent
    data class TextData(
        val text: String,
        val truncated: Boolean,
        val isMarkdown: Boolean,
        val isHtml: Boolean = false,
        val isCsv: Boolean = false,
        val csvTable: OfficePreviewParser.TableSheet? = null,
        val canEdit: Boolean
    ) : ViewerContent
    data class DocxData(val preview: OfficePreviewParser.DocxPreview) : ViewerContent
    data class XlsxData(val preview: OfficePreviewParser.XlsxPreview) : ViewerContent
    data class ImageData(val bitmap: ImageBitmap) : ViewerContent
    data object AudioData : ViewerContent
    data object VideoData : ViewerContent
    data class PdfData(val pageCount: Int) : ViewerContent
    data class ApkData(
        val appName: String,
        val packageName: String,
        val versionName: String,
        val versionCode: Long,
        val minSdk: Int,
        val targetSdk: Int,
        val sizeBytes: Long,
        val installedVersion: String?,
        val permissions: List<String>,
        val icon: ImageBitmap?
    ) : ViewerContent
    data object Unsupported : ViewerContent
    data class Error(val message: String) : ViewerContent
}

private val OFFICE_BINARY_EXTS = setOf("doc", "xls", "ppt", "pptx")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(
    filePath: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val file = remember(filePath) { File(filePath) }
    var content by remember(filePath) { mutableStateOf<ViewerContent>(ViewerContent.Loading) }

    // Text/Code/Markdown state
    var editedText by remember(filePath) { mutableStateOf("") }
    var isEditing by remember(filePath) { mutableStateOf(false) }
    var hasUnsavedChanges by remember(filePath) { mutableStateOf(false) }
    var showMdPreview by remember(filePath) { mutableStateOf(true) }
    var showHtmlLive by remember(filePath) { mutableStateOf(true) }
    var showCsvTable by remember(filePath) { mutableStateOf(true) }
    var wordWrap by remember(filePath) { mutableStateOf(true) }
    var showFindBar by remember(filePath) { mutableStateOf(false) }
    var showViewerMenu by remember(filePath) { mutableStateOf(false) }
    var findQuery by remember(filePath) { mutableStateOf("") }

    // Image/PDF zoom state
    var zoomScale by remember(filePath) { mutableFloatStateOf(1f) }
    var showPhotoEditor by remember(filePath) { mutableStateOf(false) }
    var showAudioEditor by remember(filePath) { mutableStateOf(false) }
    var showVideoEditor by remember(filePath) { mutableStateOf(false) }
    var offsetX by remember(filePath) { mutableFloatStateOf(0f) }
    var offsetY by remember(filePath) { mutableFloatStateOf(0f) }

    // PDF resources held cleanly via DisposableEffect
    var pdfPfd by remember(filePath) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var pdfRenderer by remember(filePath) { mutableStateOf<PdfRenderer?>(null) }
    val pdfRenderLock = remember(filePath) { Any() }

    DisposableEffect(filePath) {
        onDispose {
            runCatching { pdfRenderer?.close() }
            runCatching { pdfPfd?.close() }
            pdfRenderer = null
            pdfPfd = null
        }
    }

    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedMsg = stringResource(R.string.viewer_copied_msg)
    val savedMsg = stringResource(R.string.viewer_saved_msg)
    val saveFailedMsg = stringResource(R.string.viewer_save_failed)
    val shareTitle = stringResource(R.string.explorer_action_share)
    val openWithTitle = stringResource(R.string.explorer_action_open_with)

    LaunchedEffect(filePath) {
        content = withContext(Dispatchers.IO) {
            try {
                if (!file.exists()) return@withContext ViewerContent.Error(filePath)
                val ext = file.extension.lowercase(Locale.ROOT)
                val cat = LocalFileDataSource.detectCategory(ext)

                when {
                    ext == "pdf" -> {
                        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                        val renderer = PdfRenderer(pfd)
                        pdfPfd = pfd
                        pdfRenderer = renderer
                        ViewerContent.PdfData(pageCount = renderer.pageCount)
                    }
                    cat == FileCategory.APK && ext == "apk" -> {
                        loadApkInfo(context, file) ?: ViewerContent.Unsupported
                    }
                    cat == FileCategory.AUDIO -> ViewerContent.AudioData
                    cat == FileCategory.VIDEO -> ViewerContent.VideoData
                    cat == FileCategory.IMAGE -> {
                        val bmp = decodeSampledViewerBitmap(file.absolutePath, maxEdgePx = 2048)
                        if (bmp != null) ViewerContent.ImageData(bmp.asImageBitmap())
                        else ViewerContent.Unsupported
                    }
                    ext == "docx" -> {
                        ViewerContent.DocxData(OfficePreviewParser.parseDocxPreview(file))
                    }
                    ext == "xlsx" -> {
                        ViewerContent.XlsxData(OfficePreviewParser.parseXlsxSheets(file))
                    }
                    ext in OFFICE_BINARY_EXTS -> ViewerContent.Unsupported
                    cat == FileCategory.CODE || cat == FileCategory.DOCUMENT || cat == FileCategory.OTHER -> {
                        val maxBytes = 512 * 1024
                        val truncated = file.length() > maxBytes
                        val bytes = file.inputStream().use { it.readNBytes(maxBytes) }
                        val decoded = bytes.decodeToString()
                        val isMd = ext == "md" || ext == "markdown"
                        val isHtml = ext == "html" || ext == "htm"
                        val isCsv = ext == "csv" || ext == "tsv"
                        val table = if (isCsv) {
                            OfficePreviewParser.parseDelimitedTable(
                                text = decoded,
                                delimiter = if (ext == "tsv") '\t' else ',',
                                sheetName = file.name
                            )
                        } else null
                        editedText = decoded
                        ViewerContent.TextData(
                            text = decoded,
                            truncated = truncated,
                            isMarkdown = isMd,
                            isHtml = isHtml,
                            isCsv = isCsv,
                            csvTable = table,
                            canEdit = !truncated && file.canWrite()
                        )
                    }
                    else -> ViewerContent.Unsupported
                }
            } catch (e: Exception) {
                ViewerContent.Error(e.message ?: filePath)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SmartAutoScrollTitle(
                            text = file.name.ifEmpty { stringResource(R.string.viewer_title) },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        val modeSubtitle = when (val c = content) {
                            is ViewerContent.TextData -> when {
                                c.isMarkdown -> {
                                    val label = when {
                                        isEditing -> stringResource(R.string.viewer_edit_mode)
                                        showMdPreview -> stringResource(R.string.viewer_md_preview)
                                        else -> stringResource(R.string.viewer_md_source)
                                    }
                                    "Markdown · $label"
                                }
                                c.isHtml -> {
                                    val label = when {
                                        isEditing -> stringResource(R.string.viewer_edit_mode)
                                        showHtmlLive -> stringResource(R.string.viewer_html_live)
                                        else -> stringResource(R.string.viewer_html_code)
                                    }
                                    "HTML · $label"
                                }
                                c.isCsv -> {
                                    val label = when {
                                        isEditing -> stringResource(R.string.viewer_edit_mode)
                                        showCsvTable -> stringResource(R.string.viewer_csv_table)
                                        else -> stringResource(R.string.viewer_md_source)
                                    }
                                    "CSV · $label"
                                }
                                else -> null
                            }
                            is ViewerContent.DocxData -> "DOCX · ${stringResource(R.string.viewer_readonly_badge)}"
                            is ViewerContent.XlsxData -> "XLSX · ${stringResource(R.string.viewer_readonly_badge)}"
                            else -> null
                        }
                        if (hasUnsavedChanges) {
                            Text(
                                text = stringResource(R.string.viewer_unsaved_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.warning,
                                maxLines = 1
                            )
                        } else if (modeSubtitle != null) {
                            Text(
                                text = modeSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                },
                actions = {
                    when (val c = content) {
                        is ViewerContent.TextData -> {
                            val showingCode = !isEditing && (!c.isMarkdown || !showMdPreview) && (!c.isHtml || !showHtmlLive) && (!c.isCsv || !showCsvTable)
                            if (showingCode) {
                                IconButton(onClick = { showFindBar = !showFindBar }) {
                                    Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.viewer_find_placeholder))
                                }
                            }
                            if (c.canEdit) {
                                if (isEditing && hasUnsavedChanges) {
                                    IconButton(onClick = {
                                        scope.launch {
                                            val ok = withContext(Dispatchers.IO) {
                                                runCatching { file.writeText(editedText) }.isSuccess
                                            }
                                            if (ok) {
                                                hasUnsavedChanges = false
                                                content = c.copy(text = editedText)
                                                snackbarHostState.showSnackbar(savedMsg)
                                            } else {
                                                snackbarHostState.showSnackbar(saveFailedMsg)
                                            }
                                        }
                                    }) {
                                        Icon(
                                            Icons.Outlined.Save,
                                            contentDescription = stringResource(R.string.viewer_save),
                                            tint = colors.primary
                                        )
                                    }
                                }
                                val inReadOnlySource = !isEditing && ((c.isMarkdown && !showMdPreview) || (c.isHtml && !showHtmlLive) || (c.isCsv && !showCsvTable))
                                val showViewIcon = isEditing || inReadOnlySource
                                IconButton(onClick = {
                                    if (showViewIcon) {
                                        isEditing = false
                                        showFindBar = false
                                        if (c.isMarkdown) showMdPreview = true
                                        if (c.isHtml) showHtmlLive = true
                                        if (c.isCsv) showCsvTable = true
                                    } else {
                                        isEditing = true
                                        showMdPreview = false
                                        showHtmlLive = false
                                        showCsvTable = false
                                        showFindBar = false
                                    }
                                }) {
                                    Icon(
                                        imageVector = if (showViewIcon) Icons.Outlined.Visibility else Icons.Outlined.Edit,
                                        contentDescription = stringResource(
                                            if (showViewIcon) R.string.viewer_view_mode else R.string.viewer_edit_mode
                                        )
                                    )
                                }
                            }
                            Box {
                                IconButton(onClick = { showViewerMenu = true }) {
                                    Icon(Icons.Outlined.MoreVert, contentDescription = null)
                                }
                                VmDropdownMenu(
                                    expanded = showViewerMenu,
                                    onDismissRequest = { showViewerMenu = false }
                                ) {
                                    if (!isEditing && (c.isMarkdown || c.isHtml || c.isCsv)) {
                                        val isRendered = (c.isMarkdown && showMdPreview) || (c.isHtml && showHtmlLive) || (c.isCsv && showCsvTable)
                                        val menuLabel = if (isRendered) {
                                            stringResource(
                                                when {
                                                    c.isMarkdown -> R.string.viewer_md_source
                                                    c.isHtml -> R.string.viewer_html_code
                                                    else -> R.string.viewer_md_source
                                                }
                                            )
                                        } else {
                                            stringResource(
                                                when {
                                                    c.isMarkdown -> R.string.viewer_md_preview
                                                    c.isHtml -> R.string.viewer_html_live
                                                    else -> R.string.viewer_csv_table
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(
                                                    if (isRendered) Icons.Outlined.Code else Icons.Outlined.Visibility,
                                                    contentDescription = null
                                                )
                                            },
                                            text = { Text(menuLabel) },
                                            onClick = {
                                                showFindBar = false
                                                if (c.isMarkdown) showMdPreview = !isRendered
                                                if (c.isHtml) showHtmlLive = !isRendered
                                                if (c.isCsv) showCsvTable = !isRendered
                                                showViewerMenu = false
                                            }
                                        )
                                    }
                                    if (showingCode || isEditing) {
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(
                                                    Icons.AutoMirrored.Outlined.WrapText,
                                                    contentDescription = null,
                                                    tint = if (wordWrap) colors.primary else colors.textPrimary
                                                )
                                            },
                                            text = { Text(stringResource(R.string.viewer_word_wrap)) },
                                            onClick = {
                                                wordWrap = !wordWrap
                                                showViewerMenu = false
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                        text = { Text(stringResource(R.string.viewer_copy_text)) },
                                        onClick = {
                                            clipboard.setText(AnnotatedString(if (isEditing) editedText else c.text))
                                            showViewerMenu = false
                                            scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                                        }
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                        text = { Text(stringResource(R.string.explorer_action_share)) },
                                        onClick = {
                                            showViewerMenu = false
                                            FileShareHelper.shareFiles(context, listOf(filePath), shareTitle)
                                        }
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                                        text = { Text(stringResource(R.string.explorer_action_open_with)) },
                                        onClick = {
                                            showViewerMenu = false
                                            FileShareHelper.openWith(context, filePath, openWithTitle)
                                        }
                                    )
                                }
                            }
                        }
                        is ViewerContent.ImageData, is ViewerContent.PdfData -> {
                            if (c is ViewerContent.ImageData) {
                                IconButton(onClick = { showPhotoEditor = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.photo_edit_title))
                                }
                            }
                            if (zoomScale > 1.05f) {
                                IconButton(onClick = {
                                    zoomScale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                }) {
                                    Icon(Icons.Outlined.ZoomOutMap, contentDescription = stringResource(R.string.viewer_zoom_reset))
                                }
                            }
                            IconButton(onClick = { FileShareHelper.shareFiles(context, listOf(filePath), shareTitle) }) {
                                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.explorer_action_share))
                            }
                            IconButton(onClick = { FileShareHelper.openWith(context, filePath, openWithTitle) }) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = stringResource(R.string.explorer_action_open_with))
                            }
                        }
                        else -> {
                            if (c is ViewerContent.AudioData) {
                                IconButton(onClick = { showAudioEditor = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.audio_edit_title))
                                }
                            }
                            if (c is ViewerContent.VideoData) {
                                IconButton(onClick = { showVideoEditor = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.video_edit_title))
                                }
                            }
                            IconButton(onClick = { FileShareHelper.shareFiles(context, listOf(filePath), shareTitle) }) {
                                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.explorer_action_share))
                            }
                            IconButton(onClick = { FileShareHelper.openWith(context, filePath, openWithTitle) }) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = stringResource(R.string.explorer_action_open_with))
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surface,
                    titleContentColor = colors.textPrimary,
                    navigationIconContentColor = colors.textPrimary,
                    actionIconContentColor = colors.textPrimary
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val c = content) {
                ViewerContent.Loading -> LoadingStateView()
                ViewerContent.Unsupported -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(VmDimens.space6),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = stringResource(R.string.viewer_unsupported),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(VmDimens.space4))
                        Button(
                            onClick = { FileShareHelper.openWith(context, filePath, openWithTitle) },
                            modifier = Modifier.height(VmDimens.buttonHeight)
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                            Spacer(modifier = Modifier.width(VmDimens.space2))
                            Text(stringResource(R.string.viewer_open_with))
                        }
                    }
                }
                is ViewerContent.DocxData -> DocxPreviewView(preview = c.preview)
                is ViewerContent.XlsxData -> XlsxPreviewView(preview = c.preview)
                is ViewerContent.Error -> ErrorStateView(message = c.message, onRetry = onBack)
                ViewerContent.AudioData -> {
                    if (showAudioEditor) {
                        AudioQuickEditDialog(
                            sourcePath = filePath,
                            onDismiss = { showAudioEditor = false },
                            onSaved = { savedFile ->
                                showAudioEditor = false
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.photo_edit_saved, savedFile.name)
                                    )
                                }
                            },
                            onError = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }
                    AudioPlayerView(file = file)
                }
                ViewerContent.VideoData -> {
                    if (showVideoEditor) {
                        VideoQuickEditDialog(
                            sourcePath = filePath,
                            onDismiss = { showVideoEditor = false },
                            onSaved = { savedFile ->
                                showVideoEditor = false
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.photo_edit_saved, savedFile.name)
                                    )
                                }
                            },
                            onError = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }
                    VideoPlayerView(file = file)
                }
                is ViewerContent.ImageData -> {
                    if (showPhotoEditor) {
                        PhotoQuickEditDialog(
                            sourcePath = filePath,
                            previewBitmap = c.bitmap,
                            onDismiss = { showPhotoEditor = false },
                            onSaved = { savedFile ->
                                showPhotoEditor = false
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.photo_edit_saved, savedFile.name)
                                    )
                                }
                            },
                            onError = {
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.photo_edit_error)
                                    )
                                }
                            }
                        )
                    }
                    var imgBoxSize by remember(filePath) { mutableStateOf(IntSize.Zero) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { imgBoxSize = it }
                            .focalPinchZoom(
                                currentScale = { zoomScale },
                                onTransform = { centroid, pan, zoom ->
                                    val t = computeFocalZoom(
                                        containerSize = imgBoxSize,
                                        oldScale = zoomScale,
                                        targetScale = zoomScale * zoom,
                                        oldOffset = Offset(offsetX, offsetY),
                                        centroid = centroid,
                                        pan = pan,
                                        minScale = 1f,
                                        maxScale = 5f
                                    )
                                    zoomScale = t.scale
                                    offsetX = t.offset.x
                                    offsetY = t.offset.y
                                }
                            )
                            .pointerInput(imgBoxSize) {
                                detectTapGestures(
                                    onDoubleTap = { tapOffset ->
                                        val target = if (zoomScale > 1.2f) 1f else 2.5f
                                        val t = computeFocalZoom(
                                            containerSize = imgBoxSize,
                                            oldScale = zoomScale,
                                            targetScale = target,
                                            oldOffset = Offset(offsetX, offsetY),
                                            centroid = tapOffset,
                                            minScale = 1f,
                                            maxScale = 5f
                                        )
                                        zoomScale = t.scale
                                        offsetX = t.offset.x
                                        offsetY = t.offset.y
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = c.bitmap,
                            contentDescription = file.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(VmDimens.space3)
                                .graphicsLayer(
                                    scaleX = zoomScale,
                                    scaleY = zoomScale,
                                    translationX = offsetX,
                                    translationY = offsetY
                                )
                        )
                    }
                }
                is ViewerContent.PdfData -> {
                    val renderer = pdfRenderer
                    if (renderer == null) {
                        ErrorStateView(message = filePath, onRetry = onBack)
                    } else {
                        var pdfBoxSize by remember(filePath) { mutableStateOf(IntSize.Zero) }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .onSizeChanged { pdfBoxSize = it }
                                .focalPinchZoom(
                                    currentScale = { zoomScale },
                                    onTransform = { centroid, pan, zoom ->
                                        val t = computeFocalZoom(
                                            containerSize = pdfBoxSize,
                                            oldScale = zoomScale,
                                            targetScale = zoomScale * zoom,
                                            oldOffset = Offset(offsetX, offsetY),
                                            centroid = centroid,
                                            pan = pan,
                                            minScale = 1f,
                                            maxScale = 3.5f
                                        )
                                        zoomScale = t.scale
                                        offsetX = t.offset.x
                                        offsetY = t.offset.y
                                    }
                                )
                                .pointerInput(pdfBoxSize) {
                                    detectTapGestures(
                                        onDoubleTap = { tapOffset ->
                                            val target = if (zoomScale > 1.2f) 1f else 2.2f
                                            val t = computeFocalZoom(
                                                containerSize = pdfBoxSize,
                                                oldScale = zoomScale,
                                                targetScale = target,
                                                oldOffset = Offset(offsetX, offsetY),
                                                centroid = tapOffset,
                                                minScale = 1f,
                                                maxScale = 3.5f
                                            )
                                            zoomScale = t.scale
                                            offsetX = t.offset.x
                                            offsetY = t.offset.y
                                        }
                                    )
                                }
                                .graphicsLayer(
                                    scaleX = zoomScale,
                                    scaleY = zoomScale,
                                    translationX = offsetX,
                                    translationY = offsetY
                                ),
                            contentPadding = PaddingValues(VmDimens.space3),
                            verticalArrangement = Arrangement.spacedBy(VmDimens.space3)
                        ) {
                            items(c.pageCount, key = { it }) { pageIndex ->
                                PdfPageCard(
                                    renderer = renderer,
                                    lock = pdfRenderLock,
                                    pageIndex = pageIndex,
                                    totalPages = c.pageCount
                                )
                            }
                        }
                    }
                }
                is ViewerContent.ApkData -> {
                    ApkInspectorContent(
                        apk = c,
                        onInstall = { FileShareHelper.installApk(context, filePath) },
                        onShare = { FileShareHelper.shareFiles(context, listOf(filePath), shareTitle) }
                    )
                }
                is ViewerContent.TextData -> {
                    TextEditorViewerContent(
                        textData = c,
                        baseFile = file,
                        editedText = editedText,
                        isEditing = isEditing,
                        showMdPreview = showMdPreview,
                        showHtmlLive = showHtmlLive,
                    showCsvTable = showCsvTable,
                        wordWrap = wordWrap,
                        showFindBar = showFindBar,
                        findQuery = findQuery,
                        onFindQueryChange = { findQuery = it },
                        onCloseFind = {
                            showFindBar = false
                            findQuery = ""
                        },
                        onTextChange = {
                            editedText = it
                            hasUnsavedChanges = (it != c.text)
                        },
                        onToggleMdPreview = { showMdPreview = it },
                        onToggleHtmlLive = { showHtmlLive = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun TextEditorViewerContent(
    textData: ViewerContent.TextData,
    baseFile: File,
    editedText: String,
    isEditing: Boolean,
    showMdPreview: Boolean,
    showHtmlLive: Boolean,
    showCsvTable: Boolean,
    wordWrap: Boolean,
    showFindBar: Boolean,
    findQuery: String,
    onFindQueryChange: (String) -> Unit,
    onCloseFind: () -> Unit,
    onTextChange: (String) -> Unit,
    onToggleMdPreview: (Boolean) -> Unit,
    onToggleHtmlLive: (Boolean) -> Unit
) {
    val colors = LocalVmColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        if (textData.truncated) {
            Surface(color = colors.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.viewer_truncated_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.warning,
                    modifier = Modifier.padding(horizontal = VmDimens.space4, vertical = VmDimens.space2)
                )
            }
        }

        if (showFindBar && !isEditing) {
            val matchCount = remember(textData.text, findQuery) {
                if (findQuery.isBlank()) 0
                else Regex(Regex.escape(findQuery), RegexOption.IGNORE_CASE)
                    .findAll(textData.text)
                    .count()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(horizontal = VmDimens.space3, vertical = VmDimens.space2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
            ) {
                VmSoftTextField(
                    value = findQuery,
                    onValueChange = onFindQueryChange,
                    placeholder = stringResource(R.string.viewer_find_placeholder),
                    leadingIcon = Icons.Outlined.Search,
                    autoFocus = true,
                    shape = VmShapes.large,
                    modifier = Modifier.weight(1f)
                )
                if (findQuery.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.viewer_find_matches, matchCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
                IconButton(onClick = onCloseFind) {
                    Icon(Icons.Outlined.Close, contentDescription = null)
                }
            }
            HorizontalDivider(color = colors.outline)
        }

        if (textData.isCsv && showCsvTable && !isEditing && textData.csvTable != null) {
            TableGridPreview(
                sheet = textData.csvTable,
                showRowNumbers = true,
                modifier = Modifier.fillMaxSize()
            )
        } else if (textData.isHtml && showHtmlLive && !isEditing) {
            HtmlLiveWebView(
                html = editedText,
                baseFile = baseFile,
                modifier = Modifier.fillMaxSize()
            )
        } else if (textData.isMarkdown && showMdPreview && !isEditing) {
            val mdContext = LocalContext.current
            val mdKey = "${baseFile.absolutePath}#md"
            val mdInitialScroll = remember(mdKey) { ScrollMemory.getFileScroll(mdContext, mdKey) }
            val mdScrollState = rememberScrollState(initial = mdInitialScroll)
            LaunchedEffect(mdKey, mdScrollState) {
                snapshotFlow { mdScrollState.value }
                    .distinctUntilChanged()
                    .collectLatest { value ->
                        delay(200)
                        ScrollMemory.saveFileScroll(mdContext, mdKey, value)
                    }
            }
            var mdTextScale by remember(mdKey) { mutableFloatStateOf(1f) }
            val mdBaseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = mdBaseDensity.density,
                    fontScale = mdBaseDensity.fontScale * mdTextScale
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .pinchScaleGesture(
                            currentScale = { mdTextScale },
                            minScale = 0.75f,
                            maxScale = 2.2f,
                            onScaleChange = { mdTextScale = it }
                        )
                        .verticalScroll(mdScrollState)
                        .padding(VmDimens.space4)
                ) {
                    MarkdownRenderer(markdown = editedText)
                }
            }
        } else if (isEditing) {
            val lines = remember(editedText) { editedText.lines() }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(VmDimens.space3)
            ) {
                LineNumbersColumn(lineCount = lines.size)
                Spacer(modifier = Modifier.width(VmDimens.space3))
                BasicTextField(
                    value = editedText,
                    onValueChange = onTextChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        color = colors.textPrimary
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (wordWrap) Modifier.fillMaxWidth()
                            else Modifier.horizontalScroll(rememberScrollState())
                        )
                )
            }
        } else {
            val displayLines = remember(editedText) { editedText.lines() }
            val highlighted = remember(editedText, findQuery, colors.surfaceVariant) {
                buildHighlightedText(editedText, findQuery, colors.surfaceVariant)
            }
            val txtContext = LocalContext.current
            val txtKey = "${baseFile.absolutePath}#txt"
            val txtInitialScroll = remember(txtKey) { ScrollMemory.getFileScroll(txtContext, txtKey) }
            val txtScrollState = rememberScrollState(initial = txtInitialScroll)
            LaunchedEffect(txtKey, txtScrollState) {
                snapshotFlow { txtScrollState.value }
                    .distinctUntilChanged()
                    .collectLatest { value ->
                        delay(200)
                        ScrollMemory.saveFileScroll(txtContext, txtKey, value)
                    }
            }
            var txtScale by remember(txtKey) { mutableFloatStateOf(1f) }
            val txtBaseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = txtBaseDensity.density,
                    fontScale = txtBaseDensity.fontScale * txtScale
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .pinchScaleGesture(
                            currentScale = { txtScale },
                            minScale = 0.75f,
                            maxScale = 2.2f,
                            onScaleChange = { txtScale = it }
                        )
                        .verticalScroll(txtScrollState)
                        .padding(VmDimens.space3)
                ) {
                    LineNumbersColumn(lineCount = displayLines.size)
                    Spacer(modifier = Modifier.width(VmDimens.space3))
                    Text(
                        text = highlighted,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        color = colors.textPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (wordWrap) Modifier.fillMaxWidth()
                                else Modifier.horizontalScroll(rememberScrollState())
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun LineNumbersColumn(lineCount: Int) {
    val colors = LocalVmColors.current
    val numbers = remember(lineCount) {
        (1..lineCount.coerceAtLeast(1)).joinToString("\n")
    }
    Text(
        text = numbers,
        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        color = colors.textSecondary
    )
}

private fun buildHighlightedText(
    text: String,
    query: String,
    highlightColor: Color
): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        val regex = Regex(Regex.escape(query), RegexOption.IGNORE_CASE)
        regex.findAll(text).forEach { match ->
            addStyle(
                style = SpanStyle(background = highlightColor),
                start = match.range.first,
                end = match.range.last + 1
            )
        }
    }
}

@Composable
private fun PdfPageCard(
    renderer: PdfRenderer,
    lock: Any,
    pageIndex: Int,
    totalPages: Int
) {
    val colors = LocalVmColors.current
    val pageBitmap by produceState<ImageBitmap?>(initialValue = null, renderer, pageIndex) {
        value = withContext(Dispatchers.IO) {
            synchronized(lock) {
                runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        val targetWidth = 1080
                        val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                        val targetHeight = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = VmShapes.medium,
        colors = CardDefaults.cardColors(containerColor = colors.surface)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val bmp = pageBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = stringResource(R.string.viewer_pdf_page_count, pageIndex + 1, totalPages),
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.75f),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingStateView()
                }
            }
            Text(
                text = stringResource(R.string.viewer_pdf_page_count, pageIndex + 1, totalPages),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(horizontal = VmDimens.space3, vertical = VmDimens.space2)
            )
        }
    }
}

@Composable
private fun ApkInspectorContent(
    apk: ViewerContent.ApkData,
    onInstall: () -> Unit,
    onShare: () -> Unit
) {
    val colors = LocalVmColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(VmDimens.space4),
        verticalArrangement = Arrangement.spacedBy(VmDimens.space3)
    ) {
        Card(
            shape = VmShapes.large,
            colors = CardDefaults.cardColors(containerColor = colors.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(VmDimens.space4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VmDimens.space4)
            ) {
                Box(
                    modifier = Modifier
                        .size(VmDimens.space12)
                        .clip(VmShapes.medium)
                        .background(colors.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (apk.icon != null) {
                        Image(
                            bitmap = apk.icon,
                            contentDescription = apk.appName,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Outlined.Android,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(VmDimens.space8)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    SmartAutoScrollTitle(
                        text = apk.appName,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = apk.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(VmDimens.space1))
                    Text(
                        text = if (apk.installedVersion != null) {
                            stringResource(R.string.apk_installed_status, apk.installedVersion)
                        } else {
                            stringResource(R.string.apk_not_installed)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (apk.installedVersion != null) colors.success else colors.textSecondary
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
        ) {
            Button(
                onClick = onInstall,
                modifier = Modifier
                    .weight(1f)
                    .height(VmDimens.buttonHeight)
            ) {
                Icon(Icons.Outlined.InstallMobile, contentDescription = null)
                Spacer(modifier = Modifier.width(VmDimens.space2))
                Text(stringResource(R.string.apk_install_action))
            }
            Button(
                onClick = onShare,
                modifier = Modifier.height(VmDimens.buttonHeight)
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(VmDimens.space2))
                Text(stringResource(R.string.explorer_action_share))
            }
        }

        Card(
            shape = VmShapes.medium,
            colors = CardDefaults.cardColors(containerColor = colors.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(VmDimens.space4),
                verticalArrangement = Arrangement.spacedBy(VmDimens.space2)
            ) {
                ApkMetaRow(stringResource(R.string.apk_package_name), apk.packageName)
                ApkMetaRow(stringResource(R.string.apk_version), "${apk.versionName} (${apk.versionCode})")
                ApkMetaRow(stringResource(R.string.apk_sdk_info), "${apk.minSdk} / ${apk.targetSdk}")
                ApkMetaRow(stringResource(R.string.apk_file_size), FileFormatters.formatBytes(apk.sizeBytes))
            }
        }

        Card(
            shape = VmShapes.medium,
            colors = CardDefaults.cardColors(containerColor = colors.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(VmDimens.space4),
                verticalArrangement = Arrangement.spacedBy(VmDimens.space2)
            ) {
                Text(
                    text = stringResource(R.string.apk_permissions_header, apk.permissions.size),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary
                )
                HorizontalDivider(color = colors.outline)
                if (apk.permissions.isEmpty()) {
                    Text(
                        text = stringResource(R.string.apk_no_permissions),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                } else {
                    apk.permissions.forEach { perm ->
                        Text(
                            text = perm.removePrefix("android.permission."),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ApkMetaRow(label: String, value: String) {
    val colors = LocalVmColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.width(VmDimens.space3))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Suppress("DEPRECATION")
private fun loadApkInfo(context: android.content.Context, file: File): ViewerContent.ApkData? = runCatching {
    val pm = context.packageManager
    val pkgInfo = pm.getPackageArchiveInfo(
        file.absolutePath,
        PackageManager.GET_PERMISSIONS or PackageManager.GET_META_DATA
    ) ?: return@runCatching null

    val appInfo = pkgInfo.applicationInfo
    val label = if (appInfo != null) {
        appInfo.sourceDir = file.absolutePath
        appInfo.publicSourceDir = file.absolutePath
        appInfo.loadLabel(pm).toString()
    } else {
        file.nameWithoutExtension
    }

    val iconBitmap = appInfo?.loadIcon(pm)?.let { drawable ->
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bmp.asImageBitmap()
    }

    val installedVer = runCatching {
        pm.getPackageInfo(pkgInfo.packageName, 0).versionName
    }.getOrNull()

    ViewerContent.ApkData(
        appName = label,
        packageName = pkgInfo.packageName.orEmpty(),
        versionName = pkgInfo.versionName ?: "—",
        versionCode = PackageInfoCompat.getLongVersionCode(pkgInfo),
        minSdk = appInfo?.minSdkVersion ?: 0,
        targetSdk = appInfo?.targetSdkVersion ?: 0,
        sizeBytes = file.length(),
        installedVersion = installedVer,
        permissions = pkgInfo.requestedPermissions?.toList().orEmpty(),
        icon = iconBitmap
    )
}.getOrNull()


private class VmHtmlClipboardBridge(
    private val context: Context,
    private val scrollKey: String
) {
    @JavascriptInterface
    fun copyText(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("code", text))
    }

    @JavascriptInterface
    fun saveScroll(scrollY: Int) {
        ScrollMemory.saveFileScroll(context, scrollKey, scrollY)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HtmlLiveWebView(
    html: String,
    baseFile: File,
    modifier: Modifier = Modifier
) {
    val baseUrl = remember(baseFile.absolutePath) {
        val parent = baseFile.parentFile
        if (parent != null) "file://${parent.absolutePath}/" else "file:///"
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = true
                settings.allowContentAccess = true
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.setSupportMultipleWindows(false)
                val htmlScrollKey = "${baseFile.absolutePath}#html"
                val savedScrollY = ScrollMemory.getFileScroll(ctx.applicationContext, htmlScrollKey)
                addJavascriptInterface(VmHtmlClipboardBridge(ctx.applicationContext, htmlScrollKey), "VmBridge")
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        // Patch navigator.clipboard.writeText so HTML Copy buttons work inside WebView
                        view?.evaluateJavascript(
                            """
                            (function() {
                              if (window.VmBridge) {
                                var poly = function(txt) {
                                  window.VmBridge.copyText(String(txt || ''));
                                  return Promise.resolve();
                                };
                                try {
                                  if (navigator.clipboard && navigator.clipboard.writeText) {
                                    navigator.clipboard.writeText = poly;
                                  } else {
                                    Object.defineProperty(navigator, 'clipboard', {
                                      value: { writeText: poly },
                                      configurable: true
                                    });
                                  }
                                } catch (e) {
                                  window.vmCopy = poly;
                                }
                              }
                              // Universal horizontal scroll + nowrap code pills for HTML tables
                              try {
                                if (!document.getElementById('vm-table-enhance-style')) {
                                  var st = document.createElement('style');
                                  st.id = 'vm-table-enhance-style';
                                  st.textContent =
                                    '.vm-table-scroll{width:100%;max-width:100%;overflow-x:auto;-webkit-overflow-scrolling:touch;margin:10px 0;border-radius:8px;}' +
                                    '.vm-table-scroll>table{width:max-content;min-width:100%;border-collapse:collapse;}' +
                                    '.vm-table-scroll th,.vm-table-scroll td code,.vm-table-scroll th code{white-space:nowrap;word-break:normal;overflow-wrap:normal;}' +
                                    '.vm-table-scroll td{word-break:normal;overflow-wrap:normal;}';
                                  (document.head || document.documentElement).appendChild(st);
                                }
                                var tables = document.querySelectorAll('table');
                                for (var ti = 0; ti < tables.length; ti++) {
                                  var tb = tables[ti];
                                  if (tb.getAttribute('data-vm-scroll-wrapped') === '1') continue;
                                  var parent = tb.parentElement;
                                  if (parent && parent.classList && parent.classList.contains('vm-table-scroll')) continue;
                                  var wrap = document.createElement('div');
                                  wrap.className = 'vm-table-scroll';
                                  parent.insertBefore(wrap, tb);
                                  wrap.appendChild(tb);
                                  tb.setAttribute('data-vm-scroll-wrapped', '1');
                                }
                              } catch (e) {}
                              var savedY = $savedScrollY;
                              if (savedY > 0) {
                                setTimeout(function() { window.scrollTo(0, savedY); }, 80);
                              }
                              var scrollTimer = null;
                              window.addEventListener('scroll', function() {
                                if (scrollTimer) clearTimeout(scrollTimer);
                                scrollTimer = setTimeout(function() {
                                  if (window.VmBridge) {
                                    var y = Math.round(window.scrollY || document.documentElement.scrollTop || 0);
                                    window.VmBridge.saveScroll(y);
                                  }
                                }, 200);
                              }, { passive: true });
                            })();
                            """.trimIndent(),
                            null
                        )
                    }
                }
                tag = html
                loadDataWithBaseURL(baseUrl, html, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            if (webView.tag != html) {
                webView.tag = html
                webView.loadDataWithBaseURL(baseUrl, html, "text/html", "UTF-8", null)
            }
        }
    )
}


private fun decodeSampledViewerBitmap(path: String, maxEdgePx: Int): android.graphics.Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    var sample = 1
    while (bounds.outWidth / sample > maxEdgePx || bounds.outHeight / sample > maxEdgePx) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    BitmapFactory.decodeFile(path, opts)
}.getOrNull()
