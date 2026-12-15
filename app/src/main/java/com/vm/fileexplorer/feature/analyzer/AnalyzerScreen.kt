package com.vm.fileexplorer.feature.analyzer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.common.UiState
import com.vm.fileexplorer.core.ui.components.EmptyStateView
import com.vm.fileexplorer.core.ui.components.ErrorStateView
import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.core.ui.components.FileListRow
import com.vm.fileexplorer.core.ui.components.LoadingStateView
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmShapes
import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.FileItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyzerScreen(
    viewModel: AnalyzerViewModel,
    onOpenFile: (FileItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val colors = LocalVmColors.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.analyzer_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                },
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
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.analyze(pullRefresh = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val s = state) {
                UiState.Loading -> LoadingStateView()
                UiState.Empty -> EmptyStateView()
                is UiState.Error -> ErrorStateView(
                    message = s.detail ?: stringResource(R.string.state_error_generic),
                    onRetry = { viewModel.analyze() }
                )
                is UiState.Success -> {
                    val data = s.data
                    val usedFraction = if (data.totalBytes > 0L) {
                        (data.usedBytes.toFloat() / data.totalBytes).coerceIn(0f, 1f)
                    } else 0f

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = VmDimens.screenHorizontal, vertical = VmDimens.space4),
                        verticalArrangement = Arrangement.spacedBy(VmDimens.space4),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        item {
                            Card(
                                modifier = Modifier
                                    .widthIn(max = VmDimens.maxContentWidth)
                                    .fillMaxWidth(),
                                shape = VmShapes.medium,
                                colors = CardDefaults.cardColors(containerColor = colors.surface),
                                border = BorderStroke(VmDimens.borderWidth, colors.outline)
                            ) {
                                Column(modifier = Modifier.padding(VmDimens.cardPadding)) {
                                    Text(
                                        text = stringResource(R.string.analyzer_overview_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(VmDimens.space3))
                                    LinearProgressIndicator(
                                        progress = { usedFraction },
                                        modifier = Modifier.fillMaxWidth(),
                                        color = colors.primary
                                    )
                                    Spacer(modifier = Modifier.height(VmDimens.space2))
                                    Text(
                                        text = stringResource(
                                            R.string.analyzer_used_of,
                                            FileFormatters.formatBytes(data.usedBytes),
                                            FileFormatters.formatBytes(data.totalBytes)
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }

                        item {
                            Text(
                                text = stringResource(R.string.analyzer_categories_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                modifier = Modifier
                                    .widthIn(max = VmDimens.maxContentWidth)
                                    .fillMaxWidth()
                            )
                        }

                        items(data.categories, key = { it.category.name }) { stat ->
                            val label = stringResource(categoryLabelRes(stat.category))
                            Card(
                                modifier = Modifier
                                    .widthIn(max = VmDimens.maxContentWidth)
                                    .fillMaxWidth(),
                                shape = VmShapes.medium,
                                colors = CardDefaults.cardColors(containerColor = colors.surface),
                                border = BorderStroke(VmDimens.borderWidth, colors.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(VmDimens.cardPadding),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
                                ) {
                                    Icon(
                                        imageVector = FileFormatters.iconForCategory(stat.category),
                                        contentDescription = null,
                                        tint = colors.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.folder_items_count,
                                                FileFormatters.formatIndianCount(stat.fileCount)
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                    Text(
                                        text = FileFormatters.formatBytes(stat.bytes),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }

                        item {
                            Text(
                                text = stringResource(R.string.analyzer_large_files_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                modifier = Modifier
                                    .widthIn(max = VmDimens.maxContentWidth)
                                    .fillMaxWidth()
                            )
                        }

                        if (data.largeFiles.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.analyzer_no_large_files),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    modifier = Modifier
                                        .widthIn(max = VmDimens.maxContentWidth)
                                        .fillMaxWidth()
                                )
                            }
                        } else {
                            items(data.largeFiles, key = { it.path }) { item ->
                                FileListRow(
                                    item = item,
                                    selected = false,
                                    onClick = { onOpenFile(item) },
                                    onLongClick = {},
                                    modifier = Modifier.widthIn(max = VmDimens.maxContentWidth)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun categoryLabelRes(category: FileCategory): Int = when (category) {
    FileCategory.IMAGE -> R.string.cat_images
    FileCategory.VIDEO -> R.string.cat_videos
    FileCategory.AUDIO -> R.string.cat_audio
    FileCategory.DOCUMENT -> R.string.cat_documents
    FileCategory.APK -> R.string.cat_apks
    FileCategory.ARCHIVE -> R.string.cat_archives
    FileCategory.CODE -> R.string.cat_code
    FileCategory.FOLDER, FileCategory.OTHER -> R.string.cat_other
}
