package com.vm.fileexplorer.feature.analyzer

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
                    containerColor = colors.background,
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
                    val usedPercent = (usedFraction * 100).toInt()

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(
                            start = VmDimens.screenHorizontal,
                            end = VmDimens.screenHorizontal,
                            top = VmDimens.space2,
                            bottom = VmDimens.space6
                        ),
                        verticalArrangement = Arrangement.spacedBy(VmDimens.space4),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        item {
                            Surface(
                                modifier = Modifier
                                    .widthIn(max = VmDimens.maxContentWidth)
                                    .fillMaxWidth(),
                                shape = VmShapes.medium,
                                color = colors.surface
                            ) {
                                Column(modifier = Modifier.padding(VmDimens.cardPadding)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.analyzer_overview_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "$usedPercent%",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.primary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(VmDimens.space3))
                                    LinearProgressIndicator(
                                        progress = { usedFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(CircleShape),
                                        color = colors.primary,
                                        trackColor = colors.surfaceVariant,
                                        strokeCap = StrokeCap.Round
                                    )
                                    Spacer(modifier = Modifier.height(VmDimens.space2))
                                    Text(
                                        text = stringResource(
                                            R.string.analyzer_used_of,
                                            FileFormatters.formatBytes(data.usedBytes),
                                            FileFormatters.formatBytes(data.totalBytes)
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }

                        item {
                            Text(
                                text = stringResource(R.string.analyzer_categories_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.primary,
                                modifier = Modifier
                                    .widthIn(max = VmDimens.maxContentWidth)
                                    .fillMaxWidth()
                                    .padding(start = VmDimens.space2)
                            )
                        }

                        item {
                            Surface(
                                modifier = Modifier
                                    .widthIn(max = VmDimens.maxContentWidth)
                                    .fillMaxWidth(),
                                shape = VmShapes.medium,
                                color = colors.surface
                            ) {
                                Column {
                                    data.categories.forEachIndexed { index, stat ->
                                        val label = stringResource(categoryLabelRes(stat.category))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = VmDimens.cardPadding, vertical = VmDimens.space3),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.primary.copy(alpha = 0.12f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = FileFormatters.iconForCategory(stat.category),
                                                    contentDescription = null,
                                                    tint = colors.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Medium,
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
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.textPrimary
                                            )
                                        }
                                        if (index < data.categories.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(start = 64.dp, end = VmDimens.cardPadding),
                                                thickness = 0.5.dp,
                                                color = colors.outline.copy(alpha = 0.35f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = stringResource(R.string.analyzer_large_files_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.primary,
                                modifier = Modifier
                                    .widthIn(max = VmDimens.maxContentWidth)
                                    .fillMaxWidth()
                                    .padding(start = VmDimens.space2)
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
                                        .padding(start = VmDimens.space2)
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
