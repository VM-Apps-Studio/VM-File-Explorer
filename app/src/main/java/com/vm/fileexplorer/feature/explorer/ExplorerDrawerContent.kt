package com.vm.fileexplorer.feature.explorer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.data.filesystem.BookmarkItem
import com.vm.fileexplorer.data.filesystem.QuickFilter
import com.vm.fileexplorer.data.filesystem.StorageRoot
import com.vm.fileexplorer.data.filesystem.TrashManager

@Composable
fun ExplorerDrawerContent(
    currentPath: String?,
    storageRoots: List<StorageRoot>,
    bookmarks: List<BookmarkItem>,
    onSelectPath: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenWifiShare: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenGallery: (() -> Unit)?
) {
    val colors = LocalVmColors.current
    ModalDrawerSheet(
        drawerContainerColor = colors.surface,
        drawerContentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(vertical = VmDimens.space4)
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                color = colors.primary,
                modifier = Modifier.padding(horizontal = VmDimens.space4, vertical = VmDimens.space2)
            )
            HorizontalDivider(color = colors.outline)

            if (storageRoots.isNotEmpty()) {
                DrawerSectionTitle(stringResource(R.string.drawer_storage_section))
                storageRoots.forEach { root ->
                    val usedFraction = if (root.totalBytes > 0L) {
                        ((root.totalBytes - root.freeBytes).toFloat() / root.totalBytes).coerceIn(0f, 1f)
                    } else 0f
                    NavigationDrawerItem(
                        selected = currentPath == root.path,
                        onClick = { onSelectPath(root.path) },
                        icon = {
                            Icon(
                                imageVector = if (root.isRemovable) Icons.Outlined.SdStorage else Icons.Outlined.Storage,
                                contentDescription = null
                            )
                        },
                        label = {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(text = root.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (root.totalBytes > 0L) {
                                    Spacer(modifier = Modifier.height(VmDimens.space1))
                                    LinearProgressIndicator(
                                        progress = { usedFraction },
                                        modifier = Modifier.fillMaxWidth(),
                                        color = colors.primary
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.drawer_free_space,
                                            FileFormatters.formatBytes(root.freeBytes),
                                            FileFormatters.formatBytes(root.totalBytes)
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        },
                        modifier = Modifier.padding(horizontal = VmDimens.space3)
                    )
                }
                HorizontalDivider(color = colors.outline, modifier = Modifier.padding(vertical = VmDimens.space2))
            }

            // Quick Access: Recent, Recycle Bin, Media Categories
            DrawerSectionTitle(stringResource(R.string.drawer_quick_section))
            val quickItems = listOf(
                Triple(QuickFilter.toVirtualPath(QuickFilter.RECENT), R.string.filter_recent, Icons.Outlined.History),
                Triple(TrashManager.TRASH_VIRTUAL_PATH, R.string.filter_trash, Icons.Outlined.DeleteOutline),
                Triple(QuickFilter.toVirtualPath(QuickFilter.IMAGE), R.string.cat_images, Icons.Outlined.Image),
                Triple(QuickFilter.toVirtualPath(QuickFilter.VIDEO), R.string.cat_videos, Icons.Outlined.VideoFile),
                Triple(QuickFilter.toVirtualPath(QuickFilter.AUDIO), R.string.cat_audio, Icons.Outlined.AudioFile),
                Triple(QuickFilter.toVirtualPath(QuickFilter.DOCUMENT), R.string.cat_documents, Icons.Outlined.Description),
                Triple(QuickFilter.toVirtualPath(QuickFilter.APK), R.string.cat_apks, Icons.Outlined.Android)
            )
            quickItems.forEach { (vPath, labelRes, icon) ->
                NavigationDrawerItem(
                    selected = currentPath == vPath,
                    onClick = { onSelectPath(vPath) },
                    icon = { Icon(icon, contentDescription = null) },
                    label = { Text(stringResource(labelRes)) },
                    modifier = Modifier.padding(horizontal = VmDimens.space3)
                )
            }

            HorizontalDivider(color = colors.outline, modifier = Modifier.padding(vertical = VmDimens.space2))
            DrawerSectionTitle(stringResource(R.string.drawer_bookmarks_section))
            bookmarks.forEach { bm ->
                NavigationDrawerItem(
                    selected = currentPath == bm.path,
                    onClick = { onSelectPath(bm.path) },
                    icon = { Icon(Icons.Outlined.BookmarkBorder, contentDescription = null) },
                    label = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = bm.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    },
                    badge = if (!bm.isDefault) {
                        {
                            IconButton(onClick = { onRemoveBookmark(bm.path) }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.drawer_remove_bookmark)
                                )
                            }
                        }
                    } else null,
                    modifier = Modifier.padding(horizontal = VmDimens.space3)
                )
            }

            HorizontalDivider(color = colors.outline, modifier = Modifier.padding(vertical = VmDimens.space2))
            DrawerSectionTitle(stringResource(R.string.drawer_tools_section))

            NavigationDrawerItem(
                selected = false,
                onClick = onOpenAnalyzer,
                icon = { Icon(Icons.Outlined.Analytics, contentDescription = null) },
                label = { Text(stringResource(R.string.action_open_analyzer)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )
            NavigationDrawerItem(
                selected = false,
                onClick = onOpenDuplicates,
                icon = { Icon(Icons.Outlined.FileCopy, contentDescription = null) },
                label = { Text(stringResource(R.string.action_open_duplicates)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )
            NavigationDrawerItem(
                selected = false,
                onClick = onOpenApps,
                icon = { Icon(Icons.Outlined.Apps, contentDescription = null) },
                label = { Text(stringResource(R.string.action_open_apps)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )
            NavigationDrawerItem(
                selected = false,
                onClick = onOpenWifiShare,
                icon = { Icon(Icons.Outlined.Wifi, contentDescription = null) },
                label = { Text(stringResource(R.string.action_open_wifi_share)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )
            NavigationDrawerItem(
                selected = false,
                onClick = onOpenAppearance,
                icon = { Icon(Icons.Outlined.Palette, contentDescription = null) },
                label = { Text(stringResource(R.string.action_open_appearance)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )
            if (onOpenGallery != null) {
                NavigationDrawerItem(
                    selected = false,
                    onClick = onOpenGallery,
                    icon = { Icon(Icons.Outlined.BugReport, contentDescription = null) },
                    label = { Text(stringResource(R.string.action_open_gallery)) },
                    modifier = Modifier.padding(horizontal = VmDimens.space3)
                )
            }
        }
    }
}

@Composable
private fun DrawerSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = LocalVmColors.current.textSecondary,
        modifier = Modifier.padding(horizontal = VmDimens.space4, vertical = VmDimens.space2)
    )
}
