package com.vm.fileexplorer.feature.viewer

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.components.ErrorStateView
import com.vm.fileexplorer.core.ui.components.LoadingStateView
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.FileShareHelper
import com.vm.fileexplorer.data.filesystem.LocalFileDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface ViewerContent {
    data object Loading : ViewerContent
    data class TextData(val text: String, val truncated: Boolean) : ViewerContent
    data class ImageData(val bitmap: ImageBitmap) : ViewerContent
    data object Unsupported : ViewerContent
    data class Error(val message: String) : ViewerContent
}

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
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedMsg = stringResource(R.string.viewer_copied_msg)
    val shareTitle = stringResource(R.string.explorer_action_share)
    val openWithTitle = stringResource(R.string.explorer_action_open_with)

    LaunchedEffect(filePath) {
        content = withContext(Dispatchers.IO) {
            try {
                if (!file.exists()) return@withContext ViewerContent.Error(filePath)
                val cat = LocalFileDataSource.detectCategory(file.extension)
                when (cat) {
                    FileCategory.IMAGE -> {
                        val bmp = BitmapFactory.decodeFile(file.absolutePath)
                        if (bmp != null) ViewerContent.ImageData(bmp.asImageBitmap())
                        else ViewerContent.Unsupported
                    }
                    FileCategory.CODE, FileCategory.DOCUMENT, FileCategory.OTHER -> {
                        val maxBytes = 512 * 1024
                        val truncated = file.length() > maxBytes
                        val bytes = file.inputStream().use { it.readNBytes(maxBytes) }
                        ViewerContent.TextData(bytes.decodeToString(), truncated)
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
                    Text(
                        text = file.name.ifEmpty { stringResource(R.string.viewer_title) },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                },
                actions = {
                    val textState = content as? ViewerContent.TextData
                    if (textState != null) {
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(textState.text))
                            scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                        }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.viewer_copy_text))
                        }
                    }
                    IconButton(onClick = { FileShareHelper.shareFiles(context, listOf(filePath), shareTitle) }) {
                        Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.explorer_action_share))
                    }
                    IconButton(onClick = { FileShareHelper.openWith(context, filePath, openWithTitle) }) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = stringResource(R.string.explorer_action_open_with))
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
                            Spacer(modifier = Modifier.padding(start = VmDimens.space2))
                            Text(stringResource(R.string.viewer_open_with))
                        }
                    }
                }
                is ViewerContent.Error -> ErrorStateView(message = c.message, onRetry = onBack)
                is ViewerContent.ImageData -> {
                    Image(
                        bitmap = c.bitmap,
                        contentDescription = file.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(VmDimens.space3)
                            .align(Alignment.Center)
                    )
                }
                is ViewerContent.TextData -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(VmDimens.space4)
                    ) {
                        if (c.truncated) {
                            Text(
                                text = stringResource(R.string.viewer_truncated_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.warning,
                                modifier = Modifier.padding(bottom = VmDimens.space2)
                            )
                        }
                        Text(
                            text = c.text,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            color = colors.textPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        )
                    }
                }
            }
        }
    }
}
