package com.vm.fileexplorer.feature.explorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.ErrorReason
import com.vm.fileexplorer.core.common.UiState
import com.vm.fileexplorer.data.filesystem.FileItem
import com.vm.fileexplorer.data.filesystem.SortField
import com.vm.fileexplorer.data.filesystem.SortOrder
import com.vm.fileexplorer.data.filesystem.StoragePermissionHelper
import com.vm.fileexplorer.data.filesystem.ViewMode
import com.vm.fileexplorer.data.filesystem.ZipEngine
import com.vm.fileexplorer.data.repository.FileRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class ExplorerViewModel(
    private val fileRepository: FileRepository,
    private val permissionHelper: StoragePermissionHelper
) : ViewModel() {

    private var nextTabId = 1
    private var loadJob: Job? = null

    private val _uiState = MutableStateFlow(ExplorerUiState())
    val uiState: StateFlow<ExplorerUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        val rootPath = fileRepository.getPrimaryRootPath()
        _uiState.update {
            it.copy(
                hasPermission = permissionHelper.hasFullStorageAccess(),
                tabs = listOf(ExplorerTab(id = nextTabId++, title = tabTitleFor(rootPath), currentPath = rootPath)),
                activeTabIndex = 0
            )
        }
        observeBookmarks()
        refreshPermissionAndLoad()
    }

    private fun observeBookmarks() {
        viewModelScope.launch {
            fileRepository.observeBookmarks().collect { list ->
                _uiState.update { it.copy(bookmarks = list) }
            }
        }
    }

    fun refreshPermissionAndLoad() {
        val granted = permissionHelper.hasFullStorageAccess()
        _uiState.update { it.copy(hasPermission = granted) }
        if (granted) {
            loadStorageRoots()
            loadActiveTab()
        }
    }

    private fun loadStorageRoots() {
        viewModelScope.launch {
            val roots = fileRepository.getStorageRoots()
            _uiState.update { it.copy(storageRoots = roots) }
        }
    }

    fun loadActiveTab() {
        val state = _uiState.value
        val tab = state.activeTab ?: return
        if (!state.hasPermission) return

        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(filesState = UiState.Loading, selectedPaths = emptySet()) }
            val result = if (state.isSearchActive && state.searchQuery.isNotBlank() && !ZipEngine.isVirtualZipPath(tab.currentPath)) {
                fileRepository.searchFiles(tab.currentPath, state.searchQuery, state.showHidden)
            } else {
                fileRepository.listDirectory(
                    path = tab.currentPath,
                    showHidden = state.showHidden,
                    sortField = state.sortField,
                    sortOrder = state.sortOrder
                )
            }
            val newUiState = when (result) {
                is AppResult.Success -> if (result.data.isEmpty()) UiState.Empty else UiState.Success(result.data)
                is AppResult.Failure -> UiState.Error(result.reason, result.detail)
            }
            _uiState.update { it.copy(filesState = newUiState) }
        }
    }

    fun navigateTo(path: String) {
        _uiState.update { state ->
            val idx = state.activeTabIndex
            val updatedTabs = state.tabs.mapIndexed { i, tab ->
                if (i == idx) tab.copy(currentPath = path, title = tabTitleFor(path)) else tab
            }
            state.copy(
                tabs = updatedTabs,
                isSearchActive = false,
                searchQuery = "",
                selectedPaths = emptySet()
            )
        }
        loadActiveTab()
    }

    fun canNavigateUp(): Boolean {
        val path = _uiState.value.activeTab?.currentPath ?: return false
        if (ZipEngine.isVirtualZipPath(path)) return true
        val rootPaths = buildSet {
            add(fileRepository.getPrimaryRootPath())
            _uiState.value.storageRoots.forEach { add(it.path) }
            add("/")
        }
        return path !in rootPaths && File(path).parentFile != null
    }

    fun navigateUp(): Boolean {
        val path = _uiState.value.activeTab?.currentPath ?: return false
        val parsedZip = ZipEngine.parseVirtualPath(path)
        if (parsedZip != null) {
            val (zipFilePath, inner) = parsedZip
            val nextPath = if (inner.isEmpty()) {
                File(zipFilePath).parentFile?.absolutePath ?: fileRepository.getPrimaryRootPath()
            } else {
                val parentInner = inner.substringBeforeLast('/', "")
                ZipEngine.buildVirtualPath(zipFilePath, parentInner)
            }
            navigateTo(nextPath)
            return true
        }
        if (!canNavigateUp()) return false
        val parent = File(path).parentFile?.absolutePath ?: return false
        navigateTo(parent)
        return true
    }

    fun openVirtualZipEntry(virtualPath: String, cacheDir: File, onReady: (File) -> Unit) {
        viewModelScope.launch {
            when (val res = fileRepository.extractSingleZipEntryToCache(virtualPath, cacheDir)) {
                is AppResult.Success -> onReady(res.data)
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun openNewTab(path: String = fileRepository.getPrimaryRootPath()) {
        _uiState.update { state ->
            val newTab = ExplorerTab(id = nextTabId++, title = tabTitleFor(path), currentPath = path)
            val newTabs = state.tabs + newTab
            state.copy(tabs = newTabs, activeTabIndex = newTabs.lastIndex, selectedPaths = emptySet())
        }
        loadActiveTab()
    }

    fun selectTab(index: Int) {
        if (index == _uiState.value.activeTabIndex) return
        _uiState.update {
            it.copy(activeTabIndex = index, isSearchActive = false, searchQuery = "", selectedPaths = emptySet())
        }
        loadActiveTab()
    }

    fun closeTab(index: Int) {
        val currentTabs = _uiState.value.tabs
        if (currentTabs.size <= 1) return
        _uiState.update { state ->
            val remaining = state.tabs.filterIndexed { i, _ -> i != index }
            val newIndex = state.activeTabIndex.coerceAtMost(remaining.lastIndex)
            state.copy(tabs = remaining, activeTabIndex = newIndex, selectedPaths = emptySet())
        }
        loadActiveTab()
    }

    fun toggleSearch(active: Boolean) {
        _uiState.update { it.copy(isSearchActive = active, searchQuery = if (active) it.searchQuery else "") }
        if (!active) loadActiveTab()
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        loadActiveTab()
    }

    fun toggleSelection(path: String) {
        _uiState.update { state ->
            val next = state.selectedPaths.toMutableSet()
            if (!next.add(path)) next.remove(path)
            state.copy(selectedPaths = next)
        }
    }

    fun selectAll() {
        val items = (_uiState.value.filesState as? UiState.Success)?.data ?: return
        _uiState.update { it.copy(selectedPaths = items.map { item -> item.path }.toSet()) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedPaths = emptySet()) }
    }

    fun setSort(field: SortField, order: SortOrder) {
        _uiState.update { it.copy(sortField = field, sortOrder = order) }
        loadActiveTab()
    }

    fun setViewMode(mode: ViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun setShowHidden(show: Boolean) {
        _uiState.update { it.copy(showHidden = show) }
        loadActiveTab()
    }

    fun showDialog(dialog: ExplorerDialog) {
        _uiState.update { it.copy(activeDialog = dialog) }
    }

    fun dismissDialog() {
        _uiState.update { it.copy(activeDialog = ExplorerDialog.None) }
    }

    fun createFolder(name: String) {
        val parent = _uiState.value.activeTab?.currentPath ?: return
        if (ZipEngine.isVirtualZipPath(parent)) return
        viewModelScope.launch {
            dismissDialog()
            when (val res = fileRepository.createFolder(parent, name)) {
                is AppResult.Success -> loadActiveTab()
                is AppResult.Failure -> _messages.emit(res.detail ?: res.reason.name)
            }
        }
    }

    fun createFile(name: String) {
        val parent = _uiState.value.activeTab?.currentPath ?: return
        if (ZipEngine.isVirtualZipPath(parent)) return
        viewModelScope.launch {
            dismissDialog()
            when (val res = fileRepository.createFile(parent, name)) {
                is AppResult.Success -> loadActiveTab()
                is AppResult.Failure -> _messages.emit(res.detail ?: res.reason.name)
            }
        }
    }

    fun renameItem(item: FileItem, newName: String) {
        viewModelScope.launch {
            dismissDialog()
            when (val res = fileRepository.rename(item.path, newName)) {
                is AppResult.Success -> loadActiveTab()
                is AppResult.Failure -> _messages.emit(res.detail ?: res.reason.name)
            }
        }
    }

    fun copySelected(cut: Boolean) {
        val paths = _uiState.value.selectedPaths.toList()
        if (paths.isEmpty()) return
        _uiState.update {
            it.copy(
                clipboard = ClipboardState(paths = paths, isCut = cut),
                selectedPaths = emptySet()
            )
        }
    }

    fun clearClipboard() {
        _uiState.update { it.copy(clipboard = null) }
    }

    fun pasteClipboard() {
        val state = _uiState.value
        val clip = state.clipboard ?: return
        val destDir = state.activeTab?.currentPath ?: return
        if (ZipEngine.isVirtualZipPath(destDir)) return
        viewModelScope.launch {
            val res = fileRepository.copyOrMovePaths(
                sourcePaths = clip.paths,
                destDirPath = destDir,
                move = clip.isCut
            ) { progress ->
                _uiState.update { it.copy(activeProgress = progress) }
            }
            _uiState.update { it.copy(activeProgress = null, clipboard = if (clip.isCut) null else it.clipboard) }
            when (res) {
                is AppResult.Success -> loadActiveTab()
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun deletePaths(paths: List<String>) {
        viewModelScope.launch {
            dismissDialog()
            val res = fileRepository.deletePaths(paths) { progress ->
                _uiState.update { it.copy(activeProgress = progress) }
            }
            _uiState.update { it.copy(activeProgress = null, selectedPaths = emptySet()) }
            when (res) {
                is AppResult.Success -> loadActiveTab()
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun createZip(paths: List<String>, archiveName: String) {
        val dir = _uiState.value.activeTab?.currentPath ?: return
        if (ZipEngine.isVirtualZipPath(dir)) return
        val finalName = if (archiveName.endsWith(".zip", ignoreCase = true)) archiveName else "$archiveName.zip"
        val destZipPath = File(dir, finalName).absolutePath
        viewModelScope.launch {
            dismissDialog()
            val res = fileRepository.createZip(paths, destZipPath) { progress ->
                _uiState.update { it.copy(activeProgress = progress) }
            }
            _uiState.update { it.copy(activeProgress = null, selectedPaths = emptySet()) }
            when (res) {
                is AppResult.Success -> loadActiveTab()
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun extractZip(zipPath: String) {
        val currentDir = _uiState.value.activeTab?.currentPath ?: return
        val zipName = File(zipPath).nameWithoutExtension
        val destDir = File(currentDir, zipName).absolutePath
        viewModelScope.launch {
            val res = fileRepository.extractZip(zipPath, destDir) { progress ->
                _uiState.update { it.copy(activeProgress = progress) }
            }
            _uiState.update { it.copy(activeProgress = null, selectedPaths = emptySet()) }
            when (res) {
                is AppResult.Success -> loadActiveTab()
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun pinCurrentFolderBookmark() {
        val tab = _uiState.value.activeTab ?: return
        if (ZipEngine.isVirtualZipPath(tab.currentPath)) return
        viewModelScope.launch {
            fileRepository.addBookmark(tab.title, tab.currentPath)
        }
    }

    fun removeBookmark(path: String) {
        viewModelScope.launch {
            fileRepository.removeBookmark(path)
        }
    }

    private fun tabTitleFor(path: String): String {
        val parsedZip = ZipEngine.parseVirtualPath(path)
        if (parsedZip != null) {
            val (zipPath, inner) = parsedZip
            return if (inner.isEmpty()) File(zipPath).name else inner.substringAfterLast('/')
        }
        val root = fileRepository.getPrimaryRootPath()
        return if (path == root) "Internal" else File(path).name.ifEmpty { path }
    }

    companion object {
        fun factory(
            fileRepository: FileRepository,
            permissionHelper: StoragePermissionHelper
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ExplorerViewModel(fileRepository, permissionHelper) as T
            }
        }
    }
}
