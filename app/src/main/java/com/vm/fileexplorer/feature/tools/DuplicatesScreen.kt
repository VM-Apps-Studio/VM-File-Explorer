package com.vm.fileexplorer.feature.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.common.UiState
import com.vm.fileexplorer.core.ui.components.EmptyStateView
import com.vm.fileexplorer.core.ui.components.ErrorStateView
import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.core.ui.components.FileTypeIconBadge
import com.vm.fileexplorer.core.ui.components.LoadingStateView
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmShapes
import com.vm.fileexplorer.data.filesystem.DuplicateGroup
import com.vm.fileexplorer.data.filesystem.FileItem
import kotlinx.coroutines.launch
import com.vm.fileexplorer.core.ui.theme.VmGlass
import androidx.compose.foundation.shape.RoundedCornerShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicatesScreen(
    viewModel: DuplicatesViewModel,
    onOpenFile: (FileItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showConfirmTrash by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.duplicates_title), style = MaterialTheme.typography.titleMedium) },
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
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.scan(pullRefresh = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val s = state.scanState) {
                UiState.Loading -> LoadingStateView(message = stringResource(R.string.duplicates_scanning))
                UiState.Empty -> EmptyStateView(
                    message = stringResource(R.string.duplicates_none),
                    icon = Icons.Outlined.FileCopy
                )
                is UiState.Error -> ErrorStateView(
                    message = s.detail ?: stringResource(R.string.state_error_generic),
                    onRetry = { viewModel.scan(pullRefresh = false) }
                )
                is UiState.Success -> {
                    val groups = s.data
                    val totalReclaimable = groups.sumOf { it.reclaimableBytes }
                    Column(modifier = Modifier.fillMaxSize()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = VmDimens.space3, vertical = VmDimens.space2),
                            shape = VmShapes.medium,
                            color = colors.surface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(VmDimens.space3),
                                verticalArrangement = Arrangement.spacedBy(VmDimens.space2)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.duplicates_summary,
                                        groups.size,
                                        FileFormatters.formatBytes(totalReclaimable)
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
                                ) {
                                    val hasSelection = state.selectedPaths.isNotEmpty()
                                    FilledTonalButton(
                                        onClick = {
                                            if (hasSelection) viewModel.clearSelection()
                                            else viewModel.selectAllCopiesKeepFirst()
                                        },
                                        contentPadding = PaddingValues(horizontal = VmDimens.space2),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = stringResource(
                                                if (hasSelection) R.string.duplicates_deselect_all
                                                else R.string.duplicates_select_copies
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = { showConfirmTrash = true },
                                        enabled = state.selectedPaths.isNotEmpty(),
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.error),
                                        contentPadding = PaddingValues(horizontal = VmDimens.space2),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.duplicates_delete_selected, state.selectedPaths.size),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .navigationBarsPadding(),
                            contentPadding = PaddingValues(
                                start = VmDimens.space3,
                                end = VmDimens.space3,
                                top = VmDimens.space1,
                                bottom = VmDimens.space6
                            ),
                            verticalArrangement = Arrangement.spacedBy(VmDimens.space3)
                        ) {
                            items(groups, key = { it.hash + it.sizeBytes }) { group ->
                                DuplicateGroupCard(
                                    group = group,
                                    selectedPaths = state.selectedPaths,
                                    onToggleSelect = viewModel::toggleSelect,
                                    onOpenFile = onOpenFile
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (showConfirmTrash) {
        AlertDialog(
            onDismissRequest = { showConfirmTrash = false },
        containerColor = VmGlass.surfaceColor(LocalVmColors.current),
        shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.duplicates_confirm_title)) },
            text = { Text(stringResource(R.string.duplicates_confirm_msg, state.selectedPaths.size)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmTrash = false
                        viewModel.trashSelected(
                            onDone = { count ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.trash_moved_msg, count)
                                    )
                                }
                            },
                            onError = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }
                ) {
                    Text(stringResource(R.string.dialog_delete_confirm), color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmTrash = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun DuplicateGroupCard(
    group: DuplicateGroup,
    selectedPaths: Set<String>,
    onToggleSelect: (String) -> Unit,
    onOpenFile: (FileItem) -> Unit
) {
    val colors = LocalVmColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = VmShapes.medium,
        color = colors.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(
                    R.string.duplicates_group_header,
                    group.files.size,
                    FileFormatters.formatBytes(group.sizeBytes)
                ),
                style = MaterialTheme.typography.labelLarge,
                color = colors.primary,
                modifier = Modifier.padding(horizontal = VmDimens.space3, vertical = VmDimens.space2 + 2.dp)
            )
            HorizontalDivider(
                thickness = 0.5.dp,
                color = colors.outline.copy(alpha = 0.35f)
            )
            group.files.forEachIndexed { index, file ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenFile(file) }
                        .padding(horizontal = VmDimens.space2, vertical = VmDimens.space2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isChecked = file.path in selectedPaths
                    Box(
                        modifier = Modifier
                            .padding(horizontal = VmDimens.space2)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isChecked) colors.primary else colors.surfaceVariant)
                            .clickable { onToggleSelect(file.path) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isChecked) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = colors.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    FileTypeIconBadge(
                        fileName = file.name,
                        extension = file.extension,
                        category = file.category,
                        size = 36.dp
                    )
                    Spacer(modifier = Modifier.width(VmDimens.space2))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = file.path,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (index < group.files.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 60.dp, end = VmDimens.space3),
                        thickness = 0.5.dp,
                        color = colors.outline.copy(alpha = 0.3f)
                    )
                }
            }
        }
    }
}
