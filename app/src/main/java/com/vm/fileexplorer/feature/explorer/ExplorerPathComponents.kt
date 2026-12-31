package com.vm.fileexplorer.feature.explorer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.core.ui.components.VmSoftTextField
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmGlass
import com.vm.fileexplorer.data.filesystem.StorageRoot
import com.vm.fileexplorer.data.filesystem.ZipEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BreadcrumbBar(
    path: String,
    onNavigateTo: (String) -> Unit,
    onLongClickPath: ((String) -> Unit)? = null
) {
    val colors = LocalVmColors.current
    val segments = remember(path) {
        val parsedZip = ZipEngine.parseVirtualPath(path)
        if (parsedZip != null) {
            val (zipFilePath, inner) = parsedZip
            val list = mutableListOf(File(zipFilePath).name to ZipEngine.buildVirtualPath(zipFilePath))
            var acc = ""
            inner.split('/').filter { it.isNotEmpty() }.forEach { part ->
                acc = if (acc.isEmpty()) part else "$acc/$part"
                list.add(part to ZipEngine.buildVirtualPath(zipFilePath, acc))
            }
            list
        } else {
            val parts = path.split(File.separatorChar).filter { it.isNotEmpty() }
            val built = mutableListOf<Pair<String, String>>()
            var acc = ""
            parts.forEach { part ->
                acc += "/$part"
                built.add(part to acc)
            }
            built
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = VmDimens.space3, vertical = VmDimens.space2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VmDimens.space1)
    ) {
        segments.forEachIndexed { idx, (label, targetPath) ->
            if (idx > 0) {
                Text(text = "/", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (idx == segments.lastIndex) colors.primary else colors.textSecondary,
                modifier = Modifier
                    .combinedClickable(
                        onClick = { onNavigateTo(targetPath) },
                        onLongClick = onLongClickPath?.let { handler -> { handler(targetPath) } }
                    )
                    .padding(horizontal = VmDimens.space1, vertical = VmDimens.space1)
            )
        }
    }
}

internal fun copyPathToClipboard(context: Context, label: String, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
}

internal fun readTextFromClipboard(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    return cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
}

internal fun sharePathText(context: Context, text: String, chooserTitle: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}

internal fun formatReadablePath(path: String, roots: List<StorageRoot>): String {
    val matched = roots.firstOrNull { path.startsWith(it.path) } ?: return path
    val rel = path.removePrefix(matched.path).trimStart('/')
    return if (rel.isEmpty()) matched.name else "${matched.name}/$rel"
}

@Composable
internal fun JumpToPathDialog(
    initialPath: String,
    onDismiss: () -> Unit,
    onJump: (String) -> Unit
) {
    val colors = LocalVmColors.current
    val context = LocalContext.current
    var input by remember { mutableStateOf(initialPath) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VmGlass.surfaceColor(colors),
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.jump_to_path_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                VmSoftTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = stringResource(R.string.jump_to_path_placeholder),
                    leadingIcon = Icons.Outlined.Folder,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = {
                        readTextFromClipboard(context)?.let { input = it }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(VmDimens.space1))
                    Text(stringResource(R.string.jump_to_path_paste))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onJump(input) }) {
                Text(stringResource(R.string.jump_to_path_go))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

internal data class FolderStatsSnapshot(
    val folderCount: Int,
    val fileCount: Int,
    val totalBytes: Long,
    val isRecursive: Boolean = false
)

private suspend fun calculateRecursiveStats(rootDir: File): FolderStatsSnapshot {
    var folders = 0
    var files = 0
    var bytes = 0L
    val stack = ArrayDeque<File>()
    stack.add(rootDir)
    while (stack.isNotEmpty()) {
        coroutineContext.ensureActive()
        val dir = stack.removeLast()
        val children = dir.listFiles().orEmpty()
        for (child in children) {
            if (child.isDirectory) {
                folders++
                stack.add(child)
            } else {
                files++
                bytes += child.length()
            }
        }
    }
    return FolderStatsSnapshot(folders, files, bytes, isRecursive = true)
}

@Composable
internal fun FolderPropertiesDialog(
    currentPath: String,
    storageRoots: List<StorageRoot>,
    onCopy: (label: String, value: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalVmColors.current
    val parsedZip = remember(currentPath) { ZipEngine.parseVirtualPath(currentPath) }
    var stats by remember(currentPath) { mutableStateOf<FolderStatsSnapshot?>(null) }
    var calculateDeep by remember(currentPath) { mutableStateOf(false) }

    LaunchedEffect(currentPath, calculateDeep) {
        stats = withContext(Dispatchers.IO) {
            if (parsedZip != null) {
                val zFile = File(parsedZip.first)
                FolderStatsSnapshot(0, 1, zFile.length(), isRecursive = false)
            } else if (calculateDeep) {
                calculateRecursiveStats(File(currentPath))
            } else {
                val dir = File(currentPath)
                val children = dir.listFiles().orEmpty()
                var folders = 0
                var files = 0
                var bytes = 0L
                children.forEach { child ->
                    if (child.isDirectory) {
                        folders++
                    } else {
                        files++
                        bytes += child.length()
                    }
                }
                FolderStatsSnapshot(folders, files, bytes, isRecursive = false)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VmGlass.surfaceColor(colors),
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.folder_props_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                if (parsedZip != null) {
                    val (zipFilePath, innerPath) = parsedZip
                    val innerDisplay = if (innerPath.isBlank()) "/" else "/$innerPath"
                    PropsRow(
                        label = stringResource(R.string.folder_props_zip_archive),
                        value = File(zipFilePath).name,
                        onCopy = { onCopy("ZIP name", File(zipFilePath).name) }
                    )
                    PropsRow(
                        label = stringResource(R.string.folder_props_full_path),
                        value = zipFilePath,
                        onCopy = { onCopy("ZIP path", zipFilePath) }
                    )
                    PropsRow(
                        label = stringResource(R.string.folder_props_inner_path),
                        value = innerDisplay,
                        onCopy = { onCopy("Inner path", innerDisplay) }
                    )
                } else {
                    val readable = formatReadablePath(currentPath, storageRoots)
                    val name = File(currentPath).name.ifBlank { readable }
                    PropsRow(
                        label = stringResource(R.string.folder_props_name),
                        value = name,
                        onCopy = { onCopy("Folder name", name) }
                    )
                    PropsRow(
                        label = stringResource(R.string.folder_props_full_path),
                        value = currentPath,
                        onCopy = { onCopy("Folder path", currentPath) }
                    )
                    PropsRow(
                        label = stringResource(R.string.folder_props_readable_path),
                        value = readable,
                        onCopy = { onCopy("Location", readable) }
                    )
                    HorizontalDivider(color = colors.outline)
                    val snap = stats
                    PropsRow(
                        label = stringResource(R.string.folder_props_contents),
                        value = if (snap == null) stringResource(R.string.folder_props_calculating)
                        else stringResource(R.string.folder_props_contents_value, snap.folderCount, snap.fileCount),
                        onCopy = null
                    )
                    PropsRow(
                        label = stringResource(R.string.folder_props_total_size),
                        value = if (snap == null) stringResource(R.string.folder_props_calculating)
                        else FileFormatters.formatBytes(snap.totalBytes),
                        onCopy = null
                    )
                    if (snap != null && !snap.isRecursive && snap.folderCount > 0 && !calculateDeep) {
                        TextButton(
                            onClick = {
                                stats = null
                                calculateDeep = true
                            }
                        ) {
                            Text(stringResource(R.string.folder_props_calc_deep))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
internal fun PropsRow(
    label: String,
    value: String,
    onCopy: (() -> Unit)?
) {
    val colors = LocalVmColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textPrimary
            )
        }
        if (onCopy != null) {
            IconButton(
                onClick = onCopy,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = stringResource(R.string.path_menu_copy_full),
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
