package com.vm.fileexplorer.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.ThemePreferences
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmFileExplorerTheme
import com.vm.fileexplorer.core.ui.theme.VmShapes
import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.FileItem

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileListRow(
    item: FileItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    compact: Boolean = false,
    dropTargetHighlighted: Boolean = false
) {
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val thumbnail by rememberFileThumbnail(item = item, context = context)
    val selectedStateDesc = if (selected) stringResource(R.string.item_selected_cd, item.name) else ""
    val rowBg = when {
        dropTargetHighlighted -> colors.primary.copy(alpha = 0.18f)
        selected -> colors.primary.copy(alpha = 0.12f)
        else -> colors.surface
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = VmDimens.minTouchTarget)
            .clip(VmShapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (selected) null else onLongClick
            )
            .then(dragModifier)
            .semantics {
                if (selected) stateDescription = selectedStateDesc
            }
            .alpha(if (item.isHidden) 0.72f else 1f),
        shape = VmShapes.medium,
        color = rowBg,
        border = if (dropTargetHighlighted) BorderStroke(VmDimens.borderWidth * 2, colors.primary) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = VmDimens.space3,
                    vertical = if (compact) VmDimens.space2 else VmDimens.space3
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
        ) {
            val thumbShape = if (item.isDirectory || selected) CircleShape else VmShapes.small
            val folderBadge = if (!selected && item.isDirectory) { if (item.isLocked) Icons.Outlined.Lock else folderBadgeIcon(item.name) } else null
            Box(
                modifier = Modifier.size(if (compact) 32.dp else 38.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(thumbShape)
                        .background(if (selected) colors.primary else if (item.isDirectory || thumbnail != null) colors.surfaceVariant else androidx.compose.ui.graphics.Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = thumbnail
                    if (!selected && bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = if (item.category == FileCategory.APK) ContentScale.Fit else ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (!selected && !item.isDirectory) {
                        FileTypeIconBadge(
                            fileName = item.name,
                            extension = item.extension,
                            category = item.category,
                            size = if (compact) 28.dp else 34.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (selected) Icons.Outlined.CheckCircle else FileFormatters.iconForCategory(item.category),
                            contentDescription = null,
                            tint = if (selected) colors.onPrimary else colors.primary,
                            modifier = Modifier.size(if (compact) VmDimens.iconCompact else VmDimens.iconDefault)
                        )
                    }
                }
                if (folderBadge != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (item.isLocked) colors.error else colors.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = folderBadge,
                            contentDescription = null,
                            tint = colors.onPrimary,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val lockedLabel = stringResource(R.string.folder_locked_badge)
                val meta = if (item.isDirectory) {
                    if (item.isLocked) "$lockedLabel • ${FileFormatters.formatDate(item.lastModifiedMs)}"
                    else FileFormatters.formatDate(item.lastModifiedMs)
                } else {
                    "${FileFormatters.formatBytes(item.sizeBytes)} • ${FileFormatters.formatDate(item.lastModifiedMs)}"
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.isDirectory && item.childCount != null) {
                Text(
                    text = "(${FileFormatters.formatIndianCount(item.childCount)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileGridTile(
    item: FileItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    dropTargetHighlighted: Boolean = false
) {
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val thumbnail by rememberFileThumbnail(item = item, context = context)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(VmShapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (selected) null else onLongClick
            )
            .then(dragModifier)
            .alpha(if (item.isHidden) 0.72f else 1f),
        shape = VmShapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = when {
                dropTargetHighlighted -> colors.primary.copy(alpha = 0.18f)
                selected -> colors.primary.copy(alpha = 0.12f)
                else -> colors.surface
            }
        ),
        border = BorderStroke(
            width = if (dropTargetHighlighted) VmDimens.borderWidth * 2 else VmDimens.borderWidth,
            color = if (dropTargetHighlighted) colors.primary else colors.outline
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(VmDimens.space3),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val thumbShape = if (item.isDirectory || selected) CircleShape else VmShapes.small
            Box(
                modifier = Modifier
                    .size(VmDimens.space12)
                    .clip(thumbShape)
                    .background(if (selected) colors.primary else if (item.isDirectory || thumbnail != null) colors.surfaceVariant else androidx.compose.ui.graphics.Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumbnail
                if (!selected && bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = if (item.category == FileCategory.APK) ContentScale.Fit else ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (!selected && !item.isDirectory) {
                    FileTypeIconBadge(
                        fileName = item.name,
                        extension = item.extension,
                        category = item.category,
                        size = 42.dp
                    )
                } else {
                    Icon(
                        imageVector = if (selected) Icons.Outlined.CheckCircle else FileFormatters.iconForCategory(item.category),
                        contentDescription = null,
                        tint = if (selected) colors.onPrimary else colors.primary,
                        modifier = Modifier.size(VmDimens.iconDefault)
                    )
                }
            }
            Spacer(modifier = Modifier.height(VmDimens.space2))
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(VmDimens.space1))
            Text(
                text = if (item.isDirectory) {
                    if (item.isLocked) stringResource(R.string.folder_locked_badge)
                    else item.childCount?.let {
                        stringResource(R.string.folder_items_count, FileFormatters.formatIndianCount(it))
                    } ?: ""
                } else {
                    FileFormatters.formatBytes(item.sizeBytes)
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FileListRowPreview() {
    VmFileExplorerTheme(preferences = ThemePreferences()) {
        Column(
            modifier = Modifier.padding(VmDimens.space3),
            verticalArrangement = Arrangement.spacedBy(VmDimens.space2)
        ) {
            FileListRow(
                item = FileItem("Downloads", "/storage/emulated/0/Downloads", true, 0L, 1734240000000L, "", false, FileCategory.FOLDER, 24),
                selected = false,
                onClick = {},
                onLongClick = {}
            )
            FileListRow(
                item = FileItem("backup_2026.zip", "/storage/emulated/0/backup_2026.zip", false, 15_400_000L, 1734240000000L, "zip", false, FileCategory.ARCHIVE),
                selected = true,
                onClick = {},
                onLongClick = {}
            )
        }
    }
}

private fun folderBadgeIcon(name: String): ImageVector? {
    val lower = name.lowercase()
    return when {
        "download" in lower -> Icons.Outlined.Download
        lower == "dcim" || "picture" in lower || "photo" in lower || "image" in lower || "screenshot" in lower -> Icons.Outlined.Image
        "music" in lower || "song" in lower || "audio" in lower || "ringtone" in lower -> Icons.Outlined.AudioFile
        "movie" in lower || "video" in lower -> Icons.Outlined.Movie
        "document" in lower || "doc" in lower || "pdf" in lower -> Icons.Outlined.Description
        "bluetooth" in lower -> Icons.Outlined.Bluetooth
        lower == "android" -> Icons.Outlined.Android
        else -> null
    }
}
