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
import android.os.Environment
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.Cloud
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmGlass
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.data.filesystem.BookmarkItem
import com.vm.fileexplorer.data.filesystem.QuickFilter
import com.vm.fileexplorer.data.filesystem.StorageRoot
import com.vm.fileexplorer.data.filesystem.PrivacyVaultManager
import com.vm.fileexplorer.data.filesystem.TrashManager
import androidx.compose.material.icons.outlined.FolderZip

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
    onOpenFtpClient: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenUserGuide: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenGallery: (() -> Unit)?,
    onOpenDocumentCanvas: (() -> Unit)? = null
) {
    val colors = LocalVmColors.current
    ModalDrawerSheet(
        drawerContainerColor = VmGlass.surfaceColor(colors, isElevated = false),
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

            // Quick Access: Recent, Downloads, Media Categories
            val downloadsPath = Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS
            ).absolutePath
            DrawerSectionTitle(stringResource(R.string.drawer_quick_section))
            val quickItems = listOf(
                Triple(QuickFilter.toVirtualPath(QuickFilter.RECENT), R.string.filter_recent, Icons.Outlined.History to Color(0xFF1976D2)),
                Triple(downloadsPath, R.string.drawer_downloads, Icons.Outlined.Download to Color(0xFF00897B)),
                Triple(QuickFilter.toVirtualPath(QuickFilter.IMAGE), R.string.cat_images, Icons.Outlined.Image to Color(0xFFD81B60)),
                Triple(QuickFilter.toVirtualPath(QuickFilter.VIDEO), R.string.cat_videos, Icons.Outlined.VideoFile to Color(0xFF8E24AA)),
                Triple(QuickFilter.toVirtualPath(QuickFilter.AUDIO), R.string.cat_audio, Icons.Outlined.AudioFile to Color(0xFFF4511E)),
                Triple(QuickFilter.toVirtualPath(QuickFilter.DOCUMENT), R.string.cat_documents, Icons.Outlined.Description to Color(0xFF1565C0)),
                Triple(QuickFilter.toVirtualPath(QuickFilter.APK), R.string.cat_apks, Icons.Outlined.Android to Color(0xFF2EBD6B)),
                Triple(QuickFilter.toVirtualPath(QuickFilter.ARCHIVE), R.string.cat_archives, Icons.Outlined.FolderZip to Color(0xFF5D4037))
            )
            quickItems.forEach { (vPath, labelRes, iconAndTint) ->
                NavigationDrawerItem(
                    selected = currentPath == vPath,
                    onClick = { onSelectPath(vPath) },
                    icon = { Icon(iconAndTint.first, contentDescription = null, tint = iconAndTint.second) },
                    label = { Text(stringResource(labelRes)) },
                    modifier = Modifier.padding(horizontal = VmDimens.space3)
                )
            }

            val customBookmarks = bookmarks.filter { !it.isDefault }
            if (customBookmarks.isNotEmpty()) {
                customBookmarks.forEach { bm ->
                    NavigationDrawerItem(
                        selected = currentPath == bm.path,
                        onClick = { onSelectPath(bm.path) },
                        icon = { Icon(Icons.Outlined.BookmarkBorder, contentDescription = null) },
                        label = {
                            Text(
                                text = bm.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        badge = {
                            IconButton(onClick = { onRemoveBookmark(bm.path) }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.drawer_remove_bookmark)
                                )
                            }
                        },
                        modifier = Modifier.padding(horizontal = VmDimens.space3)
                    )
                }
            }

            HorizontalDivider(color = colors.outline, modifier = Modifier.padding(vertical = VmDimens.space2))
            DrawerSectionTitle(stringResource(R.string.drawer_tools_section))

            NavigationDrawerItem(
                selected = false,
                onClick = onOpenAnalyzer,
                icon = { Icon(Icons.Outlined.Analytics, contentDescription = null, tint = Color(0xFF00838F)) },
                label = { Text(stringResource(R.string.action_open_analyzer)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )
            NavigationDrawerItem(
                selected = false,
                onClick = onOpenDuplicates,
                icon = { Icon(Icons.Outlined.FileCopy, contentDescription = null, tint = Color(0xFFE09100)) },
                label = { Text(stringResource(R.string.action_open_duplicates)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )
            NavigationDrawerItem(
                selected = false,
                onClick = onOpenApps,
                icon = { Icon(Icons.Outlined.Apps, contentDescription = null, tint = Color(0xFF2E7D32)) },
                label = { Text(stringResource(R.string.action_open_apps)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )
            NavigationDrawerItem(
                selected = false,
                onClick = onOpenWifiShare,
                icon = { Icon(Icons.Outlined.Wifi, contentDescription = null, tint = Color(0xFF3949AB)) },
                label = { Text(stringResource(R.string.action_open_wifi_share)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )
            NavigationDrawerItem(
                selected = false,
                onClick = onOpenFtpClient,
                icon = { Icon(Icons.Outlined.Cloud, contentDescription = null, tint = Color(0xFF0277BD)) },
                label = { Text(stringResource(R.string.action_open_ftp_client)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )
            if (onOpenDocumentCanvas != null) {
                NavigationDrawerItem(
                    selected = false,
                    onClick = onOpenDocumentCanvas,
                    icon = { Icon(Icons.Outlined.DashboardCustomize, contentDescription = null, tint = Color(0xFF00897B)) },
                    label = { Text(stringResource(R.string.canvas_title)) },
                    modifier = Modifier.padding(horizontal = VmDimens.space3)
                )
            }
            HorizontalDivider(color = colors.outline, modifier = Modifier.padding(vertical = VmDimens.space2))
            DrawerSectionTitle(stringResource(R.string.drawer_privacy_section))
            NavigationDrawerItem(
                selected = currentPath == PrivacyVaultManager.VAULT_VIRTUAL_PATH,
                onClick = { onSelectPath(PrivacyVaultManager.VAULT_VIRTUAL_PATH) },
                icon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = Color(0xFF5E35B1)) },
                label = { Text(stringResource(R.string.drawer_private_vault)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )
            NavigationDrawerItem(
                selected = currentPath == TrashManager.TRASH_VIRTUAL_PATH,
                onClick = { onSelectPath(TrashManager.TRASH_VIRTUAL_PATH) },
                icon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = Color(0xFFD32F2F)) },
                label = { Text(stringResource(R.string.filter_trash)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )

            HorizontalDivider(color = colors.outline, modifier = Modifier.padding(vertical = VmDimens.space2))
            DrawerSectionTitle(stringResource(R.string.drawer_app_section))
            NavigationDrawerItem(
                selected = false,
                onClick = onOpenAppearance,
                icon = { Icon(Icons.Outlined.Settings, contentDescription = null, tint = colors.primary) },
                label = { Text(stringResource(R.string.action_open_settings)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )
            NavigationDrawerItem(
                selected = false,
                onClick = onOpenUserGuide,
                icon = { Icon(Icons.Outlined.HelpOutline, contentDescription = null, tint = colors.primary) },
                label = { Text(stringResource(R.string.guide_title)) },
                modifier = Modifier.padding(horizontal = VmDimens.space3)
            )
            NavigationDrawerItem(
                selected = false,
                onClick = onCheckUpdates,
                icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = colors.primary) },
                label = { Text(stringResource(R.string.action_check_updates)) },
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
