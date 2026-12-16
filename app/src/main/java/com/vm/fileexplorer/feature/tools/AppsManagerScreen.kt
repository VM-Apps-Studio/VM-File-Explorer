package com.vm.fileexplorer.feature.tools

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.UiState
import com.vm.fileexplorer.core.ui.components.EmptyStateView
import com.vm.fileexplorer.core.ui.components.ErrorStateView
import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.core.ui.components.LoadingStateView
import com.vm.fileexplorer.core.ui.components.VmSoftTextField
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmShapes
import com.vm.fileexplorer.data.filesystem.FileShareHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsManagerScreen(
    viewModel: AppsManagerViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val shareTitle = stringResource(R.string.explorer_action_share)

    var pendingUninstallApp by remember { mutableStateOf<InstalledAppItem?>(null) }
    val uninstallLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val target = pendingUninstallApp
        pendingUninstallApp = null
        if (target != null) {
            viewModel.onUninstallReturned(target) { appName ->
                scope.launch {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.apps_uninstalled_msg, appName)
                    )
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.apps_title), style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.background,
                    titleContentColor = colors.textPrimary,
                    navigationIconContentColor = colors.textPrimary,
                    actionIconContentColor = colors.textPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(
                selectedTabIndex = state.selectedTab.ordinal,
                containerColor = colors.background,
                contentColor = colors.primary,
                divider = {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colors.outline.copy(alpha = 0.4f)
                    )
                }
            ) {
                Tab(
                    selected = state.selectedTab == AppFilterTab.USER,
                    onClick = { viewModel.selectTab(AppFilterTab.USER) },
                    text = { Text(stringResource(R.string.apps_tab_user)) }
                )
                Tab(
                    selected = state.selectedTab == AppFilterTab.SYSTEM,
                    onClick = { viewModel.selectTab(AppFilterTab.SYSTEM) },
                    text = { Text(stringResource(R.string.apps_tab_system)) }
                )
            }

            VmSoftTextField(
                value = state.searchQuery,
                onValueChange = viewModel::updateSearch,
                placeholder = stringResource(R.string.apps_search_hint),
                leadingIcon = Icons.Outlined.Search,
                shape = VmShapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VmDimens.space3, vertical = VmDimens.space2)
            )

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.loadApps(pullRefresh = true) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (val s = state.appsState) {
                    UiState.Loading -> LoadingStateView()
                    UiState.Empty -> EmptyStateView(
                        message = stringResource(R.string.apps_empty),
                        icon = Icons.Outlined.Android
                    )
                    is UiState.Error -> ErrorStateView(
                        message = s.detail ?: stringResource(R.string.state_error_generic),
                        onRetry = { viewModel.loadApps(pullRefresh = false) }
                    )
                    is UiState.Success -> {
                        val filtered = state.filteredApps()
                        val totalBytes = remember(filtered) { filtered.sumOf { it.apkSizeBytes } }

                        Column(modifier = Modifier.fillMaxSize()) {
                            // Summary count + Sort chips bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = VmDimens.space4, vertical = VmDimens.space1),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.apps_summary_badge,
                                        filtered.size,
                                        FileFormatters.formatBytes(totalBytes)
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                                    val chipColors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.primary.copy(alpha = 0.14f),
                                        selectedLabelColor = colors.primary
                                    )
                                    FilterChip(
                                        selected = state.sortOption == AppSortOption.NAME,
                                        onClick = { viewModel.selectSort(AppSortOption.NAME) },
                                        label = {
                                            Text(
                                                text = stringResource(R.string.apps_sort_name),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = chipColors,
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = state.sortOption == AppSortOption.NAME,
                                            borderColor = colors.outline.copy(alpha = 0.4f),
                                            selectedBorderColor = colors.primary.copy(alpha = 0.45f)
                                        )
                                    )
                                    FilterChip(
                                        selected = state.sortOption == AppSortOption.SIZE_DESC,
                                        onClick = { viewModel.selectSort(AppSortOption.SIZE_DESC) },
                                        label = {
                                            Text(
                                                text = stringResource(R.string.apps_sort_size),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = chipColors,
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = state.sortOption == AppSortOption.SIZE_DESC,
                                            borderColor = colors.outline.copy(alpha = 0.4f),
                                            selectedBorderColor = colors.primary.copy(alpha = 0.45f)
                                        )
                                    )
                                }
                            }

                            if (filtered.isEmpty()) {
                                EmptyStateView(
                                    message = stringResource(R.string.apps_empty),
                                    icon = Icons.Outlined.Android
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .navigationBarsPadding(),
                                    contentPadding = PaddingValues(bottom = VmDimens.space6)
                                ) {
                                    itemsIndexed(filtered, key = { _, it -> it.packageName }) { index, app ->
                                        InstalledAppRow(
                                            app = app,
                                            onBackup = {
                                                viewModel.backupApk(app) { res ->
                                                    scope.launch {
                                                        val msg = when (res) {
                                                            is AppResult.Success -> context.getString(R.string.apps_backup_success, res.data.absolutePath)
                                                            is AppResult.Failure -> context.getString(R.string.apps_backup_failed)
                                                        }
                                                        snackbarHostState.showSnackbar(msg)
                                                    }
                                                }
                                            },
                                            onShare = {
                                                viewModel.copyApkToCacheForShare(app) { cached ->
                                                    if (cached != null) {
                                                        FileShareHelper.shareFiles(context, listOf(cached.absolutePath), shareTitle)
                                                    }
                                                }
                                            },
                                            onAppInfo = {
                                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                    data = Uri.parse("package:${app.packageName}")
                                                }
                                                context.startActivity(intent)
                                            },
                                            onUninstall = {
                                                pendingUninstallApp = app
                                                val intent = Intent(Intent.ACTION_DELETE).apply {
                                                    data = Uri.parse("package:${app.packageName}")
                                                    putExtra(Intent.EXTRA_RETURN_RESULT, true)
                                                }
                                                uninstallLauncher.launch(intent)
                                            }
                                        )
                                        if (index < filtered.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(start = 68.dp, end = 16.dp),
                                                thickness = 0.5.dp,
                                                color = colors.outline.copy(alpha = 0.35f)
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

    state.pendingLeftover?.let { leftover ->
        AlertDialog(
            onDismissRequest = viewModel::dismissLeftoverDialog,
            title = { Text(stringResource(R.string.apps_leftover_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.apps_leftover_body,
                        leftover.appName,
                        FileFormatters.formatBytes(leftover.totalBytes)
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.cleanPendingLeftovers { freed ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(
                                    R.string.apps_leftover_cleaned,
                                    FileFormatters.formatBytes(freed)
                                )
                            )
                        }
                    }
                }) {
                    Text(stringResource(R.string.apps_leftover_clean))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissLeftoverDialog) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun InstalledAppRow(
    app: InstalledAppItem,
    onBackup: () -> Unit,
    onShare: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit
) {
    val colors = LocalVmColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .clickable { menuExpanded = true }
            .padding(horizontal = VmDimens.space4, vertical = VmDimens.space2 + 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
    ) {
        Box(
            modifier = Modifier
                .size(VmDimens.space10)
                .clip(VmShapes.small)
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (app.icon != null) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.appName,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Outlined.Android, contentDescription = null, tint = colors.primary)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.appName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${app.versionName} • ${FileFormatters.formatBytes(app.apkSizeBytes)}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Outlined.MoreVert, contentDescription = null, tint = colors.textSecondary)
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.apps_backup_apk)) },
                    leadingIcon = { Icon(Icons.Outlined.Backup, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onBackup()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.explorer_action_share)) },
                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onShare()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.apps_info)) },
                    leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onAppInfo()
                    }
                )
                if (!app.isSystemApp) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.apps_uninstall)) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onUninstall()
                        }
                    )
                }
            }
        }
    }
}
