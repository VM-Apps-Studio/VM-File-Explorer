package com.vm.fileexplorer.feature.explorer

import com.vm.fileexplorer.core.common.UiState
import com.vm.fileexplorer.data.filesystem.BookmarkItem
import com.vm.fileexplorer.data.filesystem.FileItem
import com.vm.fileexplorer.data.filesystem.FileOperationProgress
import com.vm.fileexplorer.data.filesystem.SearchFilter
import com.vm.fileexplorer.data.filesystem.SortField
import com.vm.fileexplorer.data.filesystem.SortOrder
import com.vm.fileexplorer.data.filesystem.StorageRoot
import com.vm.fileexplorer.data.filesystem.TrashItem
import com.vm.fileexplorer.data.filesystem.VaultItem
import com.vm.fileexplorer.data.filesystem.ViewMode
import com.vm.fileexplorer.data.local.StatusTag
import com.vm.fileexplorer.core.ui.components.FileViewSpecs

enum class ColorItemTypeFilter {
    ALL, FOLDERS, FILES
}

data class VirtualGroup(
    val id: String,
    val parentPath: String,
    val name: String,
    val itemPaths: List<String>,
    val isExpanded: Boolean = false,
    val colorId: String? = null
)

data class ExplorerTab(
    val id: Int,
    val title: String,
    val currentPath: String
)

data class ClipboardState(
    val paths: List<String>,
    val isCut: Boolean
)

sealed interface PrivacyPendingAction {
    data object OpenVault : PrivacyPendingAction
    data class HideItems(val paths: List<String>) : PrivacyPendingAction
    data class LockFolders(val paths: List<String>) : PrivacyPendingAction
    data class UnlockFolder(val folderPath: String, val folderName: String) : PrivacyPendingAction
}

sealed interface ExplorerDialog {
    data object None : ExplorerDialog
    data object NewFolder : ExplorerDialog
    data object NewFile : ExplorerDialog
    data class Rename(val item: FileItem) : ExplorerDialog
    data class BatchRename(val items: List<FileItem>) : ExplorerDialog
    data class DeleteConfirm(val paths: List<String>) : ExplorerDialog
    data class CreateGroup(val paths: List<String>, val suggestedName: String) : ExplorerDialog
    data class RenameGroup(val group: VirtualGroup) : ExplorerDialog
    data class DeleteGroupConfirm(val group: VirtualGroup) : ExplorerDialog
    data class GroupColorPicker(val group: VirtualGroup) : ExplorerDialog
    data class DeleteZipEntriesConfirm(val paths: List<String>) : ExplorerDialog
    data object EmptyTrashConfirm : ExplorerDialog
    data object DeleteSelectedTrashConfirm : ExplorerDialog
    data class DeleteVaultItemsConfirm(val items: List<com.vm.fileexplorer.data.filesystem.VaultItem>) : ExplorerDialog
    data object ExportVaultBackup : ExplorerDialog
    data class ImportVaultBackup(val uri: android.net.Uri, val displayName: String) : ExplorerDialog
    data class ZipName(val paths: List<String>) : ExplorerDialog
    data class ArchivePassword(
        val archivePath: String,
        val extractAll: Boolean = false,
        val virtualEntryToOpen: String? = null
    ) : ExplorerDialog
    data class Properties(val item: FileItem, val folderSize: Pair<Long, Int>? = null) : ExplorerDialog
    data class ColorPicker(val paths: List<String>) : ExplorerDialog
    data class StatusTagPicker(val paths: List<String>) : ExplorerDialog
    data object SortAndView : ExplorerDialog
    data class SetPrivacyPin(val pendingAction: PrivacyPendingAction) : ExplorerDialog
    data class EnterPrivacyPin(val pendingAction: PrivacyPendingAction) : ExplorerDialog
    data class LockedFolderActions(val folderPath: String, val folderName: String) : ExplorerDialog
    data class PasteConflict(
        val sourcePaths: List<String>,
        val destDirPath: String,
        val move: Boolean,
        val conflictNames: List<String>,
        val hasFolderConflict: Boolean,
        val clearClipboardOnFinish: Boolean
    ) : ExplorerDialog
}

data class ExplorerUiState(
    val hasPermission: Boolean = false,
    val tabs: List<ExplorerTab> = emptyList(),
    val activeTabIndex: Int = 0,
    val filesState: UiState<List<FileItem>> = UiState.Loading,
    val trashItems: List<TrashItem> = emptyList(),
    val selectedTrashIds: Set<String> = emptySet(),
    val vaultItems: List<VaultItem> = emptyList(),
    val selectedVaultIds: Set<String> = emptySet(),
    val isPrivacyUnlocked: Boolean = false,
    val hasPrivacyPin: Boolean = false,
    val isDualPane: Boolean = false,
    val activePane: Int = 0,
    val secondaryPath: String = "",
    val secondaryFilesState: UiState<List<FileItem>> = UiState.Loading,
    val selectedPaths: Set<String> = emptySet(),
    val selectionAnchorPath: String? = null,
    val lastVisitedChildByParent: Map<String, String> = emptyMap(),
    val folderColors: Map<String, String> = emptyMap(),
    val statusTags: Map<String, List<StatusTag>> = emptyMap(),
    val pinnedPaths: Set<String> = emptySet(),
    val customOrdersByParent: Map<String, List<String>> = emptyMap(),
    val virtualGroups: List<VirtualGroup> = emptyList(),
    val transientMoveNotice: String? = null,
    val selectedColorFilters: Set<String> = emptySet(),
    val selectedTagFilters: Set<String> = emptySet(),
    val colorTypeFilter: ColorItemTypeFilter = ColorItemTypeFilter.ALL,
    val clipboard: ClipboardState? = null,
    val archivePasswords: Map<String, String> = emptyMap(),
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter(),
    val sortField: SortField = SortField.DATE,
    val sortOrder: SortOrder = SortOrder.DESCENDING,
    val viewMode: ViewMode = ViewMode.LIST,
    val sectionViewModes: Map<String, ViewMode> = emptyMap(),
    val showHidden: Boolean = false,
    val storageRoots: List<StorageRoot> = emptyList(),
    val bookmarks: List<BookmarkItem> = emptyList(),
    val activeProgress: FileOperationProgress? = null,
    val isRefreshing: Boolean = false,
    val activeDialog: ExplorerDialog = ExplorerDialog.None
) {
    val activeTab: ExplorerTab?
        get() = tabs.getOrNull(activeTabIndex)

    fun effectiveViewModeFor(path: String): ViewMode =
        FileViewSpecs.resolveMode(path, viewMode, sectionViewModes)
}
