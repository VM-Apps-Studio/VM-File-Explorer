package com.vm.fileexplorer.feature.explorer

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.MoreVert
import com.vm.fileexplorer.core.ui.components.VmSoftTextField
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import com.vm.fileexplorer.core.ui.components.VmAutoFitText
import com.vm.fileexplorer.core.ui.components.VmDropdownMenu
import com.vm.fileexplorer.core.ui.components.VmDropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vm.fileexplorer.R
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.snapshotFlow
import com.vm.fileexplorer.data.local.ScrollMemory
import com.vm.fileexplorer.feature.viewer.AudioPlaybackService
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import android.content.Context
import com.vm.fileexplorer.BuildConfig
import com.vm.fileexplorer.feature.settings.AppUpdateDialog
import com.vm.fileexplorer.core.common.ErrorReason
import com.vm.fileexplorer.core.common.UiState
import com.vm.fileexplorer.core.ui.components.ConfirmActionDialog
import com.vm.fileexplorer.core.ui.components.DeleteOptionsDialog
import com.vm.fileexplorer.core.ui.components.EmptyStateView
import com.vm.fileexplorer.core.ui.components.ErrorStateView
import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.core.ui.components.FileGridTile
import com.vm.fileexplorer.core.ui.components.FileListRow
import com.vm.fileexplorer.core.ui.components.FileTypeIconBadge
import com.vm.fileexplorer.core.ui.components.LoadingStateView
import com.vm.fileexplorer.core.ui.components.PermissionRequiredView
import com.vm.fileexplorer.core.ui.components.TextInputDialog
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmGlass
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmShapes
import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.FileItem
import com.vm.fileexplorer.data.filesystem.SearchDateFilter
import com.vm.fileexplorer.data.filesystem.SearchFilter
import com.vm.fileexplorer.data.filesystem.SearchSizeFilter
import com.vm.fileexplorer.data.filesystem.FolderColorOption
import com.vm.fileexplorer.data.filesystem.FileShareHelper
import com.vm.fileexplorer.data.filesystem.LocalFileDataSource.Companion.toFileItem
import com.vm.fileexplorer.data.filesystem.QuickFilter
import com.vm.fileexplorer.data.filesystem.StoragePermissionHelper
import com.vm.fileexplorer.data.filesystem.TrashItem
import com.vm.fileexplorer.data.filesystem.PrivacyVaultManager
import com.vm.fileexplorer.data.filesystem.TrashManager
import com.vm.fileexplorer.data.filesystem.VaultItem
import com.vm.fileexplorer.data.filesystem.ViewMode
import com.vm.fileexplorer.data.local.StatusTag
import com.vm.fileexplorer.data.filesystem.ZipEngine
import kotlinx.coroutines.launch
import java.io.File
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Snackbar
import com.vm.fileexplorer.core.ui.components.SmartAutoScrollTitle
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import com.vm.fileexplorer.data.filesystem.StorageRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.vm.fileexplorer.core.ui.components.FileViewSpecs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ExplorerScreen(
    viewModel: ExplorerViewModel,
    permissionHelper: StoragePermissionHelper,
    isPickerMode: Boolean = false,
    onPickFiles: ((List<String>) -> Unit)? = null,
    onOpenFile: (FileItem) -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenWifiShare: () -> Unit,
    onOpenFtpClient: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenUserGuide: () -> Unit,
    onOpenGallery: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var downloadFilter by remember { mutableStateOf(DownloadQuickFilter.ALL) }
    var docTypeFilter by remember { mutableStateOf(0) } // 0=All, 1=PDF, 2=Office, 3=Text
    val activePathForChips = state.activeTab?.currentPath.orEmpty()
    LaunchedEffect(activePathForChips) {
        if (!FolderOrderingHelper.isDownloadFolder(activePathForChips)) {
            downloadFilter = DownloadQuickFilter.ALL
        }
    }

    var showCreateMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showTabMenu by remember { mutableStateOf(false) }
    var showToolsMenu by remember { mutableStateOf(false) }
    var showSelectionMoreMenu by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("vm_update_prefs", Context.MODE_PRIVATE)
        val lastSeen = prefs.getInt("last_seen_version_code", -1)
        val current = BuildConfig.VERSION_CODE
        if (lastSeen == -1) {
            prefs.edit().putInt("last_seen_version_code", current).apply()
        } else if (current > lastSeen) {
            prefs.edit().putInt("last_seen_version_code", current).apply()
            // Clean up any leftover downloaded update APKs in cacheDir/updates
            java.io.File(context.cacheDir, "updates").deleteRecursively()
            snackbarHostState.showSnackbar(
                context.getString(R.string.update_success_banner, BuildConfig.VERSION_NAME)
            )
        }
    }

    val shareTitle = stringResource(R.string.explorer_action_share)
    val openWithTitle = stringResource(R.string.explorer_action_open_with)

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { viewModel.refreshPermissionAndLoad() }

    val legacyPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.refreshPermissionAndLoad() }

    val vaultBackupPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var displayName = "backup.zip"
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    displayName = cursor.getString(0) ?: displayName
                }
            }
            viewModel.showDialog(ExplorerDialog.ImportVaultBackup(uri, displayName))
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionAndLoad()
                viewModel.refreshCurrentOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val undoActionLabel = stringResource(R.string.action_undo)
    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }
    LaunchedEffect(undoActionLabel) {
        viewModel.undoEvents.collect { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = undoActionLabel,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoTrashMove(event)
            }
        }
    }

    val currentPath = state.activeTab?.currentPath ?: ""
    val isTrash = currentPath == TrashManager.TRASH_VIRTUAL_PATH
    val isVault = currentPath == PrivacyVaultManager.VAULT_VIRTUAL_PATH
    val isFilter = QuickFilter.fromVirtualPath(currentPath) != null
    val isColorFolders = currentPath == ExplorerViewModel.COLOR_FOLDERS_VIRTUAL_PATH
    val isInsideZip = ZipEngine.isVirtualZipPath(currentPath)
    val isRealZipArchive = isInsideZip && (ZipEngine.parseVirtualPath(currentPath)?.first?.endsWith(".zip", true) == true)
    var showPathMenu by remember { mutableStateOf(false) }
    var showJumpToPathDialog by remember { mutableStateOf(false) }
    var showFolderPropsDialog by remember { mutableStateOf(false) }
    val pathHaptics = LocalHapticFeedback.current
    val canShowPathActions = !isTrash && !isVault && !isFilter && !isColorFolders && currentPath.isNotBlank()
    val isVirtual = isTrash || isVault || isFilter || isInsideZip || isColorFolders
    val canGoUp = viewModel.canNavigateUp()

    BackHandler(
        enabled = drawerState.isOpen || state.selectedPaths.isNotEmpty() || state.isSearchActive || canGoUp
    ) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            state.selectedPaths.isNotEmpty() -> viewModel.clearSelection()
            state.isSearchActive -> viewModel.toggleSearch(false)
            canGoUp -> viewModel.navigateUp()
        }
    }

    val handleItemClick: (FileItem) -> Unit = { item ->
        when {
            state.selectedPaths.isNotEmpty() -> viewModel.toggleSelection(item.path)
            item.isDirectory && item.isLocked -> {
                viewModel.markLastVisited(currentPath, item.path)
                viewModel.requestLockedFolder(item.path, item.name)
            }
            item.isDirectory -> {
                viewModel.markLastVisited(currentPath, item.path)
                viewModel.navigateTo(item.path)
            }
            ZipEngine.isVirtualZipPath(item.path) -> {
                viewModel.markLastVisited(currentPath, item.path)
                viewModel.openVirtualZipEntry(item.path, context.cacheDir) { cachedFile ->
                    onOpenFile(cachedFile.toFileItem())
                }
            }
            ZipEngine.isSupportedArchive(item.name) -> {
                viewModel.markLastVisited(currentPath, item.path)
                viewModel.navigateTo(ZipEngine.buildVirtualPath(item.path))
            }
            else -> {
                if (item.category == FileCategory.AUDIO) {
                    val visibleItems = (state.filesState as? UiState.Success)?.data.orEmpty()
                    val audioQueue = visibleItems
                        .filter { !it.isDirectory && it.category == FileCategory.AUDIO }
                        .map { it.path }
                        .ifEmpty { listOf(item.path) }
                    AudioPlaybackService.setPendingQueue(audioQueue)
                }
                viewModel.markLastVisited(currentPath, item.path)
                onOpenFile(item)
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = VmGlass.scrimColor(),
        drawerContent = {
            ExplorerDrawerContent(
                currentPath = state.activeTab?.currentPath,
                storageRoots = state.storageRoots,
                bookmarks = state.bookmarks,
                onSelectPath = { path ->
                    scope.launch { drawerState.close() }
                    if (path == PrivacyVaultManager.VAULT_VIRTUAL_PATH) viewModel.requestOpenVault()
                    else viewModel.navigateTo(path)
                },
                onRemoveBookmark = viewModel::removeBookmark,
                onOpenAnalyzer = {
                    scope.launch { drawerState.close() }
                    onOpenAnalyzer()
                },
                onOpenDuplicates = {
                    scope.launch { drawerState.close() }
                    onOpenDuplicates()
                },
                onOpenApps = {
                    scope.launch { drawerState.close() }
                    onOpenApps()
                },
                onOpenWifiShare = {
                    scope.launch { drawerState.close() }
                    onOpenWifiShare()
                },
                onOpenFtpClient = {
                    scope.launch { drawerState.close() }
                    onOpenFtpClient()
                },
                onOpenAppearance = {
                    scope.launch { drawerState.close() }
                    onOpenAppearance()
                },
                onOpenUserGuide = {
                    scope.launch { drawerState.close() }
                    onOpenUserGuide()
                },
                onCheckUpdates = {
                    scope.launch { drawerState.close() }
                    showUpdateDialog = true
                },
                onOpenGallery = onOpenGallery?.let { nav ->
                    {
                        scope.launch { drawerState.close() }
                        nav()
                    }
                }
            )
        }
    ) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = colors.background,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(14.dp),
                        containerColor = VmGlass.surfaceColor(colors),
                        contentColor = colors.textPrimary,
                        actionColor = colors.primary
                    )
                }
            },
            topBar = {
                Column {
                    if (state.selectedTrashIds.isNotEmpty()) {
                        val allTrashSelected = state.trashItems.isNotEmpty() && state.selectedTrashIds.size == state.trashItems.size
                        Surface(
                            color = colors.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .height(48.dp)
                                    .padding(horizontal = VmDimens.space1),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = viewModel::clearTrashSelection) {
                                    Icon(
                                        Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.explorer_clear_selection),
                                        tint = colors.textPrimary
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.explorer_selected_count, state.selectedTrashIds.size),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = viewModel::toggleSelectAllTrash) {
                                    Icon(
                                        Icons.Outlined.SelectAll,
                                        contentDescription = stringResource(R.string.explorer_select_all),
                                        tint = if (allTrashSelected) colors.primary else colors.textPrimary
                                    )
                                }
                            }
                        }
                    } else if (state.selectedTrashIds.isNotEmpty()) {
                        Column {
                            HorizontalDivider(color = colors.outline)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .height(56.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = viewModel::restoreSelectedTrash) {
                                    Icon(
                                        Icons.Outlined.RestoreFromTrash,
                                        contentDescription = null,
                                        tint = colors.primary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.trash_restore_action),
                                        color = colors.primary
                                    )
                                }
                                TextButton(onClick = { viewModel.showDialog(ExplorerDialog.DeleteSelectedTrashConfirm) }) {
                                    Icon(
                                        Icons.Outlined.DeleteForever,
                                        contentDescription = null,
                                        tint = colors.error
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.dialog_delete_permanently),
                                        color = colors.error
                                    )
                                }
                            }
                        }
                    } else if (state.selectedPaths.isNotEmpty()) {
                        val totalFilesCount = (state.filesState as? UiState.Success)?.data?.size ?: 0
                        val allFilesSelected = totalFilesCount > 0 && state.selectedPaths.size == totalFilesCount
                        Surface(
                            color = colors.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .height(48.dp)
                                    .padding(horizontal = VmDimens.space1),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = viewModel::clearSelection) {
                                    Icon(
                                        Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.explorer_clear_selection),
                                        tint = colors.textPrimary
                                    )
                                }
                                val selSizeBytes = remember(state.selectedPaths, state.filesState) {
                                    val list = (state.filesState as? UiState.Success)?.data.orEmpty()
                                    list.filter { !it.isDirectory && it.path in state.selectedPaths }
                                        .sumOf { it.sizeBytes }
                                }
                                Text(
                                    text = if (selSizeBytes > 0L) {
                                        stringResource(
                                            R.string.explorer_selected_with_size,
                                            state.selectedPaths.size,
                                            FileFormatters.formatBytes(selSizeBytes)
                                        )
                                    } else {
                                        stringResource(R.string.explorer_selected_count, state.selectedPaths.size)
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = viewModel::selectAll) {
                                    Icon(
                                        Icons.Outlined.SelectAll,
                                        contentDescription = stringResource(R.string.explorer_select_all),
                                        tint = if (allFilesSelected) colors.primary else colors.textPrimary
                                    )
                                }
                            }
                        }
                    } else if (state.isSearchActive) {
                        TopAppBar(
                            title = {
                                Surface(
                                    shape = VmShapes.large,
                                    color = colors.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = VmDimens.space3),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Search,
                                            contentDescription = null,
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(VmDimens.space2))
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (state.searchQuery.isEmpty()) {
                                                Text(
                                                    text = stringResource(R.string.explorer_search_hint),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = colors.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            val searchFocusRequester = remember { FocusRequester() }
                                            val searchKeyboard = LocalSoftwareKeyboardController.current
                                            LaunchedEffect(Unit) {
                                                searchFocusRequester.requestFocus()
                                                searchKeyboard?.show()
                                            }
                                            BasicTextField(
                                                value = state.searchQuery,
                                                onValueChange = viewModel::onSearchQueryChanged,
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                                                cursorBrush = SolidColor(colors.primary),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .focusRequester(searchFocusRequester)
                                            )
                                        }
                                        if (state.searchQuery.isNotEmpty()) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = stringResource(R.string.action_close),
                                                tint = colors.textSecondary,
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clickable { viewModel.onSearchQueryChanged("") }
                                            )
                                        }
                                    }
                                }
                            },
                            navigationIcon = {
                                IconButton(onClick = { viewModel.toggleSearch(false) }) {
                                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
                        )
                        SearchFilterBar(
                            filter = state.searchFilter,
                            onToggleCategory = viewModel::toggleSearchCategory,
                            onSelectSize = viewModel::setSearchSizeFilter,
                            onSelectDate = viewModel::setSearchDateFilter,
                            onToggleContent = viewModel::toggleSearchContent,
                            onClearFilters = viewModel::clearSearchFilters
                        )
                    } else {
                        val itemCount = when {
                            isTrash -> state.trashItems.size
                            isVault -> state.vaultItems.size
                            else -> (state.filesState as? UiState.Success)?.data?.size
                        }
                        Surface(color = colors.surface) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .height(48.dp)
                                    .padding(horizontal = VmDimens.space1),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    TwoLineMenuIcon(tint = colors.textPrimary)
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .then(
                                                if (canShowPathActions) {
                                                    Modifier.clickable { showPathMenu = true }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .padding(horizontal = VmDimens.space1, vertical = 2.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            SmartAutoScrollTitle(
                                                text = state.activeTab?.title ?: stringResource(R.string.explorer_title),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.textPrimary,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (canShowPathActions) {
                                                Icon(
                                                    imageVector = Icons.Outlined.ArrowDropDown,
                                                    contentDescription = stringResource(R.string.path_dropdown_cd),
                                                    tint = colors.textSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        if (itemCount != null) {
                                            Text(
                                                text = stringResource(
                                                    R.string.folder_items_count,
                                                    FileFormatters.formatIndianCount(itemCount)
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    VmDropdownMenu(
                                        expanded = showPathMenu,
                                        onDismissRequest = { showPathMenu = false }
                                    ) {
                                        val parsedZip = ZipEngine.parseVirtualPath(currentPath)
                                        if (parsedZip != null) {
                                            val (zipFilePath, innerPath) = parsedZip
                                            val innerDisplay = if (innerPath.isBlank()) "/" else "/$innerPath"
                                            val currentZipName = if (innerPath.isBlank()) {
                                                File(zipFilePath).name
                                            } else {
                                                innerPath.trimEnd('/').substringAfterLast('/')
                                            }
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.path_menu_copy_zip_path),
                                                icon = Icons.Outlined.FolderZip,
                                                onClick = {
                                                    showPathMenu = false
                                                    pathHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    copyPathToClipboard(context, "ZIP path", zipFilePath)
                                                    scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.path_copied_msg)) }
                                                }
                                            )
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.path_menu_copy_inner_path),
                                                icon = Icons.Outlined.ContentCopy,
                                                onClick = {
                                                    showPathMenu = false
                                                    pathHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    copyPathToClipboard(context, "Inner path", innerDisplay)
                                                    scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.path_copied_msg)) }
                                                }
                                            )
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.path_menu_copy_folder_name),
                                                icon = Icons.Outlined.DriveFileRenameOutline,
                                                onClick = {
                                                    showPathMenu = false
                                                    pathHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    copyPathToClipboard(context, "Name", currentZipName)
                                                    scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.folder_name_copied_msg)) }
                                                }
                                            )
                                            HorizontalDivider(color = colors.outline)
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.path_menu_share_path),
                                                icon = Icons.Outlined.Share,
                                                onClick = {
                                                    showPathMenu = false
                                                    val shared = if (innerPath.isBlank()) zipFilePath else "$zipFilePath ($innerDisplay)"
                                                    sharePathText(context, shared, context.getString(R.string.path_share_title))
                                                }
                                            )
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.path_menu_jump_to_path),
                                                icon = Icons.Outlined.KeyboardArrowRight,
                                                onClick = {
                                                    showPathMenu = false
                                                    showJumpToPathDialog = true
                                                }
                                            )
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.path_menu_folder_properties),
                                                icon = Icons.Outlined.Info,
                                                onClick = {
                                                    showPathMenu = false
                                                    showFolderPropsDialog = true
                                                }
                                            )
                                        } else {
                                            val readable = formatReadablePath(currentPath, state.storageRoots)
                                            val folderName = File(currentPath).name.ifBlank { readable }
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.path_menu_copy_full),
                                                icon = Icons.Outlined.ContentCopy,
                                                onClick = {
                                                    showPathMenu = false
                                                    pathHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    copyPathToClipboard(context, "Folder path", currentPath)
                                                    scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.path_copied_msg)) }
                                                }
                                            )
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.path_menu_copy_readable),
                                                icon = Icons.Outlined.FolderCopy,
                                                onClick = {
                                                    showPathMenu = false
                                                    pathHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    copyPathToClipboard(context, "Location", readable)
                                                    scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.path_copied_msg)) }
                                                }
                                            )
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.path_menu_copy_folder_name),
                                                icon = Icons.Outlined.DriveFileRenameOutline,
                                                onClick = {
                                                    showPathMenu = false
                                                    pathHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    copyPathToClipboard(context, "Folder name", folderName)
                                                    scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.folder_name_copied_msg)) }
                                                }
                                            )
                                            HorizontalDivider(color = colors.outline)
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.path_menu_share_path),
                                                icon = Icons.Outlined.Share,
                                                onClick = {
                                                    showPathMenu = false
                                                    sharePathText(context, currentPath, context.getString(R.string.path_share_title))
                                                }
                                            )
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.path_menu_jump_to_path),
                                                icon = Icons.Outlined.KeyboardArrowRight,
                                                onClick = {
                                                    showPathMenu = false
                                                    showJumpToPathDialog = true
                                                }
                                            )
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.path_menu_folder_properties),
                                                icon = Icons.Outlined.Info,
                                                onClick = {
                                                    showPathMenu = false
                                                    showFolderPropsDialog = true
                                                }
                                            )
                                        }
                                    }
                                }
                                state.clipboard?.let { clip ->
                                    if (!isVirtual || isRealZipArchive) {
                                        val pasteHaptics = LocalHapticFeedback.current
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .combinedClickable(
                                                    onClick = {
                                                        if (isRealZipArchive) viewModel.addClipboardIntoCurrentZip()
                                                        else viewModel.pasteClipboard()
                                                    },
                                                    onLongClick = {
                                                        pasteHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        viewModel.clearClipboard()
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ContentPaste,
                                                contentDescription = stringResource(R.string.explorer_paste_count, clip.paths.size),
                                                tint = colors.primary
                                            )
                                        }
                                    }
                                }
                                if (isFilter) {
                                    val filterMode = state.effectiveViewModeFor(currentPath)
                                    IconButton(onClick = { viewModel.cycleViewModeFor(currentPath) }) {
                                        Icon(
                                            imageVector = when (filterMode) {
                                                ViewMode.GRID_SMALL, ViewMode.GRID_LARGE, ViewMode.GALLERY -> Icons.Outlined.ViewAgenda
                                                else -> Icons.Outlined.GridView
                                            },
                                            contentDescription = stringResource(R.string.view_cycle_cd),
                                            tint = colors.textPrimary
                                        )
                                    }
                                }
                                IconButton(onClick = viewModel::toggleDualPane) {
                                    Icon(
                                        imageVector = Icons.Outlined.ViewAgenda,
                                        contentDescription = stringResource(R.string.explorer_dual_pane),
                                        tint = if (state.isDualPane) colors.primary else colors.textPrimary
                                    )
                                }
                                Box {
                                    IconButton(onClick = { showOverflowMenu = true }) {
                                        Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.explorer_more_cd))
                                    }
                                    VmDropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false }
                                    ) {
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.explorer_new_tab),
                                            icon = Icons.Outlined.Add,
                                            onClick = {
                                                showOverflowMenu = false
                                                viewModel.openNewTab()
                                            }
                                        )
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.drawer_private_vault),
                                            icon = Icons.Outlined.Lock,
                                            onClick = {
                                                showOverflowMenu = false
                                                viewModel.requestOpenVault()
                                            }
                                        )
                                        if (!isVirtual) {
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.explorer_action_bookmark),
                                                icon = Icons.Outlined.BookmarkAdd,
                                                onClick = {
                                                    showOverflowMenu = false
                                                    viewModel.pinCurrentFolderBookmark()
                                                }
                                            )
                                        }
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.action_open_settings),
                                            icon = Icons.Outlined.Settings,
                                            onClick = {
                                                showOverflowMenu = false
                                                onOpenAppearance()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.hasPermission && state.tabs.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp)
                                .background(colors.surface),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                IconButton(
                                    onClick = { showTabMenu = true },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowDropDown,
                                        contentDescription = stringResource(R.string.explorer_tab_menu_cd),
                                        tint = colors.textSecondary
                                    )
                                }
                                VmDropdownMenu(
                                    expanded = showTabMenu,
                                    onDismissRequest = { showTabMenu = false }
                                ) {
                                    VmDropdownMenuItem(
                                        text = stringResource(R.string.explorer_new_tab),
                                        icon = Icons.Outlined.Add,
                                        onClick = {
                                            showTabMenu = false
                                            viewModel.openNewTab()
                                        }
                                    )
                                    if (state.tabs.size > 1) {
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.explorer_close_tab),
                                            icon = Icons.Outlined.Close,
                                            onClick = {
                                                showTabMenu = false
                                                viewModel.closeTab(state.activeTabIndex)
                                            }
                                        )
                                    }
                                }
                            }
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(VmDimens.space2),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                itemsIndexed(state.tabs, key = { _, tab -> tab.id }) { index, tab ->
                                    val isSelected = index == state.activeTabIndex
                                    Column(
                                        modifier = Modifier
                                            .clickable { viewModel.selectTab(index) }
                                            .padding(horizontal = VmDimens.space2),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Row(
                                            modifier = Modifier.height(29.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(VmDimens.space1)
                                        ) {
                                            Text(
                                                text = tab.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isSelected) colors.primary else colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (state.tabs.size > 1) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Close,
                                                    contentDescription = stringResource(R.string.explorer_close_tab),
                                                    tint = colors.textSecondary,
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clickable { viewModel.closeTab(index) }
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(48.dp)
                                                .height(2.dp)
                                                .background(if (isSelected) colors.primary else colors.surface)
                                        )
                                    }
                                }
                            }
                        }
                        if (!isTrash && !isFilter && !isColorFolders) {
                            val activeRoot = state.storageRoots.firstOrNull { currentPath.startsWith(it.path) }
                            val isAtRoot = activeRoot != null && currentPath.trimEnd('/') == activeRoot.path.trimEnd('/')
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.surface)
                            ) {
                                BreadcrumbBar(
                                    path = currentPath,
                                    onNavigateTo = viewModel::navigateTo,
                                    onLongClickPath = { target ->
                                        val parsedZip = ZipEngine.parseVirtualPath(target)
                                        val copyText = if (parsedZip != null) {
                                            val (zFile, inner) = parsedZip
                                            if (inner.isBlank()) zFile else "$zFile (/$inner)"
                                        } else {
                                            target
                                        }
                                        pathHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        copyPathToClipboard(context, "Folder path", copyText)
                                        scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.path_copied_msg)) }
                                    }
                                )
                                if (isAtRoot && activeRoot != null && activeRoot.totalBytes > 0L) {
                                    val usedPct = (((activeRoot.totalBytes - activeRoot.freeBytes) * 100L) / activeRoot.totalBytes).toInt().coerceIn(0, 100)
                                    Text(
                                        text = "${FileFormatters.formatBytes(activeRoot.freeBytes)} free • $usedPct%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        modifier = Modifier.padding(
                                            start = VmDimens.space4,
                                            end = VmDimens.space3,
                                            bottom = VmDimens.space1
                                        )
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = colors.outline)
                    }
                }
            },
            bottomBar = {
                if (state.selectedPaths.isNotEmpty() && isRealZipArchive) {
                    Surface(color = colors.surface, contentColor = colors.textPrimary) {
                        Column {
                            HorizontalDivider(color = colors.outline)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .height(56.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = {
                                    viewModel.showDialog(ExplorerDialog.DeleteZipEntriesConfirm(state.selectedPaths.toList()))
                                }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.explorer_action_delete))
                                }
                            }
                        }
                    }
                } else if (state.selectedPaths.isNotEmpty() && !isInsideZip && !isTrash && !isVault) {
                    val items = (state.filesState as? UiState.Success)?.data.orEmpty()
                    val selectedItems = items.filter { it.path in state.selectedPaths }
                    val singleItem = selectedItems.singleOrNull()
                    val isSingleArchive = singleItem != null && !singleItem.isDirectory &&
                        ZipEngine.isSupportedArchive(singleItem.name)
                    val hasFilesOnly = selectedItems.any { !it.isDirectory }
                    val allFolders = selectedItems.isNotEmpty() && selectedItems.all { it.isDirectory }
                    val unlockedFolders = selectedItems.filter { it.isDirectory && !it.isLocked }
                    val singleLockedFolder = singleItem?.takeIf { it.isDirectory && it.isLocked }

                    Surface(color = colors.surface, contentColor = colors.textPrimary) {
                        Column {
                            HorizontalDivider(color = colors.outline)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .height(56.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val pickedFilePaths = selectedItems.filter { !it.isDirectory }.map { it.path }
                                if (isPickerMode && pickedFilePaths.isNotEmpty()) {
                                    TextButton(onClick = { onPickFiles?.invoke(pickedFilePaths) }) {
                                        Text(
                                            text = stringResource(R.string.picker_attach_count, pickedFilePaths.size),
                                            color = colors.primary
                                        )
                                    }
                                }
                                val actionHaptics = LocalHapticFeedback.current
                                IconButton(onClick = {
                                    actionHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.copySelected(cut = false)
                                }) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.explorer_action_copy))
                                }
                                IconButton(onClick = {
                                    actionHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.copySelected(cut = true)
                                }) {
                                    Icon(Icons.Outlined.ContentCut, contentDescription = stringResource(R.string.explorer_action_cut))
                                }
                                IconButton(onClick = {
                                    viewModel.showDialog(ExplorerDialog.DeleteConfirm(state.selectedPaths.toList()))
                                }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.explorer_action_delete))
                                }
                                if (hasFilesOnly) {
                                    IconButton(onClick = {
                                        FileShareHelper.shareFiles(context, state.selectedPaths.toList(), shareTitle)
                                        viewModel.clearSelection()
                                    }) {
                                        Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.explorer_action_share))
                                    }
                                }
                                if (singleItem != null) {
                                    IconButton(onClick = { viewModel.showDialog(ExplorerDialog.Rename(singleItem)) }) {
                                        Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = stringResource(R.string.explorer_action_rename))
                                    }
                                } else if (selectedItems.size >= 2 && !isVirtual) {
                                    IconButton(onClick = { viewModel.showDialog(ExplorerDialog.BatchRename(selectedItems)) }) {
                                        Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = stringResource(R.string.explorer_action_rename))
                                    }
                                }
                                Box {
                                    IconButton(onClick = { showSelectionMoreMenu = true }) {
                                        Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.explorer_more_cd))
                                    }
                                    VmDropdownMenu(
                                        expanded = showSelectionMoreMenu,
                                        onDismissRequest = { showSelectionMoreMenu = false },
                                        offset = DpOffset(x = 8.dp, y = (-8).dp)
                                    ) {
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.explorer_action_color),
                                            icon = Icons.Outlined.Palette,
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                viewModel.showDialog(ExplorerDialog.ColorPicker(state.selectedPaths.toList()))
                                            }
                                        )
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.explorer_action_tag),
                                            icon = Icons.Outlined.Label,
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                viewModel.showDialog(ExplorerDialog.StatusTagPicker(state.selectedPaths.toList()))
                                            }
                                        )
                                        if (singleItem != null && !singleItem.isDirectory) {
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.explorer_action_open_with),
                                                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                                                onClick = {
                                                    showSelectionMoreMenu = false
                                                    FileShareHelper.openWith(context, singleItem.path, openWithTitle)
                                                }
                                            )
                                        }
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.explorer_action_zip),
                                            icon = Icons.Outlined.FolderZip,
                                            onClick = {
                                                showSelectionMoreMenu = false
                                                viewModel.showDialog(ExplorerDialog.ZipName(state.selectedPaths.toList()))
                                            }
                                        )
                                        if (isSingleArchive && singleItem != null) {
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.explorer_action_extract_archive),
                                                icon = Icons.Outlined.Unarchive,
                                                onClick = {
                                                    showSelectionMoreMenu = false
                                                    viewModel.extractZip(singleItem.path)
                                                }
                                            )
                                        }
                                        if (!isVirtual) {
                                            val allPinned = state.selectedPaths.all { it in state.pinnedPaths }
                                            VmDropdownMenuItem(
                                                text = stringResource(
                                                            if (allPinned) R.string.explorer_action_unpin
                                                            else R.string.explorer_action_pin
                                                        ),
                                                icon = Icons.Outlined.PushPin,
                                                onClick = {
                                                    showSelectionMoreMenu = false
                                                    viewModel.togglePinPaths(state.selectedPaths.toList())
                                                }
                                            )
                                        }
                                        if (!isVirtual) {
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.group_create_action),
                                                icon = Icons.Outlined.FolderCopy,
                                                onClick = {
                                                    showSelectionMoreMenu = false
                                                    viewModel.showDialog(
                                                        ExplorerDialog.CreateGroup(
                                                            paths = state.selectedPaths.toList(),
                                                            suggestedName = viewModel.suggestedGroupName(currentPath)
                                                        )
                                                    )
                                                }
                                            )
                                            val currentGroups = state.virtualGroups.filter { it.parentPath == currentPath }
                                            currentGroups.take(3).forEach { grp ->
                                                VmDropdownMenuItem(
                                                    text = stringResource(R.string.group_add_to_action, grp.name),
                                                    icon = Icons.Outlined.FolderCopy,
                                                    tint = colors.primary,
                                                    onClick = {
                                                        showSelectionMoreMenu = false
                                                        viewModel.addPathsToVirtualGroup(grp.id, state.selectedPaths.toList())
                                                    }
                                                )
                                            }
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.explorer_action_hide),
                                                icon = Icons.Outlined.VisibilityOff,
                                                onClick = {
                                                    showSelectionMoreMenu = false
                                                    viewModel.requestHideItems(state.selectedPaths.toList())
                                                }
                                            )
                                            if (allFolders && unlockedFolders.isNotEmpty()) {
                                                VmDropdownMenuItem(
                                                    text = stringResource(R.string.explorer_action_lock_folder),
                                                    icon = Icons.Outlined.Lock,
                                                    onClick = {
                                                        showSelectionMoreMenu = false
                                                        viewModel.requestLockFolders(unlockedFolders.map { it.path })
                                                    }
                                                )
                                            }
                                            if (singleLockedFolder != null) {
                                                VmDropdownMenuItem(
                                                    text = stringResource(R.string.explorer_action_unlock_folder),
                                                    icon = Icons.Outlined.LockOpen,
                                                    onClick = {
                                                        showSelectionMoreMenu = false
                                                        viewModel.requestLockedFolder(singleLockedFolder.path, singleLockedFolder.name)
                                                    }
                                                )
                                            }
                                        }
                                        if (singleItem != null) {
                                            HorizontalDivider(color = colors.outline)
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.explorer_action_properties),
                                                icon = Icons.Outlined.Info,
                                                onClick = {
                                                    showSelectionMoreMenu = false
                                                    viewModel.openProperties(singleItem)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (isTrash && state.selectedTrashIds.isNotEmpty()) {
                    Surface(color = colors.surface, contentColor = colors.textPrimary) {
                        Column {
                            HorizontalDivider(color = colors.outline)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .height(56.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { viewModel.restoreSelectedTrash() }) {
                                    Icon(
                                        Icons.Outlined.RestoreFromTrash,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(VmDimens.space2))
                                    Text(
                                        text = stringResource(R.string.trash_restore_action),
                                        color = colors.primary
                                    )
                                }
                                TextButton(onClick = { viewModel.showDialog(ExplorerDialog.DeleteSelectedTrashConfirm) }) {
                                    Icon(
                                        Icons.Outlined.DeleteForever,
                                        contentDescription = null,
                                        tint = colors.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(VmDimens.space2))
                                    Text(
                                        text = stringResource(R.string.trash_delete_forever),
                                        color = colors.error
                                    )
                                }
                            }
                        }
                    }
                } else if (state.hasPermission) {
                    Surface(color = colors.surface, contentColor = colors.textPrimary) {
                        Column {
                            HorizontalDivider(color = colors.outline)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .height(56.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { viewModel.showDialog(ExplorerDialog.SortAndView) }) {
                                    Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = stringResource(R.string.explorer_sort_view_cd))
                                }
                                IconButton(onClick = { viewModel.navigateTo(QuickFilter.toVirtualPath(QuickFilter.RECENT)) }) {
                                    Icon(Icons.Outlined.History, contentDescription = stringResource(R.string.filter_recent))
                                }
                                Box {
                                    IconButton(onClick = { showCreateMenu = true }) {
                                        Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.explorer_new_item_cd))
                                    }
                                    VmDropdownMenu(
                                        expanded = showCreateMenu,
                                        onDismissRequest = { showCreateMenu = false }
                                    ) {
                                        if (!isVirtual) {
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.dialog_new_folder_title),
                                                icon = Icons.Outlined.CreateNewFolder,
                                                onClick = {
                                                    showCreateMenu = false
                                                    viewModel.showDialog(ExplorerDialog.NewFolder)
                                                }
                                            )
                                            VmDropdownMenuItem(
                                                text = stringResource(R.string.dialog_new_file_title),
                                                icon = Icons.Outlined.NoteAdd,
                                                onClick = {
                                                    showCreateMenu = false
                                                    viewModel.showDialog(ExplorerDialog.NewFile)
                                                }
                                            )
                                        }
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.explorer_new_tab),
                                            icon = Icons.Outlined.Add,
                                            onClick = {
                                                showCreateMenu = false
                                                viewModel.openNewTab()
                                            }
                                        )
                                    }
                                }
                                IconButton(onClick = { viewModel.toggleSearch(!state.isSearchActive) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = stringResource(R.string.explorer_search_cd),
                                        tint = if (state.isSearchActive) colors.primary else colors.textPrimary
                                    )
                                }
                                if (state.folderColors.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.navigateTo(ExplorerViewModel.COLOR_FOLDERS_VIRTUAL_PATH) }) {
                                        Icon(
                                            Icons.Outlined.Palette,
                                            contentDescription = stringResource(R.string.explorer_color_folders_cd),
                                            tint = if (isColorFolders) colors.primary else colors.textPrimary
                                        )
                                    }
                                }
                                Box {
                                    IconButton(onClick = { showToolsMenu = true }) {
                                        Icon(Icons.Outlined.GridView, contentDescription = stringResource(R.string.explorer_tools_cd))
                                    }
                                    VmDropdownMenu(
                                        expanded = showToolsMenu,
                                        onDismissRequest = { showToolsMenu = false },
                                        offset = DpOffset(x = 8.dp, y = (-8).dp)
                                    ) {
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.action_open_analyzer),
                                            icon = Icons.Outlined.Analytics,
                                            onClick = {
                                                showToolsMenu = false
                                                onOpenAnalyzer()
                                            }
                                        )
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.action_open_duplicates),
                                            icon = Icons.Outlined.FileCopy,
                                            onClick = {
                                                showToolsMenu = false
                                                onOpenDuplicates()
                                            }
                                        )
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.action_open_apps),
                                            icon = Icons.Outlined.Apps,
                                            onClick = {
                                                showToolsMenu = false
                                                onOpenApps()
                                            }
                                        )
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.action_open_wifi_share),
                                            icon = Icons.Outlined.Wifi,
                                            onClick = {
                                                showToolsMenu = false
                                                onOpenWifiShare()
                                            }
                                        )
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.action_open_ftp_client),
                                            icon = Icons.Outlined.Cloud,
                                            onClick = {
                                                showToolsMenu = false
                                                onOpenFtpClient()
                                            }
                                        )
                                        HorizontalDivider(color = colors.outline)
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.action_open_settings),
                                            icon = Icons.Outlined.Settings,
                                            onClick = {
                                                showToolsMenu = false
                                                onOpenAppearance()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (!state.hasPermission) {
                    PermissionRequiredView(
                        onGrantClick = {
                            val intent = permissionHelper.buildManageAllFilesIntent()
                            if (intent != null) {
                                settingsLauncher.launch(intent)
                            } else {
                                legacyPermLauncher.launch(
                                    arrayOf(
                                        android.Manifest.permission.READ_EXTERNAL_STORAGE,
                                        android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                                    )
                                )
                            }
                        }
                    )
                } else {
                    if (isPickerMode) {
                        Surface(
                            color = colors.primary.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.picker_mode_banner),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = VmDimens.space4, vertical = VmDimens.space2)
                            )
                        }
                    }

                    if (isColorFolders) {
                        ColorFilterBar(
                            usedColorIds = state.folderColors.values.toSet() + state.selectedColorFilters,
                            selectedColorFilters = state.selectedColorFilters,
                            typeFilter = state.colorTypeFilter,
                            onToggleColor = viewModel::toggleColorFilter,
                            onSelectType = viewModel::setColorTypeFilter
                        )
                    }
                    val currentFolderPath = state.activeTab?.currentPath.orEmpty()
                    val hasCustomOrder = !isVault && !isColorFolders && state.customOrdersByParent[currentFolderPath]?.isNotEmpty() == true
                    if (hasCustomOrder) {
                        Surface(
                            color = colors.primary.copy(alpha = 0.10f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = VmDimens.space4, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.explorer_custom_order_active),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primary
                                )
                                Surface(
                                    color = colors.primary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable(onClick = viewModel::resetCustomOrderForCurrentFolder)
                                ) {
                                    Text(
                                        text = stringResource(R.string.explorer_custom_order_reset),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (!isVault && !isColorFolders && !state.isSearchActive && FolderOrderingHelper.isDownloadFolder(currentFolderPath)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = VmDimens.space3, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
                        ) {
                            val textChips = listOf(
                                DownloadQuickFilter.ALL to R.string.download_filter_all,
                                DownloadQuickFilter.APK to R.string.download_filter_apk,
                                DownloadQuickFilter.PDF to R.string.download_filter_pdf,
                                DownloadQuickFilter.DOCS to R.string.download_filter_docs
                            )
                            val iconChips = listOf(
                                DownloadQuickFilter.ARCHIVES to Icons.Outlined.FolderZip,
                                DownloadQuickFilter.IMAGES to Icons.Outlined.Image,
                                DownloadQuickFilter.AUDIO to Icons.Outlined.MusicNote,
                                DownloadQuickFilter.VIDEO to Icons.Outlined.Movie
                            )
                            textChips.forEach { (filter, labelRes) ->
                                val selected = downloadFilter == filter
                                Surface(
                                    color = if (selected) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { downloadFilter = filter }
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) colors.primary else colors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            iconChips.forEach { (filter, iconVec) ->
                                val selected = downloadFilter == filter
                                Surface(
                                    color = if (selected) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { downloadFilter = filter }
                                ) {
                                    Icon(
                                        imageVector = iconVec,
                                        contentDescription = filter.name,
                                        tint = if (selected) colors.primary else colors.textSecondary,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                            .size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    // Document quick-filter chips (All | PDF | Office Docs | Text)
                    val activeQuickFilter = QuickFilter.fromVirtualPath(currentFolderPath)
                    if (activeQuickFilter == QuickFilter.DOCUMENT && !state.isSearchActive) {
                        val officeExts = remember { setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "rtf", "csv", "tsv", "epub") }
                        val docChipItems = listOf(
                            0 to stringResource(R.string.download_filter_all),
                            1 to stringResource(R.string.download_filter_pdf),
                            2 to stringResource(R.string.download_filter_docs),
                            3 to stringResource(R.string.doc_filter_text)
                        )
                        androidx.compose.foundation.lazy.LazyRow(
                            contentPadding = PaddingValues(horizontal = VmDimens.space3, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            docChipItems.forEach { (id, label) ->
                                item(key = "doc_filter_$id") {
                                    val active = docTypeFilter == id
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (active) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant,
                                        border = if (active) BorderStroke(1.dp, colors.primary.copy(alpha = 0.5f)) else null,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { docTypeFilter = id }
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (active) colors.primary else colors.textSecondary,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Explicit clipboard status strip (shows Moving/Copying count + Paste + Cancel)
                    val activeClip = state.clipboard
                    if (activeClip != null && (!isVirtual || isRealZipArchive)) {
                        val clipHaptics = LocalHapticFeedback.current
                        Surface(
                            color = colors.primary.copy(alpha = 0.11f),
                            border = VmGlass.borderStroke(colors, 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = VmDimens.space3, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (activeClip.isCut) Icons.Outlined.ContentCut else Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(
                                        if (activeClip.isCut) R.string.clipboard_moving_count else R.string.clipboard_copying_count,
                                        activeClip.paths.size
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = colors.primary,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            clipHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (isRealZipArchive) viewModel.addClipboardIntoCurrentZip()
                                            else viewModel.pasteClipboard()
                                        }
                                ) {
                                    Text(
                                        text = stringResource(R.string.explorer_action_paste),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                IconButton(
                                    onClick = viewModel::clearClipboard,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.clipboard_cancel_cd),
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Dynamic Status Tag filter chips (includes presets AND all custom tags present in folder)
                    val availableTagsInFolder = remember(state.filesState, state.statusTags, state.selectedTagFilters) {
                        val items = (state.filesState as? UiState.Success)?.data.orEmpty()
                        val byKey = LinkedHashMap<String, StatusTag>()
                        for (it in items) {
                            state.statusTags[it.path].orEmpty().forEach { tag ->
                                val key = tag.label.trim().lowercase()
                                if (key.isNotEmpty() && key !in byKey) {
                                    byKey[key] = tag
                                }
                            }
                        }
                        state.selectedTagFilters.forEach { activeKey ->
                            if (activeKey !in byKey) {
                                val fallback = state.statusTags.values.flatten()
                                    .firstOrNull { it.label.trim().lowercase() == activeKey }
                                if (fallback != null) byKey[activeKey] = fallback
                            }
                        }
                        byKey.values.toList()
                    }
                    if (!isVault && !isColorFolders && (availableTagsInFolder.isNotEmpty() || state.selectedTagFilters.isNotEmpty())) {
                        androidx.compose.foundation.lazy.LazyRow(
                            contentPadding = PaddingValues(horizontal = VmDimens.space3, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item(key = "__tag_all__") {
                                val allActive = state.selectedTagFilters.isEmpty()
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (allActive) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { viewModel.clearTagFilters() }
                                ) {
                                    Text(
                                        text = stringResource(R.string.status_tag_filter_all),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (allActive) colors.primary else colors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            availableTagsInFolder.forEach { tag ->
                                val key = tag.label.trim().lowercase()
                                item(key = "tag_$key") {
                                    val selected = key in state.selectedTagFilters
                                    val tagColor = Color(tag.colorHex)
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (selected) tagColor.copy(alpha = 0.24f) else tagColor.copy(alpha = 0.10f),
                                        border = if (selected) BorderStroke(1.dp, tagColor) else null,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { viewModel.toggleTagFilter(tag.label) }
                                    ) {
                                        Text(
                                            text = tag.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tagColor,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val effectivePrimaryFilesState = remember(state.filesState, currentFolderPath, downloadFilter, docTypeFilter, isVault, isColorFolders, state.isSearchActive, state.selectedTagFilters, state.statusTags) {
                        val baseState = if (!isVault && !isColorFolders && !state.isSearchActive &&
                            FolderOrderingHelper.isDownloadFolder(currentFolderPath) &&
                            downloadFilter != DownloadQuickFilter.ALL &&
                            state.filesState is UiState.Success
                        ) {
                            val filtered = FolderOrderingHelper.filterDownloadItems(
                                (state.filesState as UiState.Success).data,
                                downloadFilter
                            )
                            if (filtered.isEmpty()) UiState.Empty else UiState.Success(filtered)
                        } else {
                            state.filesState
                        }
                        val docFiltered = if (QuickFilter.fromVirtualPath(currentFolderPath) == QuickFilter.DOCUMENT &&
                            docTypeFilter != 0 && baseState is UiState.Success
                        ) {
                            val officeExts = setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "rtf", "csv", "tsv", "epub")
                            val filtered = baseState.data.filter { item ->
                                val ext = item.extension.lowercase()
                                when (docTypeFilter) {
                                    1 -> ext == "pdf"
                                    2 -> ext in officeExts
                                    3 -> ext == "txt" || ext == "md" || ext == "markdown"
                                    else -> true
                                }
                            }
                            if (filtered.isEmpty()) UiState.Empty else UiState.Success(filtered)
                        } else {
                            baseState
                        }
                        if (!isVault && !isColorFolders && state.selectedTagFilters.isNotEmpty() && docFiltered is UiState.Success) {
                            val byTag = docFiltered.data.filter { item ->
                                state.statusTags[item.path].orEmpty().any {
                                    it.label.trim().lowercase() in state.selectedTagFilters
                                }
                            }
                            if (byTag.isEmpty()) UiState.Empty else UiState.Success(byTag)
                        } else {
                            docFiltered
                        }
                    }
                    PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = viewModel::pullToRefresh,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (isVault) {
                            VaultPaneContent(
                                vaultItems = state.vaultItems,
                                selectedIds = state.selectedVaultIds,
                                onToggleSelect = viewModel::toggleVaultSelection,
                                onSelectAll = viewModel::selectAllVault,
                                onClearSelection = viewModel::clearVaultSelection,
                                onItemClick = { item ->
                                    if (state.selectedVaultIds.isNotEmpty()) {
                                        viewModel.toggleVaultSelection(item.id)
                                    } else {
                                        viewModel.openVaultItemPreview(item, context.cacheDir) { cached ->
                                            onOpenFile(cached.toFileItem())
                                        }
                                    }
                                },
                                onRestoreItems = viewModel::unhideVaultItems,
                                onDeleteItems = { items -> viewModel.showDialog(ExplorerDialog.DeleteVaultItemsConfirm(items)) },
                                onBackupVault = { viewModel.showDialog(ExplorerDialog.ExportVaultBackup) },
                                onImportVaultBackup = {
                                    vaultBackupPickerLauncher.launch(
                                        arrayOf("application/zip", "application/x-zip-compressed", "*/*")
                                    )
                                },
                                onLockVault = { viewModel.lockPrivacySession(context.cacheDir) }
                            )
                        } else if (isTrash) {
                            TrashPaneContent(
                                trashItems = state.trashItems,
                                selectedIds = state.selectedTrashIds,
                                onToggleSelect = viewModel::toggleTrashSelection,
                                onRestore = viewModel::restoreTrashItem,
                                onDeleteForever = viewModel::deleteTrashPermanently,
                                onRestoreSelected = viewModel::restoreSelectedTrash,
                                onDeleteSelected = { viewModel.showDialog(ExplorerDialog.DeleteSelectedTrashConfirm) },
                                onRestoreAll = viewModel::restoreAllTrash,
                                onEmptyTrash = { viewModel.showDialog(ExplorerDialog.EmptyTrashConfirm) }
                            )
                        } else if (state.isDualPane) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .background(if (state.activePane == 0) colors.background else colors.surfaceVariant.copy(alpha = 0.2f))
                                        .clickable { viewModel.setActivePane(0) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.dp)
                                            .background(if (state.activePane == 0) colors.primary.copy(alpha = 0.55f) else colors.outline.copy(alpha = 0.3f))
                                    )
                                    FilePaneBody(
                                        filesState = effectivePrimaryFilesState,
                                        panePath = currentPath,
                                        viewMode = state.effectiveViewModeFor(currentPath),
                                        selectedPaths = state.selectedPaths,
                                        lastVisitedPath = state.lastVisitedChildByParent[currentPath],
                                        pinnedPaths = state.pinnedPaths,
                                        folderColors = state.folderColors,
                                        statusTags = state.statusTags,
                                        cutPaths = state.clipboard?.takeIf { it.isCut }?.paths?.toSet().orEmpty(),
                                        emptyMessageRes = if (isColorFolders) R.string.color_folders_empty else R.string.state_empty_folder,
                                        isSearchActive = state.isSearchActive,
                                        onRetry = viewModel::loadActiveTab,
                                        onItemClick = {
                                            viewModel.setActivePane(0)
                                            handleItemClick(it)
                                        },
                                        onItemLongClick = {
                                            viewModel.setActivePane(0)
                                            if (!isInsideZip || isRealZipArchive) {
                                                if (state.selectedPaths.isNotEmpty() && it.path !in state.selectedPaths) {
                                                    viewModel.selectRangeTo(it.path)
                                                } else {
                                                    viewModel.toggleSelection(it.path)
                                                }
                                            }
                                        },
                                        onDropToFolder = if (!isVirtual) viewModel::moveSelectedToFolder else null,
                                        onReorderItems = if (!isVirtual && !state.isSearchActive) { idx ->
                                            viewModel.reorderItemsInCurrentFolder(state.selectedPaths, idx)
                                        } else null
                                    )
                                }
                                HorizontalDivider(color = colors.outline)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .background(if (state.activePane == 1) colors.background else colors.surfaceVariant.copy(alpha = 0.2f))
                                        .clickable { viewModel.setActivePane(1) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.dp)
                                            .background(if (state.activePane == 1) colors.primary.copy(alpha = 0.55f) else colors.outline.copy(alpha = 0.3f))
                                    )
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        BreadcrumbBar(
                                            path = state.secondaryPath,
                                            onNavigateTo = viewModel::navigateSecondaryTo
                                        )
                                        HorizontalDivider(color = colors.outline)
                                        FilePaneBody(
                                            filesState = state.secondaryFilesState,
                                            panePath = state.secondaryPath,
                                            viewMode = state.effectiveViewModeFor(state.secondaryPath),
                                            selectedPaths = emptySet(),
                                            folderColors = state.folderColors,
                                            statusTags = state.statusTags,
                                            cutPaths = state.clipboard?.takeIf { it.isCut }?.paths?.toSet().orEmpty(),
                                            isSearchActive = false,
                                            onRetry = viewModel::loadSecondaryPane,
                                            onItemClick = { item ->
                                                viewModel.setActivePane(1)
                                                if (item.isDirectory) viewModel.navigateSecondaryTo(item.path)
                                                else onOpenFile(item)
                                            },
                                            onItemLongClick = {}
                                        )
                                    }
                                }
                            }
                        } else {
                            FilePaneBody(
                                filesState = effectivePrimaryFilesState,
                                panePath = currentPath,
                                viewMode = state.effectiveViewModeFor(currentPath),
                                selectedPaths = state.selectedPaths,
                                lastVisitedPath = state.lastVisitedChildByParent[currentPath],
                                pinnedPaths = state.pinnedPaths,
                                folderColors = state.folderColors,
                                statusTags = state.statusTags,
                                cutPaths = state.clipboard?.takeIf { it.isCut }?.paths?.toSet().orEmpty(),
                                virtualGroups = if (!isVirtual && !state.isSearchActive) {
                                    state.virtualGroups.filter { it.parentPath == currentPath }
                                } else emptyList(),
                                onToggleGroupExpand = viewModel::toggleVirtualGroupExpanded,
                                onRenameGroup = { grp -> viewModel.showDialog(ExplorerDialog.RenameGroup(grp)) },
                                onColorGroup = { grp -> viewModel.showDialog(ExplorerDialog.GroupColorPicker(grp)) },
                                onUngroup = viewModel::ungroupVirtualGroup,
                                onDeleteGroup = { grp -> viewModel.showDialog(ExplorerDialog.DeleteGroupConfirm(grp)) },
                                emptyMessageRes = if (isColorFolders) R.string.color_folders_empty else R.string.state_empty_folder,
                                isSearchActive = state.isSearchActive,
                                onRetry = viewModel::loadActiveTab,
                                onItemClick = handleItemClick,
                                onItemLongClick = { item ->
                                    if (!isInsideZip || isRealZipArchive) {
                                        if (state.selectedPaths.isNotEmpty() && item.path !in state.selectedPaths) {
                                            viewModel.selectRangeTo(item.path)
                                        } else {
                                            viewModel.toggleSelection(item.path)
                                        }
                                    }
                                },
                                onDropToFolder = if (!isVirtual) viewModel::moveSelectedToFolder else null,
                                onReorderItems = if (!isVirtual && !state.isSearchActive) { idx ->
                                    viewModel.reorderItemsInCurrentFolder(state.selectedPaths, idx)
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 76.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = state.transientMoveNotice != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                shape = VmShapes.large,
                color = colors.surfaceVariant,
                shadowElevation = 3.dp
            ) {
                Text(
                    text = state.transientMoveNotice.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = VmDimens.space4, vertical = 6.dp)
                )
            }
        }
    }

    state.activeProgress?.let { progress ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 72.dp, start = VmDimens.space4, end = VmDimens.space4),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = VmShapes.medium,
                color = colors.surface,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = VmDimens.space4, vertical = VmDimens.space3),
                    verticalArrangement = Arrangement.spacedBy(VmDimens.space1)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = progress.currentFileName,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${progress.completedCount} / ${progress.totalCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress.fraction },
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.primary
                    )
                }
            }
        }
    }

    if (showUpdateDialog) {
        AppUpdateDialog(onDismiss = { showUpdateDialog = false })
    }

    if (showJumpToPathDialog) {
        JumpToPathDialog(
            initialPath = currentPath.takeUnless { ZipEngine.isVirtualZipPath(it) }.orEmpty(),
            onDismiss = { showJumpToPathDialog = false },
            onJump = { rawInput ->
                val trimmed = rawInput.trim().trim('"').trim('\'')
                val targetFile = if (trimmed.isNotEmpty()) File(trimmed) else null
                when {
                    ZipEngine.isVirtualZipPath(trimmed) -> {
                        showJumpToPathDialog = false
                        viewModel.navigateTo(trimmed)
                    }
                    targetFile != null && targetFile.exists() && targetFile.isDirectory -> {
                        showJumpToPathDialog = false
                        viewModel.navigateTo(targetFile.absolutePath)
                    }
                    targetFile != null && targetFile.exists() && targetFile.isFile && targetFile.name.endsWith(".zip", true) -> {
                        showJumpToPathDialog = false
                        viewModel.navigateTo(ZipEngine.buildVirtualPath(targetFile.absolutePath))
                    }
                    else -> {
                        scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.jump_to_path_invalid)) }
                    }
                }
            }
        )
    }

    if (showFolderPropsDialog) {
        FolderPropertiesDialog(
            currentPath = currentPath,
            storageRoots = state.storageRoots,
            onCopy = { label, value ->
                pathHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                copyPathToClipboard(context, label, value)
                scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.path_copied_msg)) }
            },
            onDismiss = { showFolderPropsDialog = false }
        )
    }

    when (val dlg = state.activeDialog) {
        ExplorerDialog.None -> Unit
        ExplorerDialog.NewFolder -> {
            val suggestedFolder = remember(currentPath, state.filesState) { viewModel.suggestedNewFolderName() }
            TextInputDialog(
                title = stringResource(R.string.dialog_new_folder_title),
                placeholder = stringResource(R.string.dialog_auto_name_hint, suggestedFolder),
                leadingIcon = Icons.Outlined.CreateNewFolder,
                defaultIfEmpty = suggestedFolder,
                onConfirm = viewModel::createFolder,
                onDismiss = viewModel::dismissDialog
            )
        }
        ExplorerDialog.NewFile -> {
            val suggestedFile = remember(currentPath, state.filesState) { viewModel.suggestedNewFileName() }
            TextInputDialog(
                title = stringResource(R.string.dialog_new_file_title),
                placeholder = stringResource(R.string.dialog_auto_name_hint, suggestedFile),
                leadingIcon = Icons.Outlined.NoteAdd,
                defaultIfEmpty = suggestedFile,
                onConfirm = viewModel::createFile,
                onDismiss = viewModel::dismissDialog
            )
        }
        is ExplorerDialog.Rename -> SmartRenameDialog(
            item = dlg.item,
            onConfirm = { newName -> viewModel.renameItem(dlg.item, newName) },
            onDismiss = viewModel::dismissDialog
        )
        is ExplorerDialog.BatchRename -> BatchRenameDialog(
            items = dlg.items,
            onConfirm = { rule -> viewModel.batchRename(dlg.items, rule) },
            onDismiss = viewModel::dismissDialog
        )
        is ExplorerDialog.ZipName -> ZipCreateDialog(
            onConfirm = { name, pass -> viewModel.createZip(dlg.paths, name, pass) },
            onDismiss = viewModel::dismissDialog
        )
        is ExplorerDialog.ArchivePassword -> ArchivePasswordDialog(
            onConfirm = { pass ->
                viewModel.submitArchivePassword(dlg, pass, context.cacheDir) { cachedFile ->
                    onOpenFile(cachedFile.toFileItem())
                }
            },
            onDismiss = viewModel::dismissDialog
        )
        is ExplorerDialog.DeleteConfirm -> DeleteOptionsDialog(
            count = dlg.paths.size,
            onMoveToTrash = { viewModel.deletePaths(dlg.paths) },
            onDeletePermanently = { viewModel.deletePathsPermanently(dlg.paths) },
            onDismiss = viewModel::dismissDialog
        )
        is ExplorerDialog.CreateGroup -> {
            var groupName by remember(dlg) { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = viewModel::dismissDialog,
                containerColor = VmGlass.surfaceColor(colors),
                shape = RoundedCornerShape(24.dp),
                title = { Text(stringResource(R.string.group_create_title)) },
                text = {
                    VmSoftTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        placeholder = stringResource(R.string.group_name_hint, dlg.suggestedName),
                        leadingIcon = Icons.Outlined.FolderCopy,
                        autoFocus = true
                    )
                },
                confirmButton = {
                    Button(onClick = { viewModel.createVirtualGroup(dlg.paths, groupName) }) {
                        Text(stringResource(R.string.action_save))
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissDialog) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }
        is ExplorerDialog.RenameGroup -> TextInputDialog(
            title = stringResource(R.string.group_rename_title),
            initialValue = dlg.group.name,
            placeholder = stringResource(R.string.dialog_rename_hint),
            leadingIcon = Icons.Outlined.FolderCopy,
            selectBaseNameOnStart = false,
            onConfirm = { newName -> viewModel.renameVirtualGroup(dlg.group.id, newName) },
            onDismiss = viewModel::dismissDialog
        )
        is ExplorerDialog.DeleteGroupConfirm -> AlertDialog(
            onDismissRequest = viewModel::dismissDialog,
            containerColor = VmGlass.surfaceColor(colors),
            shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.group_delete_title, dlg.group.name)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space3)) {
                    Text(
                        text = stringResource(R.string.group_delete_body, dlg.group.itemPaths.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Button(
                        onClick = { viewModel.ungroupVirtualGroup(dlg.group.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.group_ungroup_action))
                    }
                    Button(
                        onClick = { viewModel.deleteVirtualGroupAndFiles(dlg.group) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.error,
                            contentColor = colors.onPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.group_delete_files_action))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = viewModel::dismissDialog) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
        is ExplorerDialog.GroupColorPicker -> ItemColorPickerDialog(
            selectedColorId = dlg.group.colorId,
            recentCustomColors = state.folderColors.values.filter { it.startsWith("#") }.distinct(),
            onSelectColor = { colorId -> viewModel.setVirtualGroupColor(dlg.group.id, colorId) },
            onDismiss = viewModel::dismissDialog
        )
        is ExplorerDialog.DeleteZipEntriesConfirm -> ConfirmActionDialog(
            title = stringResource(R.string.dialog_delete_title),
            body = stringResource(R.string.dialog_zip_delete_body, dlg.paths.size),
            confirmLabel = stringResource(R.string.dialog_delete_confirm),
            isDestructive = true,
            onConfirm = { viewModel.removeSelectedFromZip(dlg.paths) },
            onDismiss = viewModel::dismissDialog
        )
        ExplorerDialog.ExportVaultBackup -> {
            var backupPassword by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = viewModel::dismissDialog,
                containerColor = VmGlass.surfaceColor(colors),
                shape = RoundedCornerShape(24.dp),
                title = { Text(stringResource(R.string.vault_backup_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                        Text(
                            text = stringResource(R.string.vault_backup_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        VmSoftTextField(
                            value = backupPassword,
                            onValueChange = { backupPassword = it },
                            placeholder = stringResource(R.string.vault_backup_password_hint),
                            isPassword = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = backupPassword.length >= 4,
                        onClick = { viewModel.exportVaultBackup(backupPassword) }
                    ) {
                        Text(stringResource(R.string.vault_backup_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissDialog) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }
        is ExplorerDialog.ImportVaultBackup -> {
            var importPassword by remember(dlg.uri) { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = viewModel::dismissDialog,
                containerColor = VmGlass.surfaceColor(colors),
                shape = RoundedCornerShape(24.dp),
                title = { Text(stringResource(R.string.vault_import_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                        Text(
                            text = stringResource(R.string.vault_import_body, dlg.displayName),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        VmSoftTextField(
                            value = importPassword,
                            onValueChange = { importPassword = it },
                            placeholder = stringResource(R.string.vault_import_password_hint),
                            isPassword = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = importPassword.isNotEmpty(),
                        onClick = { viewModel.importVaultBackup(dlg.uri, importPassword) }
                    ) {
                        Text(stringResource(R.string.vault_import_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissDialog) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }
        ExplorerDialog.EmptyTrashConfirm -> ConfirmActionDialog(
            title = stringResource(R.string.dialog_empty_trash_title),
            body = stringResource(R.string.dialog_empty_trash_body),
            confirmLabel = stringResource(R.string.trash_empty_action),
            isDestructive = true,
            onConfirm = viewModel::emptyTrash,
            onDismiss = viewModel::dismissDialog
        )
        ExplorerDialog.DeleteSelectedTrashConfirm -> ConfirmActionDialog(
            title = stringResource(R.string.trash_delete_selected_title),
            body = stringResource(R.string.trash_delete_selected_msg, state.selectedTrashIds.size),
            confirmLabel = stringResource(R.string.dialog_delete_confirm),
            isDestructive = true,
            onConfirm = viewModel::deleteSelectedTrashPermanently,
            onDismiss = viewModel::dismissDialog
        )
        is ExplorerDialog.DeleteVaultItemsConfirm -> ConfirmActionDialog(
            title = stringResource(R.string.vault_delete_selected_title),
            body = stringResource(R.string.vault_delete_selected_msg, dlg.items.size),
            confirmLabel = stringResource(R.string.dialog_delete_confirm),
            isDestructive = true,
            onConfirm = { viewModel.deleteVaultItemsPermanently(dlg.items) },
            onDismiss = viewModel::dismissDialog
        )
        is ExplorerDialog.Properties -> FilePropertiesDialog(
            item = dlg.item,
            folderSize = dlg.folderSize,
            selectedColorId = state.folderColors[dlg.item.path],
            recentCustomColors = state.folderColors.values.filter { it.startsWith("#") }.distinct(),
            onSelectColor = { colorId -> viewModel.setItemColors(listOf(dlg.item.path), colorId) },
            onDismiss = viewModel::dismissDialog
        )
        is ExplorerDialog.ColorPicker -> {
            val currentColor = dlg.paths.mapNotNull { state.folderColors[it] }.distinct().singleOrNull()
            ItemColorPickerDialog(
                selectedColorId = currentColor,
                recentCustomColors = state.folderColors.values.filter { it.startsWith("#") }.distinct(),
                onSelectColor = { colorId -> viewModel.setItemColors(dlg.paths, colorId) },
                onDismiss = viewModel::dismissDialog
            )
        }
        is ExplorerDialog.StatusTagPicker -> {
            val perItemTags = dlg.paths.map { state.statusTags[it].orEmpty() }
            val commonTags = if (perItemTags.size == 1) perItemTags.first()
                else perItemTags.firstOrNull { it.isNotEmpty() }.orEmpty()
            StatusTagDialog(
                initialTags = commonTags,
                hasExistingTags = perItemTags.any { it.isNotEmpty() },
                onDismiss = viewModel::dismissDialog,
                onApply = { tags -> viewModel.setStatusTags(dlg.paths, tags) }
            )
        }
        ExplorerDialog.SortAndView -> {
            val activeScope = FileViewSpecs.scopeKeyFor(currentPath)
            val activeScopeTitle = activeScope?.let { state.activeTab?.title }
            SortAndViewBottomSheet(
                viewMode = state.effectiveViewModeFor(currentPath),
                globalViewMode = state.viewMode,
                scopeKey = activeScope,
                scopeTitle = activeScopeTitle,
                hasSectionOverride = activeScope != null && state.sectionViewModes.containsKey(activeScope),
                sortField = state.sortField,
                sortOrder = state.sortOrder,
                showHidden = state.showHidden,
                onViewModeSelected = viewModel::setViewMode,
                onSectionViewModeSelected = viewModel::setSectionViewMode,
                onResetSectionViewMode = viewModel::resetSectionViewMode,
                onSortSelected = viewModel::setSort,
                onShowHiddenChanged = viewModel::setShowHidden,
                onDismiss = viewModel::dismissDialog
            )
        }
        is ExplorerDialog.SetPrivacyPin -> SetPrivacyPinDialog(
            pendingAction = dlg.pendingAction,
            onDismiss = viewModel::dismissDialog,
            onConfirm = { pin -> viewModel.submitNewPrivacyPin(pin, dlg.pendingAction) }
        )
        is ExplorerDialog.EnterPrivacyPin -> EnterPrivacyPinDialog(
            onDismiss = viewModel::dismissDialog,
            onVerify = { pin -> viewModel.verifyPrivacyPin(pin, dlg.pendingAction) }
        )
        is ExplorerDialog.LockedFolderActions -> LockedFolderActionsDialog(
            folderName = dlg.folderName,
            onDismiss = viewModel::dismissDialog,
            onUnlock = { viewModel.unlockFolder(dlg.folderPath) },
            onHideToVault = {
                viewModel.dismissDialog()
                viewModel.requestHideItems(listOf(dlg.folderPath))
            }
        )
        is ExplorerDialog.PasteConflict -> PasteConflictDialog(
            conflictNames = dlg.conflictNames,
            hasFolderConflict = dlg.hasFolderConflict,
            onResolve = { resolution -> viewModel.resolvePasteConflict(dlg, resolution) },
            onDismiss = viewModel::dismissDialog
        )
    }
}

@Composable
private fun FilePaneBody(
    filesState: UiState<List<FileItem>>,
    panePath: String = "",
    viewMode: ViewMode,
    selectedPaths: Set<String>,
    lastVisitedPath: String? = null,
    pinnedPaths: Set<String> = emptySet(),
    folderColors: Map<String, String> = emptyMap(),
    statusTags: Map<String, List<StatusTag>> = emptyMap(),
    cutPaths: Set<String> = emptySet(),
    virtualGroups: List<VirtualGroup> = emptyList(),
    onToggleGroupExpand: (String) -> Unit = {},
    onRenameGroup: (VirtualGroup) -> Unit = {},
    onColorGroup: (VirtualGroup) -> Unit = {},
    onUngroup: (String) -> Unit = {},
    onDeleteGroup: (VirtualGroup) -> Unit = {},
    emptyMessageRes: Int = R.string.state_empty_folder,
    isSearchActive: Boolean,
    onRetry: () -> Unit,
    onItemClick: (FileItem) -> Unit,
    onItemLongClick: (FileItem) -> Unit,
    onDropToFolder: ((String) -> Unit)? = null,
    onReorderItems: ((Int) -> Unit)? = null
) {
    val colors = LocalVmColors.current
    val haptics = LocalHapticFeedback.current
    var dragActive by remember { mutableStateOf(false) }
    var dragPointerRoot by remember { mutableStateOf(Offset.Zero) }
    var hoveredFolderPath by remember { mutableStateOf<String?>(null) }
    var reorderInsertIndex by remember { mutableStateOf<Int?>(null) }
    var reorderLineY by remember { mutableStateOf<Float?>(null) }
    var paneOrigin by remember { mutableStateOf(Offset.Zero) }
    var paneWidthPx by remember { mutableStateOf(0f) }

    when (filesState) {
        UiState.Loading -> LoadingStateView()
        UiState.Empty -> Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateView(
                message = stringResource(
                    if (isSearchActive) R.string.state_empty_search else emptyMessageRes
                )
            )
        }
        is UiState.Error -> {
            val msg = when (filesState.reason) {
                ErrorReason.PERMISSION_DENIED -> stringResource(R.string.state_error_permission)
                ErrorReason.NOT_FOUND -> stringResource(R.string.state_error_not_found)
                else -> filesState.detail ?: stringResource(R.string.state_error_generic)
            }
            ErrorStateView(message = msg, onRetry = onRetry)
        }
        is UiState.Success -> {
            val items = filesState.data
            val itemIndexByPath = remember(items) { items.withIndex().associate { it.value.path to it.index } }
            val itemBounds = remember(items) { mutableStateMapOf<String, Rect>() }
            val itemOrigins = remember(items) { mutableStateMapOf<String, Offset>() }

            fun updateDragTarget(pointerRoot: Offset) {
                val hit = itemBounds.entries.firstOrNull { it.value.contains(pointerRoot) }
                if (hit == null) {
                    hoveredFolderPath = null
                    reorderInsertIndex = null
                    reorderLineY = null
                    return
                }
                val targetPath = hit.key
                val rect = hit.value
                val targetIdx = itemIndexByPath[targetPath] ?: return
                val targetItem = items.getOrNull(targetIdx) ?: return
                val relY = if (rect.height > 0f) (pointerRoot.y - rect.top) / rect.height else 0.5f

                if (targetItem.isDirectory && targetPath !in selectedPaths && onDropToFolder != null) {
                    val viewSpec = FileViewSpecs.forMode(viewMode)
                    val canReorderEdge = onReorderItems != null && !viewSpec.isGrid
                    if (canReorderEdge && relY < 0.15f) {
                        hoveredFolderPath = null
                        reorderInsertIndex = targetIdx
                        reorderLineY = rect.top - paneOrigin.y
                    } else if (canReorderEdge && relY > 0.85f) {
                        hoveredFolderPath = null
                        reorderInsertIndex = targetIdx + 1
                        reorderLineY = rect.bottom - paneOrigin.y
                    } else {
                        hoveredFolderPath = targetPath
                        reorderInsertIndex = null
                        reorderLineY = null
                    }
                } else if (onReorderItems != null && !FileViewSpecs.forMode(viewMode).isGrid) {
                    hoveredFolderPath = null
                    if (relY < 0.50f) {
                        reorderInsertIndex = targetIdx
                        reorderLineY = rect.top - paneOrigin.y
                    } else {
                        reorderInsertIndex = targetIdx + 1
                        reorderLineY = rect.bottom - paneOrigin.y
                    }
                } else {
                    hoveredFolderPath = null
                    reorderInsertIndex = null
                    reorderLineY = null
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned {
                        paneOrigin = it.boundsInRoot().topLeft
                        paneWidthPx = it.size.width.toFloat()
                    }
            ) {
                val buildPositionModifier: (FileItem) -> Modifier = { item ->
                    Modifier.onGloballyPositioned { coords ->
                        val bounds = coords.boundsInRoot()
                        itemOrigins[item.path] = bounds.topLeft
                        itemBounds[item.path] = bounds
                    }
                }
                val latestDropToFolder by rememberUpdatedState(onDropToFolder)
                val latestReorderItems by rememberUpdatedState(onReorderItems)
                val buildDragModifier: (FileItem) -> Modifier = { item ->
                    if (item.path in selectedPaths && (onDropToFolder != null || onReorderItems != null)) {
                        Modifier.pointerInput(item.path) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val holdTimeoutMs = 180L
                                val startTime = System.currentTimeMillis()
                                var triggered = false
                                var cancelled = false
                                while (!triggered && !cancelled) {
                                    val remaining = holdTimeoutMs - (System.currentTimeMillis() - startTime)
                                    if (remaining <= 0L) {
                                        triggered = true
                                        break
                                    }
                                    val event = withTimeoutOrNull(remaining) { awaitPointerEvent() }
                                    if (event == null) {
                                        triggered = true
                                        break
                                    }
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        cancelled = true
                                        break
                                    }
                                    val dist = (change.position - down.position).getDistance()
                                    if (dist > viewConfiguration.touchSlop) {
                                        // User is scrolling immediately; let LazyColumn handle it
                                        cancelled = true
                                        break
                                    }
                                }
                                if (triggered) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    dragActive = true
                                    dragPointerRoot = (itemOrigins[item.path] ?: Offset.Zero) + down.position
                                    updateDragTarget(dragPointerRoot)
                                    val completed = drag(down.id) { change ->
                                        val delta = change.positionChange()
                                        change.consume()
                                        dragPointerRoot += delta
                                        updateDragTarget(dragPointerRoot)
                                    }
                                    val folderTarget = hoveredFolderPath
                                    val insertIdx = reorderInsertIndex
                                    dragActive = false
                                    hoveredFolderPath = null
                                    reorderInsertIndex = null
                                    reorderLineY = null
                                    if (completed) {
                                        when {
                                            folderTarget != null -> latestDropToFolder?.invoke(folderTarget)
                                            insertIdx != null -> latestReorderItems?.invoke(insertIdx)
                                        }
                                    }
                                }
                            }
                        }
                    } else Modifier
                }

                val activeViewSpec = FileViewSpecs.forMode(viewMode)
                if (activeViewSpec.isGrid) {
                    val scrollContext = LocalContext.current
                    val initialGridScroll = remember(panePath) { ScrollMemory.getListScroll(scrollContext, panePath) }
                    val gridState = rememberLazyGridState(
                        initialFirstVisibleItemIndex = initialGridScroll.index.coerceAtMost((items.size - 1).coerceAtLeast(0)),
                        initialFirstVisibleItemScrollOffset = initialGridScroll.offset
                    )
                    DisposableEffect(panePath, gridState) {
                        onDispose {
                            ScrollMemory.saveListScroll(
                                scrollContext,
                                panePath,
                                gridState.firstVisibleItemIndex,
                                gridState.firstVisibleItemScrollOffset
                            )
                        }
                    }
                    LaunchedEffect(panePath, gridState) {
                        snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
                            .distinctUntilChanged()
                            .collectLatest { (idx, off) ->
                                kotlinx.coroutines.delay(100L)
                                ScrollMemory.saveListScroll(scrollContext, panePath, idx, off)
                            }
                    }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = activeViewSpec.gridMinSizeDp.dp),
                        contentPadding = PaddingValues(VmDimens.space3),
                        horizontalArrangement = Arrangement.spacedBy(VmDimens.space2),
                        verticalArrangement = Arrangement.spacedBy(VmDimens.space2),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(items, key = { it.path }) { item ->
                            DisposableEffect(item.path) {
                                onDispose {
                                    itemBounds.remove(item.path)
                                    itemOrigins.remove(item.path)
                                }
                            }
                            val itemColor = folderColors[item.path]?.let { FolderColorOption.parseHex(it) }?.let { Color(it) }
                            FileGridTile(
                                item = item,
                                selected = item.path in selectedPaths,
                                isLastVisited = item.path == lastVisitedPath,
                                isPinned = item.path in pinnedPaths,
                                customFolderColor = itemColor,
                                statusTags = statusTags[item.path].orEmpty(),
                                isCut = item.path in cutPaths,
                                onClick = { onItemClick(item) },
                                onLongClick = { onItemLongClick(item) },
                                modifier = buildPositionModifier(item),
                                dragModifier = buildDragModifier(item),
                                dropTargetHighlighted = dragActive && hoveredFolderPath == item.path,
                                viewMode = viewMode
                            )
                        }
                    }
                    val showGridTopBtn by remember { derivedStateOf { gridState.firstVisibleItemIndex >= 12 } }
                    val gridScope = rememberCoroutineScope()
                    AnimatedVisibility(
                        visible = showGridTopBtn,
                        enter = fadeIn() + scaleIn(initialScale = 0.85f),
                        exit = fadeOut() + scaleOut(targetScale = 0.85f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = VmGlass.surfaceColor(colors),
                            border = VmGlass.borderStroke(colors),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { gridScope.launch { gridState.animateScrollToItem(0) } }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowUp,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                } else {
                    val itemsByPath = remember(items) { items.associateBy { it.path } }
                    val activeGroups = remember(virtualGroups, itemsByPath) {
                        virtualGroups.mapNotNull { g ->
                            val members = g.itemPaths.mapNotNull { itemsByPath[it] }
                            if (members.isEmpty()) null else g to members
                        }
                    }
                    val groupedPathSet = remember(activeGroups) {
                        activeGroups.flatMap { (_, members) -> members.map { it.path } }.toSet()
                    }
                    val ungroupedItems = remember(items, groupedPathSet) {
                        if (groupedPathSet.isEmpty()) items else items.filterNot { it.path in groupedPathSet }
                    }

                    val scrollContext = LocalContext.current
                    val initialListScroll = remember(panePath) { ScrollMemory.getListScroll(scrollContext, panePath) }
                    val listState = rememberLazyListState(
                        initialFirstVisibleItemIndex = initialListScroll.index.coerceAtMost((items.size - 1).coerceAtLeast(0)),
                        initialFirstVisibleItemScrollOffset = initialListScroll.offset
                    )
                    DisposableEffect(panePath, listState) {
                        onDispose {
                            ScrollMemory.saveListScroll(
                                scrollContext,
                                panePath,
                                listState.firstVisibleItemIndex,
                                listState.firstVisibleItemScrollOffset
                            )
                        }
                    }
                    LaunchedEffect(panePath, listState) {
                        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
                            .distinctUntilChanged()
                            .collectLatest { (idx, off) ->
                                kotlinx.coroutines.delay(100L)
                                ScrollMemory.saveListScroll(scrollContext, panePath, idx, off)
                            }
                    }
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = VmDimens.space3, vertical = VmDimens.space2),
                        verticalArrangement = Arrangement.spacedBy(VmDimens.space1),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        activeGroups.forEach { (group, members) ->
                            item(key = "vg_${group.id}") {
                                VirtualGroupRow(
                                    group = group,
                                    memberCount = members.size,
                                    onToggleExpand = { onToggleGroupExpand(group.id) },
                                    onRename = { onRenameGroup(group) },
                                    onColor = { onColorGroup(group) },
                                    onUngroup = { onUngroup(group.id) },
                                    onDelete = { onDeleteGroup(group) }
                                )
                            }
                            if (group.isExpanded) {
                                items(members, key = { "vg_${group.id}_${it.path}" }) { member ->
                                    val itemColor = folderColors[member.path]?.let { FolderColorOption.parseHex(it) }?.let { Color(it) }
                                    Box(modifier = Modifier.padding(start = 18.dp)) {
                                        FileListRow(
                                            item = member,
                                            selected = member.path in selectedPaths,
                                            isLastVisited = member.path == lastVisitedPath,
                                            isPinned = member.path in pinnedPaths,
                                            customFolderColor = itemColor,
                                            statusTags = statusTags[member.path].orEmpty(),
                                            isCut = member.path in cutPaths,
                                            compact = viewMode == ViewMode.COMPACT,
                                viewMode = viewMode,
                                            viewMode = viewMode,
                                            onClick = { onItemClick(member) },
                                            onLongClick = { onItemLongClick(member) }
                                        )
                                    }
                                }
                            }
                        }
                        items(ungroupedItems, key = { it.path }) { item ->
                            DisposableEffect(item.path) {
                                onDispose {
                                    itemBounds.remove(item.path)
                                    itemOrigins.remove(item.path)
                                }
                            }
                            val itemColor = folderColors[item.path]?.let { FolderColorOption.parseHex(it) }?.let { Color(it) }
                            FileListRow(
                                item = item,
                                selected = item.path in selectedPaths,
                                isLastVisited = item.path == lastVisitedPath,
                                isPinned = item.path in pinnedPaths,
                                customFolderColor = itemColor,
                                statusTags = statusTags[item.path].orEmpty(),
                                isCut = item.path in cutPaths,
                                showParentHint = panePath.startsWith("vm://"),
                                compact = viewMode == ViewMode.COMPACT,
                                onClick = { onItemClick(item) },
                                onLongClick = { onItemLongClick(item) },
                                modifier = buildPositionModifier(item),
                                dragModifier = buildDragModifier(item),
                                dropTargetHighlighted = dragActive && hoveredFolderPath == item.path
                            )
                        }
                    }
                    val showListTopBtn by remember { derivedStateOf { listState.firstVisibleItemIndex >= 10 } }
                    val listScope = rememberCoroutineScope()
                    AnimatedVisibility(
                        visible = showListTopBtn,
                        enter = fadeIn() + scaleIn(initialScale = 0.85f),
                        exit = fadeOut() + scaleOut(targetScale = 0.85f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = VmGlass.surfaceColor(colors),
                            border = VmGlass.borderStroke(colors),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { listScope.launch { listState.animateScrollToItem(0) } }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowUp,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                val lineY = reorderLineY
                if (dragActive && lineY != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val pad = 16.dp.toPx()
                        val y = lineY.coerceIn(4f, size.height - 4f)
                        drawLine(
                            color = colors.warning,
                            start = Offset(pad, y),
                            end = Offset(size.width - pad, y),
                            strokeWidth = 2.5.dp.toPx()
                        )
                        drawCircle(color = colors.warning, radius = 4.dp.toPx(), center = Offset(pad, y))
                        drawCircle(color = colors.warning, radius = 4.dp.toPx(), center = Offset(size.width - pad, y))
                    }
                }

                if (dragActive) {
                    val localPos = dragPointerRoot - paneOrigin
                    val isReorderMode = reorderInsertIndex != null
                    val badgeColor = if (isReorderMode) colors.warning else colors.primary
                    Surface(
                        shape = CircleShape,
                        color = badgeColor.copy(alpha = 0.22f),
                        modifier = Modifier.offset {
                            val rightSideX = localPos.x + 36.dp.toPx()
                            val leftSideX = localPos.x - 72.dp.toPx()
                            val badgeX = if (paneWidthPx > 0f && rightSideX + 44.dp.toPx() > paneWidthPx) {
                                leftSideX.roundToInt().coerceAtLeast(8)
                            } else {
                                rightSideX.roundToInt().coerceAtLeast(8)
                            }
                            IntOffset(
                                x = badgeX,
                                y = (localPos.y - 44.dp.toPx()).roundToInt().coerceAtLeast(8)
                            )
                        }
                    ) {
                        Text(
                            text = "${selectedPaths.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun TrashPaneContent(
    trashItems: List<TrashItem>,
    selectedIds: Set<String>,
    onToggleSelect: (String) -> Unit,
    onRestore: (TrashItem) -> Unit,
    onDeleteForever: (TrashItem) -> Unit,
    onRestoreSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onRestoreAll: () -> Unit,
    onEmptyTrash: () -> Unit
) {
    val colors = LocalVmColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        if (trashItems.isNotEmpty()) {
            Surface(color = colors.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VmDimens.space3, vertical = VmDimens.space2),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val hasSelection = selectedIds.isNotEmpty()
                    Surface(
                        shape = CircleShape,
                        color = colors.primary.copy(alpha = 0.14f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { if (hasSelection) onRestoreSelected() else onRestoreAll() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = VmDimens.space3, vertical = VmDimens.space1 + 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(VmDimens.space1)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestoreFromTrash,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            VmAutoFitText(
                                text = if (hasSelection) {
                                    stringResource(R.string.trash_restore_count, selectedIds.size)
                                } else {
                                    stringResource(R.string.trash_restore_all)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.primary
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = colors.error.copy(alpha = 0.12f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { if (hasSelection) onDeleteSelected() else onEmptyTrash() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = VmDimens.space3, vertical = VmDimens.space1 + 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(VmDimens.space1)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = colors.error,
                                modifier = Modifier.size(16.dp)
                            )
                            VmAutoFitText(
                                text = if (hasSelection) {
                                    stringResource(R.string.trash_delete_count, selectedIds.size)
                                } else {
                                    stringResource(R.string.trash_empty_action)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.error
                            )
                        }
                    }
                }
            }
        }

        if (trashItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(message = stringResource(R.string.trash_empty_state))
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(VmDimens.space3),
                verticalArrangement = Arrangement.spacedBy(VmDimens.space2),
                modifier = Modifier.fillMaxSize()
            ) {
                items(trashItems, key = { it.id }) { item ->
                    val isSelected = item.id in selectedIds
                    var menuExpanded by remember { mutableStateOf(false) }
                    Surface(
                        shape = VmShapes.medium,
                        color = if (isSelected) colors.primary.copy(alpha = 0.14f) else colors.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(VmShapes.medium)
                            .combinedClickable(
                                onClick = {
                                    if (selectedIds.isNotEmpty()) onToggleSelect(item.id)
                                    else menuExpanded = true
                                },
                                onLongClick = { onToggleSelect(item.id) }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = VmDimens.space3, vertical = VmDimens.space2 + 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
                        ) {
                            if (item.isDirectory) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(VmShapes.medium)
                                        .background(colors.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Folder,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else {
                                FileTypeIconBadge(
                                    fileName = item.originalName,
                                    extension = item.originalName.substringAfterLast('.', ""),
                                    category = FileCategory.OTHER,
                                    size = 36.dp
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.originalName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${FileFormatters.formatBytes(item.sizeBytes)} • ${FileFormatters.formatDate(item.deletedAtMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            if (selectedIds.isEmpty()) {
                                Box {
                                    IconButton(onClick = { menuExpanded = true }) {
                                        Icon(
                                            Icons.Outlined.MoreVert,
                                            contentDescription = null,
                                            tint = colors.textSecondary
                                        )
                                    }
                                    VmDropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false }
                                    ) {
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.trash_restore_action),
                                            icon = Icons.Outlined.RestoreFromTrash,
                                            tint = colors.primary,
                                            onClick = {
                                                menuExpanded = false
                                                onRestore(item)
                                            }
                                        )
                                        VmDropdownMenuItem(
                                            text = stringResource(R.string.dialog_delete_permanently),
                                            icon = Icons.Outlined.DeleteForever,
                                            isDestructive = true,
                                            onClick = {
                                                menuExpanded = false
                                                onDeleteForever(item)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BreadcrumbBar(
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

@Composable
private fun TwoLineMenuIcon(tint: androidx.compose.ui.graphics.Color) {
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .width(20.dp)
                .height(2.dp)
                .background(tint, shape = VmShapes.small)
        )
        Box(
            modifier = Modifier
                .width(14.dp)
                .height(2.dp)
                .background(tint, shape = VmShapes.small)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultPaneContent(
    vaultItems: List<VaultItem>,
    selectedIds: Set<String>,
    onToggleSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onItemClick: (VaultItem) -> Unit,
    onRestoreItems: (List<VaultItem>) -> Unit,
    onDeleteItems: (List<VaultItem>) -> Unit,
    onBackupVault: () -> Unit,
    onImportVaultBackup: () -> Unit,
    onLockVault: () -> Unit
) {
    val colors = LocalVmColors.current
    val selectedList = remember(vaultItems, selectedIds) {
        vaultItems.filter { it.id in selectedIds }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = colors.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VmDimens.space4, vertical = VmDimens.space2),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.vault_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.vault_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = onLockVault) {
                        Icon(
                            Icons.Outlined.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.vault_lock_now))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (vaultItems.isNotEmpty()) {
                        FilledTonalButton(onClick = onBackupVault) {
                            Text(stringResource(R.string.vault_backup_action))
                        }
                    }
                    FilledTonalButton(onClick = onImportVaultBackup) {
                        Text(stringResource(R.string.vault_import_action))
                    }
                }
            }
        }

        if (selectedIds.isNotEmpty()) {
            Surface(color = colors.primary.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VmDimens.space2, vertical = VmDimens.space1),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClearSelection) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.explorer_clear_selection))
                    }
                    Text(
                        text = stringResource(R.string.explorer_selected_count, selectedIds.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onSelectAll) {
                        Icon(Icons.Outlined.SelectAll, contentDescription = stringResource(R.string.explorer_select_all))
                    }
                    IconButton(onClick = { onRestoreItems(selectedList) }) {
                        Icon(
                            Icons.Outlined.Visibility,
                            contentDescription = stringResource(R.string.explorer_action_show),
                            tint = colors.primary
                        )
                    }
                    IconButton(onClick = { onDeleteItems(selectedList) }) {
                        Icon(
                            Icons.Outlined.DeleteForever,
                            contentDescription = stringResource(R.string.trash_delete_forever),
                            tint = colors.error
                        )
                    }
                }
            }
        }

        if (vaultItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(message = stringResource(R.string.vault_empty))
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(VmDimens.space3),
                verticalArrangement = Arrangement.spacedBy(VmDimens.space2),
                modifier = Modifier.fillMaxSize()
            ) {
                items(vaultItems, key = { it.id }) { item ->
                    val isSelected = item.id in selectedIds
                    Surface(
                        shape = VmShapes.medium,
                        color = if (isSelected) colors.primary.copy(alpha = 0.12f) else colors.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onItemClick(item) },
                                onLongClick = { onToggleSelect(item.id) }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(VmDimens.space3),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
                        ) {
                            if (item.isDirectory) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(VmShapes.medium)
                                        .background(colors.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Folder,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            } else {
                                FileTypeIconBadge(
                                    fileName = item.originalName,
                                    extension = item.originalName.substringAfterLast('.', ""),
                                    category = FileCategory.OTHER,
                                    size = 36.dp
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.originalName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${FileFormatters.formatBytes(item.sizeBytes)} • ${FileFormatters.formatDate(item.hiddenAtMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onRestoreItems(listOf(item)) }) {
                                Icon(
                                    Icons.Outlined.Visibility,
                                    contentDescription = stringResource(R.string.explorer_action_show),
                                    tint = colors.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorFilterBar(
    usedColorIds: Set<String>,
    selectedColorFilters: Set<String>,
    typeFilter: ColorItemTypeFilter,
    onToggleColor: (String) -> Unit,
    onSelectType: (ColorItemTypeFilter) -> Unit
) {
    val colors = LocalVmColors.current
    val presetPairs = FolderColorOption.entries.filter { it.id in usedColorIds }.map { it.id to it.hex }
    val customPairs = usedColorIds.filter { it.startsWith("#") }.mapNotNull { id ->
        FolderColorOption.parseHex(id)?.let { hex -> id to hex }
    }
    val activeColorPairs = presetPairs + customPairs
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = VmDimens.space3, vertical = VmDimens.space1),
            horizontalArrangement = Arrangement.spacedBy(VmDimens.space2),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(
                listOf(
                    ColorItemTypeFilter.ALL to R.string.color_filter_all,
                    ColorItemTypeFilter.FOLDERS to R.string.color_filter_folders,
                    ColorItemTypeFilter.FILES to R.string.color_filter_files
                )
            ) { (filterOpt, labelRes) ->
                val isSelected = typeFilter == filterOpt
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onSelectType(filterOpt) }
                ) {
                    VmAutoFitText(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) colors.primary else colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            items(activeColorPairs, key = { it.first }) { (colorId, hex) ->
                val isSelected = colorId in selectedColorFilters
                val swatch = Color(hex)
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) colors.textPrimary else swatch.copy(alpha = 0.5f),
                            shape = CircleShape
                        )
                        .clickable { onToggleColor(colorId) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = colors.outline)
    }
}

@Composable
private fun VirtualGroupRow(
    group: VirtualGroup,
    memberCount: Int,
    onToggleExpand: () -> Unit,
    onRename: () -> Unit,
    onColor: () -> Unit,
    onUngroup: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalVmColors.current
    var menuExpanded by remember { mutableStateOf(false) }
    val customColor = group.colorId?.let { FolderColorOption.parseHex(it) }?.let { Color(it) }
    val tintColor = customColor ?: colors.primary
    val rowBg = customColor?.copy(alpha = 0.14f) ?: colors.surfaceVariant.copy(alpha = 0.55f)

    Surface(
        shape = VmShapes.medium,
        color = rowBg,
        modifier = Modifier
            .fillMaxWidth()
            .clip(VmShapes.medium)
            .clickable(onClick = onToggleExpand)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VmDimens.space3, vertical = VmDimens.space2 + 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(VmShapes.medium)
                    .background(tintColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderCopy,
                    contentDescription = null,
                    tint = tintColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.folder_items_count, FileFormatters.formatIndianCount(memberCount)),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
            Icon(
                imageVector = if (group.isExpanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textSecondary
            )
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = null, tint = colors.textSecondary)
                }
                VmDropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    VmDropdownMenuItem(
                        text = stringResource(R.string.group_rename_action),
                        icon = Icons.Outlined.DriveFileRenameOutline,
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    VmDropdownMenuItem(
                        text = stringResource(R.string.explorer_action_color),
                        icon = Icons.Outlined.Palette,
                        tint = tintColor,
                        onClick = {
                            menuExpanded = false
                            onColor()
                        }
                    )
                    VmDropdownMenuItem(
                        text = stringResource(R.string.group_ungroup_action),
                        icon = Icons.Outlined.FolderCopy,
                        tint = colors.primary,
                        onClick = {
                            menuExpanded = false
                            onUngroup()
                        }
                    )
                    VmDropdownMenuItem(
                        text = stringResource(R.string.group_delete_action),
                        icon = Icons.Outlined.Delete,
                        isDestructive = true,
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchFilterBar(
    filter: SearchFilter,
    onToggleCategory: (FileCategory) -> Unit,
    onSelectSize: (SearchSizeFilter) -> Unit,
    onSelectDate: (SearchDateFilter) -> Unit,
    onToggleContent: () -> Unit,
    onClearFilters: () -> Unit
) {
    val colors = LocalVmColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = VmDimens.space3, vertical = VmDimens.space1),
            horizontalArrangement = Arrangement.spacedBy(VmDimens.space2),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (filter.isActive) {
                item {
                    SearchFilterPill(
                        label = stringResource(R.string.search_filter_clear),
                        selected = true,
                        isError = true,
                        onClick = onClearFilters
                    )
                }
            }
            item {
                SearchFilterPill(
                    label = stringResource(R.string.search_filter_content),
                    selected = filter.searchInContent,
                    onClick = onToggleContent
                )
            }
            items(
                listOf(
                    FileCategory.IMAGE to R.string.cat_images,
                    FileCategory.VIDEO to R.string.cat_videos,
                    FileCategory.AUDIO to R.string.cat_audio,
                    FileCategory.DOCUMENT to R.string.cat_documents,
                    FileCategory.APK to R.string.cat_apks,
                    FileCategory.ARCHIVE to R.string.cat_archives
                )
            ) { (cat, labelRes) ->
                SearchFilterPill(
                    label = stringResource(labelRes),
                    selected = cat in filter.categories,
                    onClick = { onToggleCategory(cat) }
                )
            }
            items(
                listOf(
                    SearchSizeFilter.SMALL to R.string.search_size_small,
                    SearchSizeFilter.MEDIUM to R.string.search_size_medium,
                    SearchSizeFilter.LARGE to R.string.search_size_large
                )
            ) { (sz, labelRes) ->
                SearchFilterPill(
                    label = stringResource(labelRes),
                    selected = filter.sizeFilter == sz,
                    onClick = { onSelectSize(sz) }
                )
            }
            items(
                listOf(
                    SearchDateFilter.TODAY to R.string.search_date_today,
                    SearchDateFilter.WEEK to R.string.search_date_week,
                    SearchDateFilter.MONTH to R.string.search_date_month
                )
            ) { (dt, labelRes) ->
                SearchFilterPill(
                    label = stringResource(labelRes),
                    selected = filter.dateFilter == dt,
                    onClick = { onSelectDate(dt) }
                )
            }
        }
        HorizontalDivider(color = colors.outline.copy(alpha = 0.45f))
    }
}

@Composable
private fun SearchFilterPill(
    label: String,
    selected: Boolean,
    isError: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalVmColors.current
    val bg = when {
        selected && isError -> colors.error.copy(alpha = 0.14f)
        selected -> colors.primary.copy(alpha = 0.16f)
        else -> colors.surfaceVariant.copy(alpha = 0.72f)
    }
    val fg = when {
        selected && isError -> colors.error
        selected -> colors.primary
        else -> colors.textSecondary
    }
    Surface(
        shape = CircleShape,
        color = bg,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        VmAutoFitText(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}


private fun copyPathToClipboard(context: Context, label: String, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
}

private fun readTextFromClipboard(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    return cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
}

private fun sharePathText(context: Context, text: String, chooserTitle: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}

private fun formatReadablePath(path: String, roots: List<StorageRoot>): String {
    val matched = roots.firstOrNull { path.startsWith(it.path) } ?: return path
    val rel = path.removePrefix(matched.path).trimStart('/')
    return if (rel.isEmpty()) matched.name else "${matched.name}/$rel"
}

@Composable
private fun JumpToPathDialog(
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

private data class FolderStatsSnapshot(
    val folderCount: Int,
    val fileCount: Int,
    val totalBytes: Long
)

@Composable
private fun FolderPropertiesDialog(
    currentPath: String,
    storageRoots: List<StorageRoot>,
    onCopy: (label: String, value: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalVmColors.current
    val parsedZip = remember(currentPath) { ZipEngine.parseVirtualPath(currentPath) }
    var stats by remember(currentPath) { mutableStateOf<FolderStatsSnapshot?>(null) }

    LaunchedEffect(currentPath) {
        stats = withContext(Dispatchers.IO) {
            if (parsedZip != null) {
                val zFile = File(parsedZip.first)
                FolderStatsSnapshot(0, 1, zFile.length())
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
                FolderStatsSnapshot(folders, files, bytes)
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
private fun PropsRow(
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
                modifier = Modifier.size(32.dp)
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
