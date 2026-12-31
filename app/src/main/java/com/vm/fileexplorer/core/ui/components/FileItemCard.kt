package com.vm.fileexplorer.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.vm.fileexplorer.feature.explorer.FolderOrderingHelper
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.ThemePreferences
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmFileExplorerTheme
import com.vm.fileexplorer.core.ui.theme.VmShapes
import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.FileItem
import com.vm.fileexplorer.data.local.StatusTag
import androidx.compose.foundation.layout.aspectRatio
import com.vm.fileexplorer.data.filesystem.ViewMode

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun FileListRow(
    item: FileItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    compact: Boolean = false,
    viewMode: ViewMode = ViewMode.LIST,
    isLastVisited: Boolean = false,
    isPinned: Boolean = false,
    customFolderColor: Color? = null,
    statusTags: List<StatusTag> = emptyList(),
    isCut: Boolean = false,
    showParentHint: Boolean = false,
    dropTargetHighlighted: Boolean = false
) {
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val rowSpec = FileViewSpecs.forMode(if (compact && viewMode == ViewMode.LIST) ViewMode.COMPACT else viewMode)
    val thumbnail by rememberFileThumbnail(item = item, context = context, targetPx = rowSpec.thumbnailPx)
    val selectedStateDesc = if (selected) stringResource(R.string.item_selected_cd, item.name) else ""
    val rowBg = when {
        dropTargetHighlighted -> colors.primary.copy(alpha = 0.18f)
        selected -> colors.primary.copy(alpha = 0.14f)
        isLastVisited -> colors.textPrimary.copy(alpha = 0.06f)
        else -> colors.surface
    }
    val folderTint = when {
        item.isLocked -> colors.error
        customFolderColor != null -> customFolderColor
        else -> colors.primary
    }
    val iconFootprint = rowSpec.listIconDp.dp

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
            .drawWithContent {
                drawContent()
                if (dropTargetHighlighted) {
                    val strokePx = 1.5.dp.toPx()
                    val r = 12.dp.toPx()
                    drawRoundRect(
                        color = colors.primary,
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(width = strokePx)
                    )
                }
            }
            .semantics {
                if (selected) stateDescription = selectedStateDesc
            }
            .alpha(when { isCut -> 0.45f; item.isHidden -> 0.72f; else -> 1f }),
        shape = VmShapes.medium,
        color = rowBg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = VmDimens.space3,
                    vertical = when { rowSpec.isDetails -> 10.dp; compact -> VmDimens.space2; else -> VmDimens.space3 }
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
        ) {
            val thumbShape = if (item.isDirectory) VmShapes.medium else VmShapes.small
            val folderBadge = if (item.isDirectory) {
                if (item.isLocked) Icons.Outlined.Lock else folderBadgeIcon(item.name)
            } else null

            Box(
                modifier = Modifier.size(iconFootprint),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(thumbShape)
                        .background(
                            when {
                                item.isDirectory -> folderTint.copy(alpha = 0.14f)
                                thumbnail != null -> colors.surfaceVariant
                                else -> Color.Transparent
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = thumbnail
                    val isPdfFile = item.extension.equals("pdf", ignoreCase = true)
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = if (item.category == FileCategory.APK || isPdfFile) ContentScale.Fit else ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (isPdfFile) Modifier.background(Color.White) else Modifier)
                        )
                        if (item.category == FileCategory.VIDEO) {
                            Box(
                                modifier = Modifier
                                    .size(if (compact) 16.dp else 18.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.56f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(if (compact) 11.dp else 12.dp)
                                )
                            }
                        }
                    } else if (!item.isDirectory) {
                        FileTypeIconBadge(
                            fileName = item.name,
                            extension = item.extension,
                            category = item.category,
                            size = iconFootprint
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = null,
                            tint = folderTint,
                            modifier = Modifier.size(if (compact) 20.dp else 24.dp)
                        )
                    }
                }
                if (folderBadge != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(if (compact) 14.dp else 15.dp)
                            .clip(CircleShape)
                            .background(folderTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = folderBadge,
                            contentDescription = null,
                            tint = colors.onPrimary,
                            modifier = Modifier.size(if (compact) 9.dp else 10.dp)
                        )
                    }
                } else if (thumbnail != null && item.extension.equals("pdf", ignoreCase = true)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFFD32F2F))
                            .padding(horizontal = 2.dp, vertical = 0.5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "PDF",
                            color = Color.White,
                            fontSize = 6.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 7.sp
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!item.isDirectory && customFolderColor != null) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(customFolderColor)
                        )
                    }
                    val displayName = remember(item.name, item.isDirectory, compact) {
                        smartMiddleEllipsize(
                            name = item.name,
                            maxChars = if (compact) 30 else 36,
                            isDirectory = item.isDirectory
                        )
                    }
                    Text(
                        text = displayName,
                        style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                        color = colors.textPrimary,
                        maxLines = if (rowSpec.isDetails) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    val isNew = remember(item.path, item.lastModifiedMs) {
                        FolderOrderingHelper.isRecentNewFile(item)
                    }
                    if (isNew) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.success.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.badge_new_file),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.success,
                                maxLines = 1
                            )
                        }
                    }
                }
                val lockedLabel = stringResource(R.string.folder_locked_badge)
                val parentHint = remember(item.path, showParentHint) {
                    if (!showParentHint) ""
                    else item.path.substringBeforeLast('/', "").substringAfterLast('/', "")
                }
                val baseMeta = if (item.isDirectory) {
                    if (item.isLocked) "$lockedLabel • ${FileFormatters.formatDate(item.lastModifiedMs)}"
                    else FileFormatters.formatDate(item.lastModifiedMs)
                } else {
                    "${FileFormatters.formatBytes(item.sizeBytes)} • ${FileFormatters.formatDate(item.lastModifiedMs)}"
                }
                val meta = if (parentHint.isNotEmpty()) "$baseMeta • $parentHint" else baseMeta
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (rowSpec.isDetails) {
                        val typeBadge = if (item.isDirectory) "DIR" else item.extension.uppercase().ifBlank { "FILE" }
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.primary.copy(alpha = 0.12f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = typeBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = colors.primary,
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    statusTags.forEach { tag ->
                        val tagColor = Color(tag.colorHex)
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .clip(RoundedCornerShape(4.dp))
                                .background(tagColor.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = tag.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = tagColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            if (isPinned) {
                Icon(
                    imageVector = Icons.Outlined.PushPin,
                    contentDescription = null,
                    tint = colors.primary.copy(alpha = 0.8f),
                    modifier = Modifier.size(14.dp)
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun FileGridTile(
    item: FileItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    isLastVisited: Boolean = false,
    isPinned: Boolean = false,
    customFolderColor: Color? = null,
    statusTags: List<StatusTag> = emptyList(),
    isCut: Boolean = false,
    dropTargetHighlighted: Boolean = false,
    viewMode: ViewMode = ViewMode.GRID_SMALL
) {
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val spec = FileViewSpecs.forMode(viewMode)
    val thumbnail by rememberFileThumbnail(item = item, context = context, targetPx = spec.thumbnailPx)
    val folderTint = when {
        item.isLocked -> colors.error
        customFolderColor != null -> customFolderColor
        else -> colors.primary
    }
    val iconFootprint = when {
        spec.isGallery -> 56.dp
        viewMode == ViewMode.GRID_LARGE -> 56.dp
        else -> 44.dp
    }
    val mediaAspect = spec.mediaAspectRatio(item.category)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(VmShapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (selected) null else onLongClick
            )
            .then(dragModifier)
            .alpha(when { isCut -> 0.45f; item.isHidden -> 0.72f; else -> 1f }),
        shape = VmShapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = when {
                dropTargetHighlighted -> colors.primary.copy(alpha = 0.18f)
                selected -> colors.primary.copy(alpha = 0.14f)
                isLastVisited -> colors.textPrimary.copy(alpha = 0.06f)
                else -> colors.surface
            }
        ),
        border = if (dropTargetHighlighted) {
            BorderStroke(width = 1.5.dp, color = colors.primary)
        } else null
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isPinned) {
                Icon(
                    imageVector = Icons.Outlined.PushPin,
                    contentDescription = null,
                    tint = colors.primary.copy(alpha = 0.8f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(13.dp)
                )
            }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spec.gridTilePaddingDp.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val thumbShape = if (item.isDirectory) VmShapes.medium else VmShapes.small
            val folderBadge = if (item.isDirectory) {
                if (item.isLocked) Icons.Outlined.Lock else folderBadgeIcon(item.name)
            } else null
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(mediaAspect),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(thumbShape)
                        .background(
                            when {
                                item.isDirectory -> folderTint.copy(alpha = 0.14f)
                                thumbnail != null -> colors.surfaceVariant
                                else -> Color.Transparent
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = thumbnail
                    val isPdfFile = item.extension.equals("pdf", ignoreCase = true)
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = if (item.category == FileCategory.APK || isPdfFile) ContentScale.Fit else ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (isPdfFile) Modifier.background(Color.White) else Modifier)
                        )
                        if (item.category == FileCategory.VIDEO) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.56f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    } else if (!item.isDirectory) {
                        FileTypeIconBadge(
                            fileName = item.name,
                            extension = item.extension,
                            category = item.category,
                            size = iconFootprint
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = null,
                            tint = folderTint,
                            modifier = Modifier.size(if (viewMode == ViewMode.GRID_SMALL) 36.dp else 52.dp)
                        )
                    }
                }
                if (folderBadge != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(folderTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = folderBadge,
                            contentDescription = null,
                            tint = colors.onPrimary,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                } else if (thumbnail != null && item.extension.equals("pdf", ignoreCase = true)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFFD32F2F))
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "PDF",
                            color = Color.White,
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 8.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(VmDimens.space2))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!item.isDirectory && customFolderColor != null) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(customFolderColor)
                    )
                }
                val gridDisplayName = remember(item.name, item.isDirectory, spec.isGallery) {
                    smartMiddleEllipsize(
                        name = item.name,
                        maxChars = if (spec.isGallery) 20 else 22,
                        isDirectory = item.isDirectory
                    )
                }
                Text(
                    text = gridDisplayName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            if (spec.showGridSubtitle) {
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
            if (statusTags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    statusTags.forEach { tag ->
                        val tagColor = Color(tag.colorHex)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(tagColor.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = tag.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = tagColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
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
