package com.vm.fileexplorer.feature.explorer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.data.filesystem.FileItem
import com.vm.fileexplorer.data.filesystem.SortField
import com.vm.fileexplorer.data.filesystem.SortOrder
import com.vm.fileexplorer.data.filesystem.ViewMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortAndViewBottomSheet(
    viewMode: ViewMode,
    sortField: SortField,
    sortOrder: SortOrder,
    showHidden: Boolean,
    onViewModeSelected: (ViewMode) -> Unit,
    onSortSelected: (SortField, SortOrder) -> Unit,
    onShowHiddenChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalVmColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VmDimens.screenHorizontal, vertical = VmDimens.space3),
            verticalArrangement = Arrangement.spacedBy(VmDimens.space4)
        ) {
            Text(
                text = stringResource(R.string.sheet_sort_view_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )

            Column {
                Text(
                    text = stringResource(R.string.sheet_view_mode),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(VmDimens.space2))
                val modes = listOf(
                    ViewMode.LIST to R.string.view_mode_list,
                    ViewMode.COMPACT to R.string.view_mode_compact,
                    ViewMode.GRID to R.string.view_mode_grid
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { idx, (mode, labelRes) ->
                        SegmentedButton(
                            selected = viewMode == mode,
                            onClick = { onViewModeSelected(mode) },
                            shape = SegmentedButtonDefaults.itemShape(idx, modes.size)
                        ) {
                            Text(text = stringResource(labelRes), maxLines = 1)
                        }
                    }
                }
            }

            Column {
                Text(
                    text = stringResource(R.string.sheet_sort_by),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(VmDimens.space2))
                val fields = listOf(
                    SortField.NAME to R.string.sort_name,
                    SortField.DATE to R.string.sort_date,
                    SortField.SIZE to R.string.sort_size,
                    SortField.TYPE to R.string.sort_type
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    fields.forEachIndexed { idx, (field, labelRes) ->
                        SegmentedButton(
                            selected = sortField == field,
                            onClick = { onSortSelected(field, sortOrder) },
                            shape = SegmentedButtonDefaults.itemShape(idx, fields.size)
                        ) {
                            Text(text = stringResource(labelRes), maxLines = 1)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(VmDimens.space2))
                val orders = listOf(
                    SortOrder.ASCENDING to R.string.sort_order_asc,
                    SortOrder.DESCENDING to R.string.sort_order_desc
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    orders.forEachIndexed { idx, (order, labelRes) ->
                        SegmentedButton(
                            selected = sortOrder == order,
                            onClick = { onSortSelected(sortField, order) },
                            shape = SegmentedButtonDefaults.itemShape(idx, orders.size)
                        ) {
                            Text(text = stringResource(labelRes), maxLines = 1)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onShowHiddenChanged(!showHidden) }
                    .padding(vertical = VmDimens.space2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.sheet_show_hidden),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary
                )
                Switch(checked = showHidden, onCheckedChange = onShowHiddenChanged)
            }

            Spacer(modifier = Modifier.height(VmDimens.space4))
        }
    }
}

@Composable
fun FilePropertiesDialog(
    item: FileItem,
    folderSize: Pair<Long, Int>?,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.properties_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                PropertyRow(stringResource(R.string.properties_name), item.name)
                PropertyRow(stringResource(R.string.properties_path), item.path)
                PropertyRow(
                    stringResource(R.string.properties_type),
                    if (item.isDirectory) stringResource(R.string.properties_folder) else item.extension.uppercase().ifEmpty { "-" }
                )
                val sizeText = if (item.isDirectory) {
                    if (folderSize == null) {
                        stringResource(R.string.properties_calculating)
                    } else {
                        "${FileFormatters.formatBytes(folderSize.first)} (${FileFormatters.formatIndianCount(folderSize.second)})"
                    }
                } else {
                    FileFormatters.formatBytes(item.sizeBytes)
                }
                PropertyRow(stringResource(R.string.properties_size), sizeText)
                PropertyRow(stringResource(R.string.properties_modified), FileFormatters.formatDate(item.lastModifiedMs))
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
private fun PropertyRow(label: String, value: String) {
    val colors = LocalVmColors.current
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
    }
}
