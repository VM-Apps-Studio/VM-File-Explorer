package com.vm.fileexplorer.feature.tools

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.UiState
import com.vm.fileexplorer.core.ui.components.EmptyStateView
import com.vm.fileexplorer.core.ui.components.ErrorStateView
import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.core.ui.components.LoadingStateView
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
                    containerColor = colors.surface,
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
                containerColor = colors.surface,
                contentColor = colors.primary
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

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::updateSearch,
                placeholder = { Text(stringResource(R.string.apps_search_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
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
                        if (filtered.isEmpty()) {
                            EmptyStateView(
                                message = stringResource(R.string.apps_empty),
                                icon = Icons.Outlined.Android
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = VmDimens.space3,
                                    end = VmDimens.space3,
                                    bottom = VmDimens.space6
                                ),
                                verticalArrangement = Arrangement.spacedBy(VmDimens.space2)
                            ) {
                                items(filtered, key = { it.packageName }) { app ->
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = VmShapes.medium,
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(VmDimens.borderWidth, colors.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VmDimens.space3, vertical = VmDimens.space2),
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
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${app.versionName} • ${FileFormatters.formatBytes(app.apkSizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = null)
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
}
