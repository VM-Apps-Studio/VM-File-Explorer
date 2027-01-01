package com.vm.fileexplorer.feature.explorer

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.ErrorReason
import com.vm.fileexplorer.core.common.UiState
import com.vm.fileexplorer.data.filesystem.BatchRenameEngine
import com.vm.fileexplorer.data.filesystem.BatchRenameRule
import com.vm.fileexplorer.data.filesystem.ConflictResolution
import com.vm.fileexplorer.data.filesystem.FileItem
import com.vm.fileexplorer.data.filesystem.FileOperationProgress
import com.vm.fileexplorer.data.filesystem.LocalFileDataSource.Companion.toFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.QuickFilter
import com.vm.fileexplorer.data.filesystem.SearchDateFilter
import com.vm.fileexplorer.data.filesystem.SearchFilter
import com.vm.fileexplorer.data.filesystem.SearchSizeFilter
import com.vm.fileexplorer.data.filesystem.SortField
import com.vm.fileexplorer.data.filesystem.SortOrder
import com.vm.fileexplorer.data.filesystem.StoragePermissionHelper
import com.vm.fileexplorer.data.filesystem.TrashItem
import com.vm.fileexplorer.data.filesystem.PrivacyVaultManager
import com.vm.fileexplorer.data.filesystem.TrashManager
import com.vm.fileexplorer.data.filesystem.VaultItem
import com.vm.fileexplorer.data.local.ThemePreferencesDataStore
import com.vm.fileexplorer.data.filesystem.ViewMode
import com.vm.fileexplorer.data.filesystem.ZipEngine
import com.vm.fileexplorer.data.local.InstantListCache
import com.vm.fileexplorer.data.local.StatusTag
import com.vm.fileexplorer.data.local.StatusTagStore
import com.vm.fileexplorer.data.repository.FileRepository
import com.vm.fileexplorer.data.repository.PreferencesRepository
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import com.vm.fileexplorer.core.ui.components.FileViewSpecs

class ExplorerViewModel(
    private val fileRepository: FileRepository,
    private val permissionHelper: StoragePermissionHelper,
    private val preferencesRepository: PreferencesRepository,
    private val appContext: Context? = null
) : ViewModel() {

    private var nextTabId = 1
    private var privacyPinHash: String = ""
    private var loadJob: Job? = null
    private var secondaryLoadJob: Job? = null
    private var moveNoticeJob: Job? = null

    private val _uiState = MutableStateFlow(ExplorerUiState())
    val uiState: StateFlow<ExplorerUiState> = _uiState.asStateFlow()

    data class TrashUndoEvent(val message: String, val originalPaths: List<String>)

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _undoEvents = MutableSharedFlow<TrashUndoEvent>()
    val undoEvents: SharedFlow<TrashUndoEvent> = _undoEvents.asSharedFlow()

    init {
        val rootPath = fileRepository.getPrimaryRootPath()
        val saved = runBlocking { preferencesRepository.getExplorerViewPrefs() }
        val restoredPaths = saved.tabPaths
            .map { resolveRestoredPath(it, rootPath) }
            .ifEmpty { listOf(rootPath) }
        val restoredTabs = restoredPaths.map { p ->
            ExplorerTab(id = nextTabId++, title = tabTitleFor(p), currentPath = p)
        }
        val safeIdx = saved.activeTabIndex.coerceIn(0, restoredTabs.lastIndex)
        val restoredSecondary = if (saved.secondaryPath.isNotBlank()) {
            resolveRestoredPath(saved.secondaryPath, rootPath)
        } else {
            rootPath
        }
        _uiState.update {
            it.copy(
                hasPermission = permissionHelper.hasFullStorageAccess(),
                tabs = restoredTabs,
                activeTabIndex = safeIdx,
                isDualPane = saved.isDualPane,
                secondaryPath = restoredSecondary,
                viewMode = saved.viewMode,
                sectionViewModes = saved.sectionViewModes,
                sortField = saved.sortField,
                sortOrder = saved.sortOrder,
                showHidden = saved.showHidden
            )
        }
        observeBookmarks()
        appContext?.let { ctx ->
            _uiState.update { it.copy(statusTags = StatusTagStore.loadAll(ctx)) }
        }
        viewModelScope.launch {
            preferencesRepository.themePreferences.collect { prefs ->
                privacyPinHash = prefs.privacyPinHash
                _uiState.update { it.copy(hasPrivacyPin = prefs.isPrivacyPinSet) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.folderColors.collect { colorMap ->
                _uiState.update { it.copy(folderColors = colorMap) }
                if (_uiState.value.activeTab?.currentPath == COLOR_FOLDERS_VIRTUAL_PATH) {
                    loadActiveTab(silent = true)
                }
            }
        }
        viewModelScope.launch {
            preferencesRepository.pinnedPaths.collect { pinned ->
                _uiState.update { it.copy(pinnedPaths = pinned) }
                val activePath = _uiState.value.activeTab?.currentPath
                if (activePath != null && !isVirtualLocation(activePath)) {
                    loadActiveTab(silent = true)
                }
            }
        }
        viewModelScope.launch {
            preferencesRepository.customOrders.collect { orders ->
                _uiState.update { it.copy(customOrdersByParent = orders) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.virtualGroups.collect { groups ->
                _uiState.update { it.copy(virtualGroups = groups) }
            }
        }
        refreshPermissionAndLoad()
        viewModelScope.launch {
            preferencesRepository.resetEvents.collect {
                val root = fileRepository.getPrimaryRootPath()
                _uiState.update { state ->
                    state.copy(
                        tabs = listOf(ExplorerTab(id = nextTabId++, title = tabTitleFor(root), currentPath = root)),
                        activeTabIndex = 0,
                        viewMode = ViewMode.LIST,
                        sectionViewModes = emptyMap(),
                        sortField = SortField.DATE,
                        sortOrder = SortOrder.DESCENDING,
                        showHidden = false,
                        isDualPane = false,
                        isSearchActive = false,
                        searchQuery = "",
                        selectedPaths = emptySet(),
                        selectionAnchorPath = null,
                        clipboard = null,
                        selectedVaultIds = emptySet(),
                        isPrivacyUnlocked = false
                    )
                }
                loadActiveTab()
            }
        }
    }

    private fun observeBookmarks() {
        viewModelScope.launch {
            fileRepository.observeBookmarks().collect { list ->
                _uiState.update { it.copy(bookmarks = list) }
            }
        }
    }

    fun refreshPermissionAndLoad(silent: Boolean = false) {
        val prevGranted = _uiState.value.hasPermission
        val granted = permissionHelper.hasFullStorageAccess()
        _uiState.update { it.copy(hasPermission = granted) }
        if (!granted) return
        val shouldSilent = silent && prevGranted && _uiState.value.filesState is UiState.Success
        val isSearch = _uiState.value.isSearchActive
        val isVault = _uiState.value.activeTab?.currentPath == PrivacyVaultManager.VAULT_VIRTUAL_PATH
        loadStorageRoots()
        if (!shouldSilent) {
            loadActiveTab(silent = false)
            if (_uiState.value.isDualPane) loadSecondaryPane()
        } else if (!isSearch && !isVault) {
            refreshAllPanes(silent = true)
        }
    }

    private fun loadStorageRoots() {
        viewModelScope.launch {
            val roots = fileRepository.getStorageRoots()
            _uiState.update { it.copy(storageRoots = roots) }
        }
    }

    fun loadActiveTab(silent: Boolean = false) {
        val state = _uiState.value
        val tab = state.activeTab ?: return
        if (!state.hasPermission) return

        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    filesState = when {
                        silent && it.filesState is UiState.Success -> it.filesState
                        InstantListCache.getList(tab.currentPath)?.takeIf { it.isNotEmpty() } != null ->
                            UiState.Success(InstantListCache.getList(tab.currentPath).orEmpty())
                        else -> UiState.Loading
                    },
                    selectedPaths = emptySet(),
                    selectionAnchorPath = null
                )
            }
            if (tab.currentPath == PrivacyVaultManager.VAULT_VIRTUAL_PATH) {
                when (val res = fileRepository.listVaultItems()) {
                    is AppResult.Success -> _uiState.update {
                        it.copy(
                            vaultItems = res.data,
                            selectedVaultIds = emptySet(),
                            filesState = if (res.data.isEmpty()) UiState.Empty else UiState.Success(emptyList())
                        )
                    }
                    is AppResult.Failure -> _uiState.update {
                        it.copy(filesState = UiState.Error(res.reason, res.detail))
                    }
                }
                return@launch
            }
            if (tab.currentPath == COLOR_FOLDERS_VIRTUAL_PATH) {
                val items = withContext(Dispatchers.IO) {
                    val colorMap = _uiState.value.folderColors
                    val colorFilters = _uiState.value.selectedColorFilters
                    val typeFilter = _uiState.value.colorTypeFilter
                    colorMap.entries
                        .asSequence()
                        .filter { colorFilters.isEmpty() || it.value in colorFilters }
                        .mapNotNull { (p, _) ->
                            val f = File(p)
                            if (!f.exists()) return@mapNotNull null
                            val typeOk = when (typeFilter) {
                                ColorItemTypeFilter.ALL -> true
                                ColorItemTypeFilter.FOLDERS -> f.isDirectory
                                ColorItemTypeFilter.FILES -> !f.isDirectory
                            }
                            if (typeOk) f.toFileItem(includeChildCount = false) else null
                        }
                        .sortedWith(compareByDescending<FileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
                        .toList()
                }
                _uiState.update {
                    it.copy(filesState = if (items.isEmpty()) UiState.Empty else UiState.Success(items))
                }
                return@launch
            }
            if (tab.currentPath == TrashManager.TRASH_VIRTUAL_PATH) {
                when (val res = fileRepository.listTrash()) {
                    is AppResult.Success -> _uiState.update {
                        it.copy(
                            trashItems = res.data,
                            filesState = if (res.data.isEmpty()) UiState.Empty else UiState.Success(emptyList())
                        )
                    }
                    is AppResult.Failure -> _uiState.update {
                        it.copy(filesState = UiState.Error(res.reason, res.detail))
                    }
                }
                return@launch
            }

            val quickFilter = QuickFilter.fromVirtualPath(tab.currentPath)
            if (quickFilter != null) {
                val cached = InstantListCache.getList(tab.currentPath)
                if (!cached.isNullOrEmpty()) {
                    _uiState.update { it.copy(filesState = UiState.Success(cached)) }
                }
                var emittedAny = false
                fileRepository.listQuickFilterStream(quickFilter, state.showHidden).collect { batch ->
                    if (batch.isNotEmpty()) {
                        emittedAny = true
                        InstantListCache.putList(tab.currentPath, batch)
                        _uiState.update { it.copy(filesState = UiState.Success(batch)) }
                    }
                }
                if (!emittedAny && cached.isNullOrEmpty()) {
                    _uiState.update { it.copy(filesState = UiState.Empty) }
                }
                return@launch
            }
            val archivePass = ZipEngine.parseVirtualPath(tab.currentPath)?.first?.let { state.archivePasswords[it] }
            val isSearchMode = state.isSearchActive && (state.searchQuery.isNotBlank() || state.searchFilter.isActive) &&
                !ZipEngine.isVirtualZipPath(tab.currentPath) &&
                QuickFilter.fromVirtualPath(tab.currentPath) == null

            if (!isSearchMode && !ZipEngine.isVirtualZipPath(tab.currentPath) && !isVirtualLocation(tab.currentPath)) {
                val preserveExistingList = silent && _uiState.value.filesState is UiState.Success
                if (!preserveExistingList) {
                    val cachedDir = InstantListCache.getList(tab.currentPath)
                    if (!cachedDir.isNullOrEmpty()) {
                        val orderedCached = applyOrdering(tab.currentPath, cachedDir)
                        _uiState.update { it.copy(filesState = UiState.Success(orderedCached)) }
                    }
                }
                var finalBatchUi: UiState<List<FileItem>>? = null
                fileRepository.listDirectoryStream(
                    path = tab.currentPath,
                    showHidden = state.showHidden,
                    sortField = state.sortField,
                    sortOrder = state.sortOrder
                ).collect { batchResult ->
                    val batchUi = when (batchResult) {
                        is AppResult.Success -> {
                            val ordered = applyOrdering(tab.currentPath, batchResult.data)
                            if (!preserveExistingList) {
                                InstantListCache.putList(tab.currentPath, ordered)
                            }
                            if (ordered.isEmpty()) UiState.Empty else UiState.Success(ordered)
                        }
                        is AppResult.Failure -> UiState.Error(batchResult.reason, batchResult.detail)
                    }
                    if (preserveExistingList) {
                        // Hold intermediate batches so LazyColumn never shrinks/jumps during silent refresh
                        finalBatchUi = batchUi
                    } else {
                        _uiState.update { it.copy(filesState = batchUi) }
                    }
                }
                val resolvedBatch = finalBatchUi
                if (preserveExistingList && resolvedBatch != null) {
                    val resolved = resolvedBatch
                    if (resolved is UiState.Success) {
                        InstantListCache.putList(tab.currentPath, resolved.data)
                    } else if (resolved is UiState.Empty) {
                        InstantListCache.putList(tab.currentPath, emptyList())
                    }
                    _uiState.update { it.copy(filesState = resolved) }
                }
                return@launch
            }

            if (isSearchMode) {
                fileRepository.searchFilesStream(
                    tab.currentPath,
                    state.searchQuery,
                    state.showHidden,
                    state.searchFilter
                ).collect { batchResult ->
                    val batchUi = when (batchResult) {
                        is AppResult.Success -> if (batchResult.data.isEmpty()) UiState.Empty else UiState.Success(batchResult.data)
                        is AppResult.Failure -> UiState.Error(batchResult.reason, batchResult.detail)
                    }
                    _uiState.update { it.copy(filesState = batchUi) }
                }
                return@launch
            }
            val result = fileRepository.listDirectory(
                path = tab.currentPath,
                showHidden = state.showHidden,
                sortField = state.sortField,
                sortOrder = state.sortOrder,
                archivePassword = archivePass
            )
            val newUiState = when (result) {
                is AppResult.Success -> {
                    val ordered = if (!isVirtualLocation(tab.currentPath) && !state.isSearchActive) {
                        applyOrdering(tab.currentPath, result.data)
                    } else result.data
                    if (ordered.isEmpty()) UiState.Empty else UiState.Success(ordered)
                }
                is AppResult.Failure -> {
                    if (result.detail == ZipEngine.PASSWORD_REQUIRED_TOKEN) {
                        ZipEngine.parseVirtualPath(tab.currentPath)?.first?.let { archivePath ->
                            _uiState.update {
                                it.copy(activeDialog = ExplorerDialog.ArchivePassword(archivePath = archivePath))
                            }
                        }
                    }
                    UiState.Error(result.reason, result.detail)
                }
            }
            _uiState.update { it.copy(filesState = newUiState) }
        }
    }

    fun loadSecondaryPane(silent: Boolean = false) {
        val state = _uiState.value
        if (!state.hasPermission || !state.isDualPane) return
        val path = state.secondaryPath.ifEmpty { fileRepository.getPrimaryRootPath() }

        secondaryLoadJob?.cancel()
        secondaryLoadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    secondaryFilesState = if (silent && it.secondaryFilesState is UiState.Success) it.secondaryFilesState else UiState.Loading
                )
            }
            val secondaryFilter = QuickFilter.fromVirtualPath(path)
            if (secondaryFilter != null) {
                val cachedSec = InstantListCache.getList(path)
                if (!cachedSec.isNullOrEmpty()) {
                    _uiState.update { it.copy(secondaryFilesState = UiState.Success(cachedSec)) }
                }
                var emittedAny = false
                fileRepository.listQuickFilterStream(secondaryFilter, state.showHidden).collect { batch ->
                    if (batch.isNotEmpty()) {
                        emittedAny = true
                        InstantListCache.putList(path, batch)
                        _uiState.update { it.copy(secondaryFilesState = UiState.Success(batch)) }
                    }
                }
                if (!emittedAny && cachedSec.isNullOrEmpty()) {
                    _uiState.update { it.copy(secondaryFilesState = UiState.Empty) }
                }
                return@launch
            }
            if (!ZipEngine.isVirtualZipPath(path) && !isVirtualLocation(path)) {
                val cachedSecDir = InstantListCache.getList(path)
                if (!cachedSecDir.isNullOrEmpty()) {
                    val orderedCached = applyOrdering(path, cachedSecDir)
                    _uiState.update { it.copy(secondaryFilesState = UiState.Success(orderedCached)) }
                }
                fileRepository.listDirectoryStream(
                    path = path,
                    showHidden = state.showHidden,
                    sortField = state.sortField,
                    sortOrder = state.sortOrder
                ).collect { batchResult ->
                    val batchUi = when (batchResult) {
                        is AppResult.Success -> {
                            val ordered = applyOrdering(path, batchResult.data)
                            InstantListCache.putList(path, ordered)
                            if (ordered.isEmpty()) UiState.Empty else UiState.Success(ordered)
                        }
                        is AppResult.Failure -> UiState.Error(batchResult.reason, batchResult.detail)
                    }
                    _uiState.update { it.copy(secondaryFilesState = batchUi) }
                }
                return@launch
            }
            val result = fileRepository.listDirectory(
                path = path,
                showHidden = state.showHidden,
                sortField = state.sortField,
                sortOrder = state.sortOrder
            )
            val ui = when (result) {
                is AppResult.Success -> {
                    val ordered = if (!isVirtualLocation(path)) applyOrdering(path, result.data) else result.data
                    if (ordered.isEmpty()) UiState.Empty else UiState.Success(ordered)
                }
                is AppResult.Failure -> UiState.Error(result.reason, result.detail)
            }
            _uiState.update { it.copy(secondaryFilesState = ui) }
        }
    }

    fun toggleDualPane() {
        val next = !_uiState.value.isDualPane
        _uiState.update {
            it.copy(
                isDualPane = next,
                activePane = 0,
                secondaryPath = it.secondaryPath.ifEmpty { fileRepository.getPrimaryRootPath() }
            )
        }
        persistDualPane()
        if (next) loadSecondaryPane()
    }

    fun markLastVisited(parentPath: String, childPath: String) {
        if (parentPath.isEmpty() || childPath.isEmpty()) return
        _uiState.update { it.copy(lastVisitedChildByParent = it.lastVisitedChildByParent + (parentPath to childPath)) }
    }

    fun setActivePane(pane: Int) {
        _uiState.update { it.copy(activePane = pane) }
    }

    fun navigateTo(path: String) {
        if (_uiState.value.isDualPane && _uiState.value.activePane == 1 &&
            path != TrashManager.TRASH_VIRTUAL_PATH && path != PrivacyVaultManager.VAULT_VIRTUAL_PATH && path != COLOR_FOLDERS_VIRTUAL_PATH && QuickFilter.fromVirtualPath(path) == null
        ) {
            _uiState.update { it.copy(secondaryPath = path) }
            persistDualPane()
            loadSecondaryPane()
            return
        }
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
        persistTabs()
    }

    fun navigateSecondaryTo(path: String) {
        _uiState.update { it.copy(secondaryPath = path, activePane = 1) }
        persistDualPane()
        loadSecondaryPane()
    }

    fun canNavigateUp(): Boolean {
        val path = currentActivePanePath() ?: return false
        if (path == TrashManager.TRASH_VIRTUAL_PATH ||
            path == PrivacyVaultManager.VAULT_VIRTUAL_PATH ||
            path == COLOR_FOLDERS_VIRTUAL_PATH ||
            QuickFilter.fromVirtualPath(path) != null) return true
        if (ZipEngine.isVirtualZipPath(path)) return true
        val rootPaths = buildSet {
            add(fileRepository.getPrimaryRootPath())
            _uiState.value.storageRoots.forEach { add(it.path) }
            add("/")
        }
        return path !in rootPaths && File(path).parentFile != null
    }

    fun navigateUp(): Boolean {
        val path = currentActivePanePath() ?: return false
        if (path == TrashManager.TRASH_VIRTUAL_PATH || path == PrivacyVaultManager.VAULT_VIRTUAL_PATH || path == COLOR_FOLDERS_VIRTUAL_PATH || QuickFilter.fromVirtualPath(path) != null) {
            navigateTo(fileRepository.getPrimaryRootPath())
            return true
        }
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
        _uiState.update { it.copy(lastVisitedChildByParent = it.lastVisitedChildByParent + (parent to path)) }
        navigateTo(parent)
        return true
    }

    private fun currentActivePanePath(): String? =
        if (_uiState.value.isDualPane && _uiState.value.activePane == 1) {
            _uiState.value.secondaryPath
        } else {
            _uiState.value.activeTab?.currentPath
        }

    fun openVirtualZipEntry(virtualPath: String, cacheDir: File, onReady: (File) -> Unit) {
        val archivePath = ZipEngine.parseVirtualPath(virtualPath)?.first
        val password = archivePath?.let { _uiState.value.archivePasswords[it] }
        viewModelScope.launch {
            when (val res = fileRepository.extractSingleZipEntryToCache(virtualPath, cacheDir, password)) {
                is AppResult.Success -> onReady(res.data)
                is AppResult.Failure -> {
                    if (res.detail == ZipEngine.PASSWORD_REQUIRED_TOKEN && archivePath != null) {
                        _uiState.update {
                            it.copy(
                                activeDialog = ExplorerDialog.ArchivePassword(
                                    archivePath = archivePath,
                                    virtualEntryToOpen = virtualPath
                                )
                            )
                        }
                    } else {
                        _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
                    }
                }
            }
        }
    }

    fun submitArchivePassword(
        dialog: ExplorerDialog.ArchivePassword,
        password: String,
        cacheDir: File,
        onEntryReady: (File) -> Unit
    ) {
        _uiState.update {
            it.copy(
                archivePasswords = it.archivePasswords + (dialog.archivePath to password),
                activeDialog = ExplorerDialog.None
            )
        }
        when {
            dialog.extractAll -> extractZip(dialog.archivePath, password)
            dialog.virtualEntryToOpen != null -> openVirtualZipEntry(dialog.virtualEntryToOpen, cacheDir, onEntryReady)
            else -> loadActiveTab()
        }
    }

    fun addClipboardIntoCurrentZip() {
        val state = _uiState.value
        val clip = state.clipboard ?: return
        val current = state.activeTab?.currentPath ?: return
        val parsed = ZipEngine.parseVirtualPath(current) ?: return
        val (zipPath, innerPrefix) = parsed
        val pass = state.archivePasswords[zipPath]

        viewModelScope.launch {
            val res = fileRepository.addFilesToZip(zipPath, clip.paths, innerPrefix, pass)
            _uiState.update { it.copy(clipboard = null) }
            when (res) {
                is AppResult.Success -> loadActiveTab()
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun removeSelectedFromZip(virtualPaths: List<String>) {
        val current = _uiState.value.activeTab?.currentPath ?: return
        val parsed = ZipEngine.parseVirtualPath(current) ?: return
        val zipPath = parsed.first
        val pass = _uiState.value.archivePasswords[zipPath]

        viewModelScope.launch {
            dismissDialog()
            val res = fileRepository.removeEntriesFromZip(zipPath, virtualPaths, pass)
            _uiState.update { it.copy(selectedPaths = emptySet()) }
            when (res) {
                is AppResult.Success -> loadActiveTab()
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun openProperties(item: FileItem) {
        _uiState.update { it.copy(activeDialog = ExplorerDialog.Properties(item, folderSize = null)) }
        if (item.isDirectory && !ZipEngine.isVirtualZipPath(item.path)) {
            viewModelScope.launch {
                val sizePair = fileRepository.calculateFolderSize(item.path)
                _uiState.update { state ->
                    val current = state.activeDialog
                    if (current is ExplorerDialog.Properties && current.item.path == item.path) {
                        state.copy(activeDialog = ExplorerDialog.Properties(item, folderSize = sizePair))
                    } else state
                }
            }
        }
    }

    fun restoreTrashItem(item: TrashItem) {
        viewModelScope.launch {
            when (val res = fileRepository.restoreTrashItem(item)) {
                is AppResult.Success -> loadActiveTab()
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun deleteTrashPermanently(item: TrashItem) {
        viewModelScope.launch {
            when (val res = fileRepository.deleteTrashPermanently(item)) {
                is AppResult.Success -> loadActiveTab()
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            dismissDialog()
            _uiState.update { it.copy(trashItems = emptyList(), selectedTrashIds = emptySet()) }
            when (val res = fileRepository.emptyTrash()) {
                is AppResult.Success -> loadActiveTab()
                is AppResult.Failure -> {
                    _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
                    loadActiveTab()
                }
            }
        }
    }

    fun toggleTrashSelection(id: String) {
        _uiState.update { state ->
            val next = state.selectedTrashIds.toMutableSet()
            if (!next.add(id)) next.remove(id)
            state.copy(selectedTrashIds = next)
        }
    }

    fun toggleSelectAllTrash() {
        _uiState.update { state ->
            val allIds = state.trashItems.map { it.id }.toSet()
            val next = if (allIds.isNotEmpty() && state.selectedTrashIds.size == allIds.size) {
                emptySet()
            } else {
                allIds
            }
            state.copy(selectedTrashIds = next)
        }
    }

    fun clearTrashSelection() {
        _uiState.update { it.copy(selectedTrashIds = emptySet()) }
    }

    fun restoreAllTrash() {
        val targets = _uiState.value.trashItems
        if (targets.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(trashItems = emptyList(), selectedTrashIds = emptySet()) }
            var restored = 0
            targets.forEach { item ->
                if (fileRepository.restoreTrashItem(item) is AppResult.Success) restored++
            }
            if (restored > 0) _messages.emit("$restored item(s) restored")
            loadActiveTab()
        }
    }

    fun restoreSelectedTrash() {
        val state = _uiState.value
        val targets = state.trashItems.filter { it.id in state.selectedTrashIds }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    trashItems = it.trashItems.filterNot { item -> item.id in it.selectedTrashIds },
                    selectedTrashIds = emptySet()
                )
            }
            var restored = 0
            targets.forEach { item ->
                if (fileRepository.restoreTrashItem(item) is AppResult.Success) restored++
            }
            if (restored > 0) _messages.emit("$restored item(s) restored")
            loadActiveTab()
        }
    }

    fun deleteSelectedTrashPermanently() {
        val state = _uiState.value
        val targets = state.trashItems.filter { it.id in state.selectedTrashIds }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    trashItems = it.trashItems.filterNot { item -> item.id in it.selectedTrashIds },
                    selectedTrashIds = emptySet()
                )
            }
            var deleted = 0
            targets.forEach { item ->
                if (fileRepository.deleteTrashPermanently(item) is AppResult.Success) deleted++
            }
            if (deleted > 0) _messages.emit("$deleted item(s) deleted permanently")
            loadActiveTab()
        }
    }

    fun openNewTab(path: String = fileRepository.getPrimaryRootPath()) {
        _uiState.update { state ->
            val newTab = ExplorerTab(id = nextTabId++, title = tabTitleFor(path), currentPath = path)
            val newTabs = state.tabs + newTab
            state.copy(tabs = newTabs, activeTabIndex = newTabs.lastIndex, selectedPaths = emptySet())
        }
        loadActiveTab()
        persistTabs()
    }

    fun selectTab(index: Int) {
        if (index == _uiState.value.activeTabIndex) return
        _uiState.update {
            it.copy(activeTabIndex = index, isSearchActive = false, searchQuery = "", selectedPaths = emptySet())
        }
        loadActiveTab()
        persistTabs()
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
        persistTabs()
    }

    fun toggleSearch(active: Boolean) {
        _uiState.update {
            it.copy(
                isSearchActive = active,
                searchQuery = if (active) it.searchQuery else "",
                searchFilter = if (active) it.searchFilter else SearchFilter()
            )
        }
        if (!active) loadActiveTab()
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        loadActiveTab()
    }

    fun toggleSearchCategory(category: FileCategory) {
        _uiState.update { state ->
            val next = if (category in state.searchFilter.categories) {
                state.searchFilter.categories - category
            } else {
                state.searchFilter.categories + category
            }
            state.copy(searchFilter = state.searchFilter.copy(categories = next))
        }
        loadActiveTab()
    }

    fun setSearchSizeFilter(sizeFilter: SearchSizeFilter) {
        _uiState.update { state ->
            val next = if (state.searchFilter.sizeFilter == sizeFilter) SearchSizeFilter.ALL else sizeFilter
            state.copy(searchFilter = state.searchFilter.copy(sizeFilter = next))
        }
        loadActiveTab()
    }

    fun setSearchDateFilter(dateFilter: SearchDateFilter) {
        _uiState.update { state ->
            val next = if (state.searchFilter.dateFilter == dateFilter) SearchDateFilter.ALL else dateFilter
            state.copy(searchFilter = state.searchFilter.copy(dateFilter = next))
        }
        loadActiveTab()
    }

    fun toggleSearchContent() {
        _uiState.update { state ->
            state.copy(searchFilter = state.searchFilter.copy(searchInContent = !state.searchFilter.searchInContent))
        }
        loadActiveTab()
    }

    fun clearSearchFilters() {
        _uiState.update { it.copy(searchFilter = SearchFilter()) }
        loadActiveTab()
    }

    fun toggleSelection(path: String) {
        _uiState.update { state ->
            val next = state.selectedPaths.toMutableSet()
            val added = next.add(path)
            if (!added) next.remove(path)
            val nextAnchor = when {
                added -> path
                next.isEmpty() -> null
                else -> state.selectionAnchorPath
            }
            state.copy(selectedPaths = next, selectionAnchorPath = nextAnchor)
        }
    }

    fun selectRangeTo(targetPath: String) {
        val items = (_uiState.value.filesState as? UiState.Success)?.data ?: return
        val targetIdx = items.indexOfFirst { it.path == targetPath }
        if (targetIdx < 0) return
        _uiState.update { state ->
            val anchorIdx = state.selectionAnchorPath?.let { anchor ->
                items.indexOfFirst { it.path == anchor }
            } ?: -1
            val next = state.selectedPaths.toMutableSet()
            if (anchorIdx >= 0) {
                val start = minOf(anchorIdx, targetIdx)
                val end = maxOf(anchorIdx, targetIdx)
                for (i in start..end) {
                    next.add(items[i].path)
                }
            } else {
                next.add(targetPath)
            }
            state.copy(selectedPaths = next, selectionAnchorPath = targetPath)
        }
    }

    fun selectAll() {
        val items = (_uiState.value.filesState as? UiState.Success)?.data ?: return
        _uiState.update { state ->
            val allPaths = items.map { it.path }.toSet()
            if (allPaths.isNotEmpty() && state.selectedPaths.size == allPaths.size) {
                state.copy(selectedPaths = emptySet(), selectionAnchorPath = null)
            } else {
                state.copy(selectedPaths = allPaths, selectionAnchorPath = items.lastOrNull()?.path)
            }
        }
    }

    fun selectPaths(paths: Set<String>) {
        _uiState.update { state ->
            if (paths.isNotEmpty() && state.selectedPaths == paths) {
                state.copy(selectedPaths = emptySet(), selectionAnchorPath = null)
            } else {
                state.copy(selectedPaths = paths, selectionAnchorPath = paths.lastOrNull())
            }
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedPaths = emptySet(), selectionAnchorPath = null) }
    }

    fun moveSelectedToFolder(targetFolderPath: String) {
        val paths = _uiState.value.selectedPaths.filter { it != targetFolderPath }
        if (paths.isEmpty() || isVirtualLocation(targetFolderPath)) return
        val (conflicts, hasFolder) = fileRepository.findConflicts(paths, targetFolderPath)
        if (conflicts.isNotEmpty()) {
            showDialog(
                ExplorerDialog.PasteConflict(
                    sourcePaths = paths,
                    destDirPath = targetFolderPath,
                    move = true,
                    conflictNames = conflicts,
                    hasFolderConflict = hasFolder,
                    clearClipboardOnFinish = false
                )
            )
        } else {
            executeCopyOrMove(
                sourcePaths = paths,
                destDirPath = targetFolderPath,
                move = true,
                resolution = ConflictResolution.KEEP_BOTH,
                clearClipboardOnFinish = false,
                silentSuccess = true
            )
        }
    }

    fun setSort(field: SortField, order: SortOrder) {
        val current = _uiState.value.activeTab?.currentPath
        val hadCustom = current != null && _uiState.value.customOrdersByParent.containsKey(current)
        _uiState.update {
            it.copy(
                sortField = field,
                sortOrder = order,
                customOrdersByParent = if (hadCustom && current != null) it.customOrdersByParent - current else it.customOrdersByParent
            )
        }
        if (hadCustom && current != null) {
            viewModelScope.launch { preferencesRepository.setCustomOrder(current, emptyList()) }
        }
        persistViewSettings()
        loadActiveTab()
        if (_uiState.value.isDualPane) loadSecondaryPane()
    }

    fun resetCustomOrderForCurrentFolder() {
        val current = _uiState.value.activeTab?.currentPath ?: return
        if (!_uiState.value.customOrdersByParent.containsKey(current)) return
        _uiState.update { it.copy(customOrdersByParent = it.customOrdersByParent - current) }
        viewModelScope.launch { preferencesRepository.setCustomOrder(current, emptyList()) }
        loadActiveTab(silent = true)
        if (_uiState.value.isDualPane) loadSecondaryPane(silent = true)
    }

    fun refreshCurrentOnResume() {
        val state = _uiState.value
        if (!state.hasPermission || state.isSearchActive) return
        val path = state.activeTab?.currentPath ?: return
        if (path == PrivacyVaultManager.VAULT_VIRTUAL_PATH) return
        refreshAllPanes(silent = true)
    }

    fun setViewMode(mode: ViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
        persistViewSettings()
    }

    fun setSectionViewMode(scopeKey: String, mode: ViewMode) {
        _uiState.update { it.copy(sectionViewModes = it.sectionViewModes + (scopeKey to mode)) }
        persistViewSettings()
    }

    fun resetSectionViewMode(scopeKey: String) {
        _uiState.update { it.copy(sectionViewModes = it.sectionViewModes - scopeKey) }
        persistViewSettings()
    }

    fun cycleViewModeFor(path: String) {
        val s = _uiState.value
        val current = s.effectiveViewModeFor(path)
        val next = FileViewSpecs.nextMode(current)
        val scope = FileViewSpecs.scopeKeyFor(path)
        when {
            s.sectionViewModes.containsKey(path) -> setSectionViewMode(path, next)
            scope != null -> setSectionViewMode(scope, next)
            else -> setViewMode(next)
        }
    }

    fun setShowHidden(show: Boolean) {
        _uiState.update { it.copy(showHidden = show) }
        persistViewSettings()
        loadActiveTab()
        if (_uiState.value.isDualPane) loadSecondaryPane()
    }

    fun pullToRefresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            try {
                refreshAllPanes(silent = true)
                withTimeoutOrNull(5_000L) { loadJob?.join() }
                delay(220L)
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private fun persistViewSettings() {
        val s = _uiState.value
        viewModelScope.launch {
            preferencesRepository.saveExplorerViewSettings(
                viewMode = s.viewMode,
                sortField = s.sortField,
                sortOrder = s.sortOrder,
                showHidden = s.showHidden,
                sectionViewModes = s.sectionViewModes
            )
        }
    }

    private fun persistTabs() {
        val s = _uiState.value
        viewModelScope.launch {
            preferencesRepository.saveExplorerTabs(
                tabPaths = s.tabs.map { it.currentPath }.filter { it != PrivacyVaultManager.VAULT_VIRTUAL_PATH }.ifEmpty { listOf(fileRepository.getPrimaryRootPath()) },
                activeTabIndex = s.activeTabIndex
            )
        }
    }

    private fun persistDualPane() {
        val s = _uiState.value
        val safeSecondary = s.secondaryPath
            .takeIf { it.isNotBlank() && it != PrivacyVaultManager.VAULT_VIRTUAL_PATH }
            ?: fileRepository.getPrimaryRootPath()
        viewModelScope.launch {
            preferencesRepository.saveExplorerDualPane(
                isDualPane = s.isDualPane,
                secondaryPath = safeSecondary
            )
        }
    }

    private fun resolveRestoredPath(path: String, fallbackRoot: String): String {
        if (path == PrivacyVaultManager.VAULT_VIRTUAL_PATH) return fallbackRoot
        if (path == TrashManager.TRASH_VIRTUAL_PATH ||
            path == COLOR_FOLDERS_VIRTUAL_PATH ||
            QuickFilter.fromVirtualPath(path) != null ||
            ZipEngine.isVirtualZipPath(path)
        ) {
            return path
        }
        var current: File? = File(path)
        while (current != null) {
            if (current.exists() && current.isDirectory) return current.absolutePath
            current = current.parentFile
        }
        return fallbackRoot
    }

    fun showDialog(dialog: ExplorerDialog) {
        _uiState.update { it.copy(activeDialog = dialog) }
    }

    fun dismissDialog() {
        _uiState.update { it.copy(activeDialog = ExplorerDialog.None) }
    }

    fun suggestedNewFolderName(): String {
        val existing = ((_uiState.value.filesState as? UiState.Success)?.data.orEmpty())
            .map { it.name.lowercase() }
            .toSet()
        if ("new folder" !in existing) return "New Folder"
        var n = 2
        while ("new folder ($n)" in existing) n++
        return "New Folder ($n)"
    }

    fun suggestedNewFileName(): String {
        val existing = ((_uiState.value.filesState as? UiState.Success)?.data.orEmpty())
            .map { it.name.lowercase() }
            .toSet()
        if ("new file.txt" !in existing) return "New File.txt"
        var n = 2
        while ("new file ($n).txt" in existing) n++
        return "New File ($n).txt"
    }

    fun createFolder(name: String) {
        val parent = currentActivePanePath() ?: return
        if (isVirtualLocation(parent)) return
        viewModelScope.launch {
            dismissDialog()
            val resolved = name.trim().ifEmpty { suggestedNewFolderName() }
            when (val res = fileRepository.createFolder(parent, resolved)) {
                is AppResult.Success -> refreshAllPanes(silent = true)
                is AppResult.Failure -> _messages.emit(res.detail ?: res.reason.name)
            }
        }
    }

    fun createFile(name: String) {
        val parent = currentActivePanePath() ?: return
        if (isVirtualLocation(parent)) return
        viewModelScope.launch {
            dismissDialog()
            val resolved = name.trim().ifEmpty { suggestedNewFileName() }
            when (val res = fileRepository.createFile(parent, resolved)) {
                is AppResult.Success -> refreshAllPanes(silent = true)
                is AppResult.Failure -> _messages.emit(res.detail ?: res.reason.name)
            }
        }
    }

    fun batchRename(items: List<FileItem>, rule: BatchRenameRule) {
        dismissDialog()
        if (items.isEmpty()) return
        viewModelScope.launch {
            val plan = BatchRenameEngine.previewRenames(items, rule)
            var renamedCount = 0
            for ((item, newName) in plan) {
                if (newName != item.name && newName.isNotBlank()) {
                    val res = fileRepository.rename(item.path, newName)
                    if (res is AppResult.Success) renamedCount++
                }
            }
            clearSelection()
            refreshAllPanes(silent = true)
        }
    }

    fun renameItem(item: FileItem, newName: String) {
        viewModelScope.launch {
            dismissDialog()
            when (val res = fileRepository.rename(item.path, newName)) {
                is AppResult.Success -> {
                    appContext?.let { ctx ->
                        val parent = File(item.path).parentFile
                        if (parent != null) {
                            val newPath = File(parent, newName).absolutePath
                            val updated = StatusTagStore.renamePath(ctx, item.path, newPath)
                            _uiState.update { it.copy(statusTags = updated) }
                        }
                    }
                    refreshAllPanes(silent = true)
                }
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
        val destDir = currentActivePanePath() ?: return
        if (isVirtualLocation(destDir)) return
        val (conflicts, hasFolder) = fileRepository.findConflicts(clip.paths, destDir)
        if (conflicts.isNotEmpty()) {
            showDialog(
                ExplorerDialog.PasteConflict(
                    sourcePaths = clip.paths,
                    destDirPath = destDir,
                    move = clip.isCut,
                    conflictNames = conflicts,
                    hasFolderConflict = hasFolder,
                    clearClipboardOnFinish = clip.isCut
                )
            )
        } else {
            executeCopyOrMove(
                sourcePaths = clip.paths,
                destDirPath = destDir,
                move = clip.isCut,
                resolution = ConflictResolution.KEEP_BOTH,
                clearClipboardOnFinish = clip.isCut
            )
        }
    }

    fun resolvePasteConflict(dialog: ExplorerDialog.PasteConflict, resolution: ConflictResolution) {
        dismissDialog()
        executeCopyOrMove(
            sourcePaths = dialog.sourcePaths,
            destDirPath = dialog.destDirPath,
            move = dialog.move,
            resolution = resolution,
            clearClipboardOnFinish = dialog.clearClipboardOnFinish
        )
    }

    private fun executeCopyOrMove(
        sourcePaths: List<String>,
        destDirPath: String,
        move: Boolean,
        resolution: ConflictResolution,
        clearClipboardOnFinish: Boolean,
        silentSuccess: Boolean = false
    ) {
        viewModelScope.launch {
            val res = runWithDebouncedProgress { onProgress ->
                fileRepository.copyOrMovePaths(
                    sourcePaths = sourcePaths,
                    destDirPath = destDirPath,
                    move = move,
                    conflictResolution = resolution,
                    onProgress = onProgress
                )
            }
            _uiState.update {
                it.copy(
                    clipboard = if (clearClipboardOnFinish) null else it.clipboard,
                    selectedPaths = emptySet(),
                    selectionAnchorPath = null
                )
            }
            when (res) {
                is AppResult.Success -> {
                    if (move && res.data > 0) optimisticallyRemovePaths(sourcePaths)
                    refreshAllPanes(silent = true)
                    if (res.data > 0) {
                        if (silentSuccess && move) {
                            showTransientMoveNotice("→ ${File(destDirPath).name}")
                        } else if (!silentSuccess) {
                            _messages.emit(if (move) "${res.data} item(s) moved" else "${res.data} item(s) pasted")
                        }
                    }
                }
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    private suspend fun <T> runWithDebouncedProgress(
        block: suspend (onProgress: (FileOperationProgress) -> Unit) -> T
    ): T = coroutineScope {
        val latestProgress = AtomicReference<FileOperationProgress?>(null)
        val finished = AtomicBoolean(false)
        val progressTimer = launch {
            delay(350L)
            if (isActive && !finished.get()) {
                latestProgress.get()?.let { p -> _uiState.update { it.copy(activeProgress = p) } }
            }
        }
        try {
            block { progress ->
                latestProgress.set(progress)
                if (!finished.get() && _uiState.value.activeProgress != null) {
                    _uiState.update { it.copy(activeProgress = progress) }
                }
            }
        } finally {
            finished.set(true)
            progressTimer.cancel()
            _uiState.update { it.copy(activeProgress = null) }
        }
    }

    private fun optimisticallyRemovePaths(paths: List<String>) {
        if (paths.isEmpty()) return
        val removeSet = paths.toSet()
        val affectedParents = paths.mapNotNull { File(it).parentFile?.absolutePath }.toSet()
        affectedParents.forEach { parent ->
            val cached = InstantListCache.getList(parent)
            if (!cached.isNullOrEmpty()) {
                InstantListCache.putList(parent, cached.filterNot { it.path in removeSet })
            }
        }
        _uiState.update { state ->
            val nextPrimary = when (val fs = state.filesState) {
                is UiState.Success -> {
                    val filtered = fs.data.filterNot { it.path in removeSet }
                    if (filtered.isEmpty()) UiState.Empty else UiState.Success(filtered)
                }
                else -> fs
            }
            val nextSecondary = when (val sfs = state.secondaryFilesState) {
                is UiState.Success -> {
                    val filtered = sfs.data.filterNot { it.path in removeSet }
                    if (filtered.isEmpty()) UiState.Empty else UiState.Success(filtered)
                }
                else -> sfs
            }
            state.copy(
                filesState = nextPrimary,
                secondaryFilesState = nextSecondary,
                selectedPaths = emptySet(),
                selectionAnchorPath = null
            )
        }
    }

    fun deletePaths(paths: List<String>) {
        viewModelScope.launch {
            dismissDialog()
            val res = runWithDebouncedProgress { onProgress ->
                fileRepository.moveToTrash(paths, onProgress)
            }
            _uiState.update { it.copy(selectedPaths = emptySet(), selectionAnchorPath = null) }
            when (res) {
                is AppResult.Success -> {
                    if (res.data > 0) {
                        optimisticallyRemovePaths(paths)
                        _undoEvents.emit(TrashUndoEvent("${res.data} item(s) moved to Recycle Bin", paths))
                    }
                    refreshAllPanes(silent = true)
                }
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun undoTrashMove(event: TrashUndoEvent) {
        if (event.originalPaths.isEmpty()) return
        viewModelScope.launch {
            val trashRes = fileRepository.listTrash()
            if (trashRes !is AppResult.Success) {
                _messages.emit("Could not restore items")
                return@launch
            }
            val targetSet = event.originalPaths.toSet()
            val latestByPath = trashRes.data
                .filter { it.originalPath in targetSet }
                .sortedByDescending { it.deletedAtMs }
                .distinctBy { it.originalPath }
            var restored = 0
            for (item in latestByPath) {
                if (fileRepository.restoreTrashItem(item) is AppResult.Success) {
                    restored++
                }
            }
            if (restored > 0) {
                refreshAllPanes(silent = true)
                _messages.emit("$restored item(s) restored")
            }
        }
    }

    fun deletePathsPermanently(paths: List<String>) {
        viewModelScope.launch {
            dismissDialog()
            val res = runWithDebouncedProgress { onProgress ->
                fileRepository.deletePaths(paths, onProgress)
            }
            _uiState.update { it.copy(selectedPaths = emptySet(), selectionAnchorPath = null) }
            when (res) {
                is AppResult.Success -> {
                    if (res.data > 0) {
                        optimisticallyRemovePaths(paths)
                        _messages.emit("${res.data} item(s) deleted permanently")
                    }
                    refreshAllPanes(silent = true)
                }
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun createZip(paths: List<String>, archiveName: String, password: String? = null) {
        val dir = currentActivePanePath() ?: return
        if (isVirtualLocation(dir)) return
        val finalName = if (archiveName.endsWith(".zip", true) || archiveName.endsWith(".rar", true)) archiveName else "$archiveName.zip"
        val destZipPath = File(dir, finalName).absolutePath
        viewModelScope.launch {
            dismissDialog()
            val res = runWithDebouncedProgress { onProgress ->
                fileRepository.createZip(paths, destZipPath, password, onProgress)
            }
            _uiState.update { it.copy(selectedPaths = emptySet(), selectionAnchorPath = null) }
            when (res) {
                is AppResult.Success -> refreshAllPanes(silent = true)
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun extractZip(archivePath: String, explicitPassword: String? = null) {
        val currentDir = currentActivePanePath() ?: return
        if (isVirtualLocation(currentDir)) return
        val pass = explicitPassword ?: _uiState.value.archivePasswords[archivePath]
        val baseName = File(archivePath).name.removeSuffix(".tar.gz").substringBeforeLast('.').ifEmpty { "extracted" }
        var destCandidate = File(currentDir, baseName)
        var n = 1
        while (destCandidate.exists()) {
            destCandidate = File(currentDir, "$baseName ($n)")
            n++
        }
        val destDir = destCandidate.absolutePath
        viewModelScope.launch {
            val res = runWithDebouncedProgress { onProgress ->
                fileRepository.extractZip(archivePath, destDir, pass, onProgress)
            }
            _uiState.update { it.copy(selectedPaths = emptySet(), selectionAnchorPath = null) }
            when (res) {
                is AppResult.Success -> refreshAllPanes(silent = true)
                is AppResult.Failure -> {
                    if (res.detail == ZipEngine.PASSWORD_REQUIRED_TOKEN) {
                        _uiState.update {
                            it.copy(
                                activeDialog = ExplorerDialog.ArchivePassword(
                                    archivePath = archivePath,
                                    extractAll = true
                                )
                            )
                        }
                    } else {
                        _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
                    }
                }
            }
        }
    }

    fun pinCurrentFolderBookmark() {
        val tab = _uiState.value.activeTab ?: return
        if (isVirtualLocation(tab.currentPath)) return
        viewModelScope.launch {
            fileRepository.addBookmark(tab.title, tab.currentPath)
        }
    }

    fun removeBookmark(path: String) {
        viewModelScope.launch {
            fileRepository.removeBookmark(path)
        }
    }

    fun requestOpenVault() {
        val state = _uiState.value
        when {
            !state.hasPrivacyPin -> showDialog(ExplorerDialog.SetPrivacyPin(PrivacyPendingAction.OpenVault))
            !state.isPrivacyUnlocked -> showDialog(ExplorerDialog.EnterPrivacyPin(PrivacyPendingAction.OpenVault))
            else -> navigateTo(PrivacyVaultManager.VAULT_VIRTUAL_PATH)
        }
    }

    fun requestHideItems(paths: List<String>) {
        if (paths.isEmpty()) return
        if (!_uiState.value.hasPrivacyPin) {
            showDialog(ExplorerDialog.SetPrivacyPin(PrivacyPendingAction.HideItems(paths)))
        } else {
            hideItems(paths)
        }
    }

    fun requestLockFolders(paths: List<String>) {
        if (paths.isEmpty()) return
        if (!_uiState.value.hasPrivacyPin) {
            showDialog(ExplorerDialog.SetPrivacyPin(PrivacyPendingAction.LockFolders(paths)))
        } else {
            lockFolders(paths)
        }
    }

    fun requestLockedFolder(folderPath: String, folderName: String) {
        val state = _uiState.value
        when {
            !state.hasPrivacyPin -> showDialog(
                ExplorerDialog.SetPrivacyPin(PrivacyPendingAction.UnlockFolder(folderPath, folderName))
            )
            !state.isPrivacyUnlocked -> showDialog(
                ExplorerDialog.EnterPrivacyPin(PrivacyPendingAction.UnlockFolder(folderPath, folderName))
            )
            else -> showDialog(ExplorerDialog.LockedFolderActions(folderPath, folderName))
        }
    }

    fun submitNewPrivacyPin(pin: String, pendingAction: PrivacyPendingAction) {
        viewModelScope.launch {
            preferencesRepository.setPrivacyPin(pin)
            _uiState.update { it.copy(hasPrivacyPin = true, isPrivacyUnlocked = true, activeDialog = ExplorerDialog.None) }
            executePrivacyPendingAction(pendingAction)
        }
    }

    fun verifyPrivacyPin(pin: String, pendingAction: PrivacyPendingAction): Boolean {
        val ok = ThemePreferencesDataStore.hashPin(pin) == privacyPinHash
        if (ok) {
            _uiState.update { it.copy(isPrivacyUnlocked = true, activeDialog = ExplorerDialog.None) }
            executePrivacyPendingAction(pendingAction)
        }
        return ok
    }

    private fun executePrivacyPendingAction(action: PrivacyPendingAction) {
        when (action) {
            PrivacyPendingAction.OpenVault -> navigateTo(PrivacyVaultManager.VAULT_VIRTUAL_PATH)
            is PrivacyPendingAction.HideItems -> hideItems(action.paths)
            is PrivacyPendingAction.LockFolders -> lockFolders(action.paths)
            is PrivacyPendingAction.UnlockFolder -> showDialog(
                ExplorerDialog.LockedFolderActions(action.folderPath, action.folderName)
            )
        }
    }

    fun lockPrivacySession(cacheDir: File) {
        fileRepository.clearVaultPreviewCache(cacheDir)
        _uiState.update { it.copy(isPrivacyUnlocked = false, selectedVaultIds = emptySet()) }
        if (_uiState.value.activeTab?.currentPath == PrivacyVaultManager.VAULT_VIRTUAL_PATH) {
            navigateTo(fileRepository.getPrimaryRootPath())
        }
    }

    private fun hideItems(paths: List<String>) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedPaths = emptySet()) }
            when (val res = runWithDebouncedProgress { onProgress ->
                fileRepository.hideItems(paths, onProgress)
            }) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(activeProgress = null) }
                    optimisticallyRemovePaths(paths)
                    _messages.emit("${res.data} item(s) hidden in Private Vault")
                    refreshAllPanes(silent = true)
                }
                is AppResult.Failure -> {
                    _uiState.update { it.copy(activeProgress = null) }
                    _messages.emit(res.detail ?: res.reason.name)
                }
            }
        }
    }

    fun toggleVaultSelection(id: String) {
        _uiState.update { state ->
            val next = if (id in state.selectedVaultIds) state.selectedVaultIds - id else state.selectedVaultIds + id
            state.copy(selectedVaultIds = next)
        }
    }

    fun selectAllVault() {
        _uiState.update { state ->
            val allIds = state.vaultItems.map { it.id }.toSet()
            val next = if (allIds.isNotEmpty() && state.selectedVaultIds.size == allIds.size) emptySet() else allIds
            state.copy(selectedVaultIds = next)
        }
    }

    fun clearVaultSelection() {
        _uiState.update { it.copy(selectedVaultIds = emptySet()) }
    }

    fun unhideVaultItems(items: List<VaultItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(selectedVaultIds = emptySet()) }
            when (val res = runWithDebouncedProgress { onProgress ->
                fileRepository.unhideItems(items, onProgress)
            }) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(activeProgress = null) }
                    _messages.emit("${res.data} item(s) restored")
                    refreshAllPanes(silent = true)
                }
                is AppResult.Failure -> {
                    _uiState.update { it.copy(activeProgress = null) }
                    _messages.emit(res.detail ?: res.reason.name)
                }
            }
        }
    }


    fun exportVaultBackup(password: String) {
        viewModelScope.launch {
            dismissDialog()
            val dlDir = android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DOWNLOADS
            )
            val res = runWithDebouncedProgress { onProgress ->
                fileRepository.exportVaultBackup(password, dlDir, onProgress)
            }
            when (res) {
                is AppResult.Success -> _messages.emit("Vault backup saved: ${res.data.name}")
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun importVaultBackup(uri: android.net.Uri, password: String) {
        viewModelScope.launch {
            dismissDialog()
            val res = runWithDebouncedProgress { onProgress ->
                fileRepository.importVaultBackupFromUri(uri, password, onProgress)
            }
            when (res) {
                is AppResult.Success -> {
                    _messages.emit("${res.data} item(s) restored to Vault")
                    loadActiveTab()
                }
                is AppResult.Failure -> _messages.emit(res.detail ?: ErrorReason.IO_ERROR.name)
            }
        }
    }

    fun deleteVaultItemsPermanently(items: List<VaultItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(selectedVaultIds = emptySet()) }
            when (val res = fileRepository.deleteVaultItemsPermanently(items)) {
                is AppResult.Success -> {
                    _messages.emit("${res.data} hidden item(s) deleted")
                    loadActiveTab()
                }
                is AppResult.Failure -> _messages.emit(res.detail ?: res.reason.name)
            }
        }
    }

    fun openVaultItemPreview(item: VaultItem, cacheDir: File, onReady: (File) -> Unit) {
        if (item.isDirectory) {
            viewModelScope.launch {
                _messages.emit("Restore folder to browse its contents")
            }
            return
        }
        viewModelScope.launch {
            when (val res = fileRepository.decryptVaultItemForPreview(item, cacheDir)) {
                is AppResult.Success -> onReady(res.data)
                is AppResult.Failure -> _messages.emit(res.detail ?: res.reason.name)
            }
        }
    }

    private fun lockFolders(paths: List<String>) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedPaths = emptySet()) }
            when (val res = runWithDebouncedProgress { onProgress ->
                fileRepository.lockFolders(paths, onProgress)
            }) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(activeProgress = null) }
                    _messages.emit("${res.data} folder(s) encrypted & locked")
                    refreshAllPanes(silent = true)
                }
                is AppResult.Failure -> {
                    _uiState.update { it.copy(activeProgress = null) }
                    _messages.emit(res.detail ?: res.reason.name)
                }
            }
        }
    }

    fun unlockFolder(folderPath: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedPaths = emptySet(), activeDialog = ExplorerDialog.None) }
            when (val res = runWithDebouncedProgress { onProgress ->
                fileRepository.unlockFolder(folderPath, onProgress)
            }) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(activeProgress = null) }
                    _messages.emit("Folder unlocked (${res.data} file(s) restored)")
                    refreshAllPanes(silent = true)
                }
                is AppResult.Failure -> {
                    _uiState.update { it.copy(activeProgress = null) }
                    _messages.emit(res.detail ?: res.reason.name)
                }
            }
        }
    }

    private fun refreshAllPanes(silent: Boolean = false) {
        loadActiveTab(silent = silent)
        if (_uiState.value.isDualPane) loadSecondaryPane(silent = silent)
    }

    fun toggleTagFilter(label: String) {
        val key = label.trim().lowercase()
        if (key.isEmpty()) return
        _uiState.update { state ->
            val next = if (key in state.selectedTagFilters) {
                state.selectedTagFilters - key
            } else {
                state.selectedTagFilters + key
            }
            state.copy(selectedTagFilters = next)
        }
    }

    fun clearTagFilters() {
        _uiState.update { it.copy(selectedTagFilters = emptySet()) }
    }

    fun setStatusTags(paths: List<String>, tags: List<StatusTag>) {
        if (paths.isEmpty()) return
        val ctx = appContext ?: return
        val updated = StatusTagStore.setTags(ctx, paths, tags)
        _uiState.update { state ->
            val closePicker = state.activeDialog is ExplorerDialog.StatusTagPicker
            state.copy(
                statusTags = updated,
                activeDialog = if (closePicker) ExplorerDialog.None else state.activeDialog,
                selectedPaths = if (closePicker) emptySet() else state.selectedPaths
            )
        }
    }

    fun setItemColors(paths: List<String>, colorId: String?) {
        if (paths.isEmpty()) return
        viewModelScope.launch {
            paths.forEach { p -> preferencesRepository.setFolderColor(p, colorId) }
            _uiState.update { state ->
                val closePicker = state.activeDialog is ExplorerDialog.ColorPicker
                state.copy(
                    activeDialog = if (closePicker) ExplorerDialog.None else state.activeDialog,
                    selectedPaths = if (closePicker) emptySet() else state.selectedPaths
                )
            }
        }
    }

    private fun applyOrdering(parentPath: String, items: List<FileItem>): List<FileItem> {
        val state = _uiState.value
        val customOrder = state.customOrdersByParent[parentPath]
        val base = FolderOrderingHelper.applySmartCustomOrder(items, customOrder)
        val pinned = state.pinnedPaths
        if (pinned.isEmpty()) return base
        val (pinnedItems, unpinnedItems) = base.partition { it.path in pinned }
        return pinnedItems + unpinnedItems
    }

    private fun showTransientMoveNotice(notice: String) {
        moveNoticeJob?.cancel()
        moveNoticeJob = viewModelScope.launch {
            _uiState.update { it.copy(transientMoveNotice = notice) }
            delay(1400L)
            _uiState.update { it.copy(transientMoveNotice = null) }
        }
    }

    fun togglePinPaths(paths: List<String>) {
        if (paths.isEmpty()) return
        val currentlyPinned = _uiState.value.pinnedPaths
        val shouldPin = paths.any { it !in currentlyPinned }
        viewModelScope.launch {
            preferencesRepository.setPinnedPaths(paths, shouldPin)
            _uiState.update { it.copy(selectedPaths = emptySet(), selectionAnchorPath = null) }
        }
    }

    fun reorderItemsInCurrentFolder(selectedPaths: Set<String>, insertIndex: Int) {
        val parentPath = _uiState.value.activeTab?.currentPath ?: return
        if (isVirtualLocation(parentPath)) return
        val items = (_uiState.value.filesState as? UiState.Success)?.data ?: return
        if (selectedPaths.isEmpty()) return
        val moving = items.filter { it.path in selectedPaths }
        if (moving.isEmpty()) return
        val removedBefore = items.take(insertIndex.coerceIn(0, items.size)).count { it.path in selectedPaths }
        val remaining = items.filterNot { it.path in selectedPaths }.toMutableList()
        val safeTarget = (insertIndex - removedBefore).coerceIn(0, remaining.size)
        remaining.addAll(safeTarget, moving)
        val pinned = _uiState.value.pinnedPaths
        val finalOrder = if (pinned.isEmpty()) remaining else {
            val (p, u) = remaining.partition { it.path in pinned }
            p + u
        }
        val orderedPaths = finalOrder.map { it.path }
        _uiState.update {
            it.copy(
                filesState = UiState.Success(finalOrder),
                customOrdersByParent = it.customOrdersByParent + (parentPath to orderedPaths),
                selectedPaths = emptySet(),
                selectionAnchorPath = null
            )
        }
        viewModelScope.launch {
            preferencesRepository.setCustomOrder(parentPath, orderedPaths)
        }
    }

    fun toggleColorFilter(colorId: String) {
        _uiState.update { state ->
            val next = if (colorId in state.selectedColorFilters) {
                state.selectedColorFilters - colorId
            } else {
                state.selectedColorFilters + colorId
            }
            state.copy(selectedColorFilters = next)
        }
        loadActiveTab(silent = true)
    }

    fun setColorTypeFilter(filter: ColorItemTypeFilter) {
        if (_uiState.value.colorTypeFilter == filter) return
        _uiState.update { it.copy(colorTypeFilter = filter) }
        loadActiveTab(silent = true)
    }

    private fun isVirtualLocation(path: String): Boolean =
        ZipEngine.isVirtualZipPath(path) ||
            QuickFilter.fromVirtualPath(path) != null ||
            path == TrashManager.TRASH_VIRTUAL_PATH ||
            path == PrivacyVaultManager.VAULT_VIRTUAL_PATH ||
            path == COLOR_FOLDERS_VIRTUAL_PATH

    private fun tabTitleFor(path: String): String {
        if (path == TrashManager.TRASH_VIRTUAL_PATH) return "Recycle Bin"
        if (path == PrivacyVaultManager.VAULT_VIRTUAL_PATH) return "Private Vault"
        if (path == COLOR_FOLDERS_VIRTUAL_PATH) return "Colored"
        QuickFilter.fromVirtualPath(path)?.let { f ->
            return f.name.lowercase().replaceFirstChar { it.uppercase() }
        }
        val parsedZip = ZipEngine.parseVirtualPath(path)
        if (parsedZip != null) {
            val (zipPath, inner) = parsedZip
            return if (inner.isEmpty()) File(zipPath).name else inner.substringAfterLast('/')
        }
        val root = fileRepository.getPrimaryRootPath()
        return if (path == root) "Internal" else File(path).name.ifEmpty { path }
    }

    companion object {
        const val COLOR_FOLDERS_VIRTUAL_PATH = "vm://color-folders"

        fun factory(
            fileRepository: FileRepository,
            permissionHelper: StoragePermissionHelper,
            preferencesRepository: PreferencesRepository,
            appContext: Context? = null
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ExplorerViewModel(fileRepository, permissionHelper, preferencesRepository, appContext) as T
            }
        }
    }

    fun suggestedGroupName(parentPath: String): String {
        val existingNames = _uiState.value.virtualGroups
            .filter { it.parentPath == parentPath }
            .map { it.name.lowercase() }
            .toSet()
        var n = 1
        while ("group $n" in existingNames) {
            n++
        }
        return "Group $n"
    }

    fun createVirtualGroup(paths: List<String>, rawName: String) {
        val parentPath = currentActivePanePath() ?: return
        if (paths.isEmpty() || isVirtualLocation(parentPath)) return
        val finalName = rawName.trim().ifEmpty { suggestedGroupName(parentPath) }
        val pathSet = paths.toSet()
        val updated = _uiState.value.virtualGroups.mapNotNull { g ->
            if (g.parentPath == parentPath) {
                val remaining = g.itemPaths.filterNot { it in pathSet }
                if (remaining.isEmpty()) null else g.copy(itemPaths = remaining)
            } else {
                g
            }
        } + VirtualGroup(
            id = java.util.UUID.randomUUID().toString(),
            parentPath = parentPath,
            name = finalName,
            itemPaths = paths.distinct(),
            isExpanded = false
        )
        _uiState.update { it.copy(virtualGroups = updated, selectedPaths = emptySet(), selectionAnchorPath = null) }
        viewModelScope.launch {
            dismissDialog()
            preferencesRepository.saveVirtualGroups(updated)
        }
    }

    fun addPathsToVirtualGroup(groupId: String, paths: List<String>) {
        if (paths.isEmpty()) return
        val pathSet = paths.toSet()
        val updated = _uiState.value.virtualGroups.mapNotNull { g ->
            when {
                g.id == groupId -> g.copy(itemPaths = (g.itemPaths + paths).distinct())
                else -> {
                    val remaining = g.itemPaths.filterNot { it in pathSet }
                    if (remaining.isEmpty()) null else g.copy(itemPaths = remaining)
                }
            }
        }
        _uiState.update { it.copy(virtualGroups = updated, selectedPaths = emptySet(), selectionAnchorPath = null) }
        viewModelScope.launch {
            preferencesRepository.saveVirtualGroups(updated)
        }
    }

    fun toggleVirtualGroupExpanded(groupId: String) {
        val updated = _uiState.value.virtualGroups.map { g ->
            if (g.id == groupId) g.copy(isExpanded = !g.isExpanded) else g
        }
        _uiState.update { it.copy(virtualGroups = updated) }
        viewModelScope.launch {
            preferencesRepository.saveVirtualGroups(updated)
        }
    }

    fun renameVirtualGroup(groupId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val updated = _uiState.value.virtualGroups.map { g ->
            if (g.id == groupId) g.copy(name = trimmed) else g
        }
        _uiState.update { it.copy(virtualGroups = updated) }
        viewModelScope.launch {
            dismissDialog()
            preferencesRepository.saveVirtualGroups(updated)
        }
    }

    fun setVirtualGroupColor(groupId: String, colorId: String?) {
        val updated = _uiState.value.virtualGroups.map { g ->
            if (g.id == groupId) g.copy(colorId = colorId) else g
        }
        _uiState.update { it.copy(virtualGroups = updated) }
        viewModelScope.launch {
            dismissDialog()
            preferencesRepository.saveVirtualGroups(updated)
        }
    }

    fun ungroupVirtualGroup(groupId: String) {
        val updated = _uiState.value.virtualGroups.filterNot { it.id == groupId }
        _uiState.update { it.copy(virtualGroups = updated) }
        viewModelScope.launch {
            dismissDialog()
            preferencesRepository.saveVirtualGroups(updated)
        }
    }

    fun deleteVirtualGroupAndFiles(group: VirtualGroup) {
        val updated = _uiState.value.virtualGroups.filterNot { it.id == group.id }
        _uiState.update { it.copy(virtualGroups = updated) }
        viewModelScope.launch {
            preferencesRepository.saveVirtualGroups(updated)
        }
        deletePaths(group.itemPaths)
    }

}
