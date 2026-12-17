package com.vm.fileexplorer.feature.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens

@Composable
internal fun QuickPreviewBanner(
    label: String,
    onOpenWith: () -> Unit
) {
    val colors = LocalVmColors.current
    Surface(
        color = colors.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VmDimens.space3, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onOpenWith) {
                Icon(
                    Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 4.dp)
                )
                Text(
                    text = stringResource(R.string.viewer_open_with),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
    HorizontalDivider(color = colors.outline)
}

@Composable
internal fun TableGridPreview(
    sheet: OfficePreviewParser.TableSheet,
    showRowNumbers: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    if (sheet.headers.isEmpty() && sheet.rows.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.viewer_preview_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
        return
    }

    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val rowNumWidth = 44.dp
    val colMinWidth = 104.dp
    val colMaxWidth = 220.dp

    Column(modifier = modifier.fillMaxSize()) {
        if (sheet.truncated) {
            Surface(color = colors.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.viewer_preview_truncated),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.warning,
                    modifier = Modifier.padding(horizontal = VmDimens.space3, vertical = 6.dp)
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(hScroll)
                .verticalScroll(vScroll)
                .padding(VmDimens.space2)
        ) {
            // Header Row
            Row(
                modifier = Modifier
                    .background(colors.primary.copy(alpha = 0.14f))
                    .border(0.5.dp, colors.outline)
            ) {
                if (showRowNumbers) {
                    Box(
                        modifier = Modifier
                            .width(rowNumWidth)
                            .border(0.5.dp, colors.outline)
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "#",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.primary
                        )
                    }
                }
                sheet.headers.forEach { header ->
                    Box(
                        modifier = Modifier
                            .widthIn(min = colMinWidth, max = colMaxWidth)
                            .border(0.5.dp, colors.outline)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = header.ifEmpty { " " },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Data Rows
            sheet.rows.forEachIndexed { rowIdx, row ->
                val bg = if (rowIdx % 2 == 1) colors.surfaceVariant.copy(alpha = 0.45f) else colors.surface
                Row(
                    modifier = Modifier
                        .background(bg)
                        .border(0.5.dp, colors.outline.copy(alpha = 0.6f))
                ) {
                    if (showRowNumbers) {
                        Box(
                            modifier = Modifier
                                .width(rowNumWidth)
                                .border(0.5.dp, colors.outline.copy(alpha = 0.5f))
                                .padding(horizontal = 6.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (rowIdx + 1).toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = colors.textSecondary
                            )
                        }
                    }
                    row.forEach { cell ->
                        Box(
                            modifier = Modifier
                                .widthIn(min = colMinWidth, max = colMaxWidth)
                                .border(0.5.dp, colors.outline.copy(alpha = 0.45f))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = cell.ifEmpty { " " },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DocxPreviewView(
    preview: OfficePreviewParser.DocxPreview,
    onOpenWith: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    Column(modifier = modifier.fillMaxSize()) {
        QuickPreviewBanner(
            label = stringResource(R.string.viewer_office_quick_preview),
            onOpenWith = onOpenWith
        )
        if (preview.truncated) {
            Surface(color = colors.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.viewer_preview_truncated),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.warning,
                    modifier = Modifier.padding(horizontal = VmDimens.space3, vertical = 6.dp)
                )
            }
        }
        if (preview.blocks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.viewer_preview_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(VmDimens.space4),
                verticalArrangement = Arrangement.spacedBy(VmDimens.space3)
            ) {
                preview.blocks.forEach { block ->
                    when (block) {
                        is OfficePreviewParser.DocxBlock.Heading -> {
                            val style = when (block.level) {
                                1 -> MaterialTheme.typography.titleLarge
                                2 -> MaterialTheme.typography.titleMedium
                                else -> MaterialTheme.typography.titleSmall
                            }
                            Text(
                                text = block.text,
                                style = style.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                        }
                        is OfficePreviewParser.DocxBlock.Paragraph -> {
                            Text(
                                text = block.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                        }
                        is OfficePreviewParser.DocxBlock.Table -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .border(0.5.dp, colors.outline, RoundedCornerShape(6.dp))
                            ) {
                                block.rows.forEachIndexed { rIdx, row ->
                                    val rowBg = if (rIdx == 0) colors.primary.copy(alpha = 0.14f) else colors.surface
                                    Row(modifier = Modifier.background(rowBg)) {
                                        row.forEach { cell ->
                                            Box(
                                                modifier = Modifier
                                                    .widthIn(min = 96.dp, max = 220.dp)
                                                    .border(0.5.dp, colors.outline.copy(alpha = 0.5f))
                                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = cell,
                                                    style = if (rIdx == 0) {
                                                        MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                                    } else {
                                                        MaterialTheme.typography.bodySmall
                                                    },
                                                    color = colors.textPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(VmDimens.space6))
            }
        }
    }
}

@Composable
internal fun XlsxPreviewView(
    preview: OfficePreviewParser.XlsxPreview,
    onOpenWith: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    var selectedSheetIdx by remember(preview) { mutableIntStateOf(0) }
    val safeIdx = selectedSheetIdx.coerceIn(0, (preview.sheets.size - 1).coerceAtLeast(0))

    Column(modifier = modifier.fillMaxSize()) {
        QuickPreviewBanner(
            label = stringResource(R.string.viewer_office_quick_preview),
            onOpenWith = onOpenWith
        )
        if (preview.sheets.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.viewer_preview_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
            return
        }
        if (preview.sheets.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = VmDimens.space3, vertical = VmDimens.space2),
                horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
            ) {
                preview.sheets.forEachIndexed { idx, sheet ->
                    val selected = idx == safeIdx
                    Surface(
                        color = if (selected) colors.primary.copy(alpha = 0.14f) else colors.surfaceVariant,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { selectedSheetIdx = idx }
                    ) {
                        Text(
                            text = sheet.name,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (selected) colors.primary else colors.textSecondary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = colors.outline)
        }
        TableGridPreview(
            sheet = preview.sheets[safeIdx],
            showRowNumbers = true,
            modifier = Modifier.weight(1f)
        )
    }
}
