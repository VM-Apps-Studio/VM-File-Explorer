package com.vm.fileexplorer.feature.explorer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FormatColorReset
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import com.vm.fileexplorer.core.ui.theme.VmShapes
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.data.filesystem.BatchRenameEngine
import com.vm.fileexplorer.data.filesystem.BatchRenameRule
import com.vm.fileexplorer.data.filesystem.ConflictResolution
import com.vm.fileexplorer.data.filesystem.FileItem
import com.vm.fileexplorer.data.filesystem.FolderColorOption
import com.vm.fileexplorer.data.filesystem.RenameCaseMode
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

private enum class ArchiveFormatOption(val label: String, val ext: String, val supportsPassword: Boolean) {
    ZIP("ZIP (.zip)", ".zip", true),
    RAR("RAR (.rar)", ".rar", true)
}

@Composable
fun ZipCreateDialog(
    onConfirm: (name: String, password: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("archive") }
    var selectedFormat by remember { mutableStateOf(ArchiveFormatOption.ZIP) }
    var password by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    val cleanBase = name.trim()
        .removeSuffix(".zip")
        .removeSuffix(".rar")
        .trim()
    val errorText = when {
        submitted && cleanBase.isEmpty() -> stringResource(R.string.dialog_name_empty_error)
        cleanBase.contains('/') || cleanBase.contains('\\') -> stringResource(R.string.dialog_name_invalid_error)
        else -> null
    }
    val outputFileName = if (cleanBase.isNotEmpty()) "$cleanBase${selectedFormat.ext}" else "archive${selectedFormat.ext}"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_archive_title), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space3)) {
                Text(
                    text = stringResource(R.string.dialog_archive_format),
                    style = MaterialTheme.typography.labelLarge,
                    color = LocalVmColors.current.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArchiveFormatOption.entries.forEach { format ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedFormat = format },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedFormat == format,
                                onClick = { selectedFormat = format }
                            )
                            Text(
                                text = format.label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.dialog_name_label)) },
                    suffix = { Text(selectedFormat.ext) },
                    isError = errorText != null,
                    supportingText = {
                        Text(errorText ?: stringResource(R.string.dialog_archive_result_preview, outputFileName))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedFormat.supportsPassword) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(stringResource(R.string.dialog_zip_password_label)) },
                        placeholder = { Text(stringResource(R.string.dialog_zip_password_hint)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                submitted = true
                if (cleanBase.isNotEmpty() && !cleanBase.contains('/') && !cleanBase.contains('\\')) {
                    val finalPass = if (selectedFormat.supportsPassword) password.ifEmpty { null } else null
                    onConfirm(outputFileName, finalPass)
                }
            }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun ArchivePasswordDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_enter_password_title), style = MaterialTheme.typography.titleSmall) },
        text = {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(stringResource(R.string.dialog_enter_password_label)) },
                isError = submitted && password.isEmpty(),
                supportingText = if (submitted && password.isEmpty()) {
                    { Text(stringResource(R.string.dialog_enter_password_error)) }
                } else null,
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = {
                submitted = true
                if (password.isNotEmpty()) onConfirm(password)
            }) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun FilePropertiesDialog(
    item: FileItem,
    folderSize: Pair<Long, Int>?,
    selectedColorId: String? = null,
    recentCustomColors: List<String> = emptyList(),
    onSelectColor: ((String?) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val colors = LocalVmColors.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var computingHashes by remember(item.path) { mutableStateOf(false) }
    var hashes by remember(item.path) { mutableStateOf<FileChecksums?>(null) }
    var compareInput by remember(item.path) { mutableStateOf("") }

    val canHash = !item.isDirectory &&
        !item.path.startsWith("zip://") &&
        !item.path.startsWith("trash://")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.properties_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(VmDimens.space2)
            ) {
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

                val canColor = onSelectColor != null &&
                    !item.path.startsWith("zip://") &&
                    !item.path.startsWith("trash://")
                if (canColor && onSelectColor != null) {
                    Spacer(modifier = Modifier.height(VmDimens.space1))
                    Text(
                        text = stringResource(R.string.folder_color_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary
                    )
                    ColorSwatchRow(
                        selectedColorId = selectedColorId,
                        recentCustomColors = recentCustomColors,
                        onSelectColor = onSelectColor
                    )
                }

                if (canHash) {
                    Spacer(modifier = Modifier.height(VmDimens.space1))
                    if (hashes == null) {
                        OutlinedButton(
                            onClick = {
                                if (!computingHashes) {
                                    computingHashes = true
                                    scope.launch {
                                        hashes = computeFileChecksums(File(item.path))
                                        computingHashes = false
                                    }
                                }
                            },
                            enabled = !computingHashes,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(
                                    if (computingHashes) R.string.hash_computing else R.string.hash_compute_btn
                                )
                            )
                        }
                    } else {
                        val h = hashes!!
                        HashRow("MD5", h.md5) { clipboard.setText(AnnotatedString(h.md5)) }
                        HashRow("SHA-1", h.sha1) { clipboard.setText(AnnotatedString(h.sha1)) }
                        HashRow("SHA-256", h.sha256) { clipboard.setText(AnnotatedString(h.sha256)) }

                        OutlinedTextField(
                            value = compareInput,
                            onValueChange = { compareInput = it.trim() },
                            label = { Text(stringResource(R.string.hash_compare_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (compareInput.isNotEmpty()) {
                            val matched = compareInput.equals(h.md5, ignoreCase = true) ||
                                compareInput.equals(h.sha1, ignoreCase = true) ||
                                compareInput.equals(h.sha256, ignoreCase = true)
                            Text(
                                text = stringResource(if (matched) R.string.hash_match else R.string.hash_mismatch),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (matched) colors.success else colors.error
                            )
                        }
                    }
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

private data class FileChecksums(
    val md5: String,
    val sha1: String,
    val sha256: String
)

private suspend fun computeFileChecksums(file: File): FileChecksums? = withContext(Dispatchers.IO) {
    runCatching {
        val md5 = MessageDigest.getInstance("MD5")
        val sha1 = MessageDigest.getInstance("SHA-1")
        val sha256 = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(32 * 1024)
        FileInputStream(file).use { fis ->
            var read = fis.read(buf)
            while (read > 0) {
                md5.update(buf, 0, read)
                sha1.update(buf, 0, read)
                sha256.update(buf, 0, read)
                read = fis.read(buf)
            }
        }
        FileChecksums(
            md5 = md5.digest().joinToString("") { "%02x".format(it) },
            sha1 = sha1.digest().joinToString("") { "%02x".format(it) },
            sha256 = sha256.digest().joinToString("") { "%02x".format(it) }
        )
    }.getOrNull()
}

@Composable
private fun HashRow(label: String, value: String, onCopy: () -> Unit) {
    val colors = LocalVmColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = colors.textPrimary
            )
        }
        IconButton(onClick = onCopy) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null)
        }
    }
}

@Composable
private fun PropertyRow(label: String, value: String) {
    val colors = LocalVmColors.current
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BatchRenameDialog(
    items: List<FileItem>,
    onConfirm: (BatchRenameRule) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalVmColors.current
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var prefix by remember { mutableStateOf("") }
    var suffix by remember { mutableStateOf("") }
    var addNumbering by remember { mutableStateOf(false) }
    var caseMode by remember { mutableStateOf(RenameCaseMode.NONE) }

    val rule = BatchRenameRule(
        findText = findText,
        replaceText = replaceText,
        prefix = prefix,
        suffix = suffix,
        addNumbering = addNumbering,
        caseMode = caseMode
    )
    val preview = remember(items, rule) {
        BatchRenameEngine.previewRenames(items.take(3), rule)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.batch_rename_title, items.size)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(VmDimens.space2)
            ) {
                OutlinedTextField(
                    value = findText,
                    onValueChange = { findText = it },
                    label = { Text(stringResource(R.string.batch_rename_find)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = replaceText,
                    onValueChange = { replaceText = it },
                    label = { Text(stringResource(R.string.batch_rename_replace)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                    OutlinedTextField(
                        value = prefix,
                        onValueChange = { prefix = it },
                        label = { Text(stringResource(R.string.batch_rename_prefix)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = suffix,
                        onValueChange = { suffix = it },
                        label = { Text(stringResource(R.string.batch_rename_suffix)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = addNumbering,
                        onCheckedChange = { addNumbering = it }
                    )
                    Text(
                        text = stringResource(R.string.batch_rename_numbering),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space1),
                    verticalArrangement = Arrangement.spacedBy(VmDimens.space1)
                ) {
                    listOf(
                        RenameCaseMode.NONE to R.string.batch_rename_case_none,
                        RenameCaseMode.LOWER to R.string.batch_rename_case_lower,
                        RenameCaseMode.UPPER to R.string.batch_rename_case_upper,
                        RenameCaseMode.TITLE to R.string.batch_rename_case_title
                    ).forEach { (mode, labelRes) ->
                        FilterChip(
                            selected = caseMode == mode,
                            onClick = { caseMode = mode },
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.batch_rename_preview),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                preview.forEach { (item, newName) ->
                    Text(
                        text = "${item.name} → $newName",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(rule) }) {
                Text(stringResource(R.string.batch_rename_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun PasteConflictDialog(
    conflictNames: List<String>,
    hasFolderConflict: Boolean,
    onResolve: (ConflictResolution) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalVmColors.current
    val options = buildList {
        if (hasFolderConflict) {
            add(Triple(ConflictResolution.MERGE, R.string.conflict_merge, R.string.conflict_merge_desc))
        }
        add(Triple(ConflictResolution.REPLACE, R.string.conflict_replace, R.string.conflict_replace_desc))
        add(Triple(ConflictResolution.KEEP_BOTH, R.string.conflict_keep_both, R.string.conflict_keep_both_desc))
        add(Triple(ConflictResolution.SKIP, R.string.conflict_skip, R.string.conflict_skip_desc))
    }
    var selected by remember {
        mutableStateOf(if (hasFolderConflict) ConflictResolution.MERGE else ConflictResolution.REPLACE)
    }

    val headerMsg = if (conflictNames.size <= 1) {
        stringResource(R.string.conflict_single_msg, conflictNames.firstOrNull().orEmpty())
    } else {
        stringResource(R.string.conflict_multi_msg, conflictNames.first(), conflictNames.size - 1)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.conflict_title), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                Text(
                    text = headerMsg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(VmDimens.space1))
                options.forEach { (res, titleRes, descRes) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = res }
                            .padding(vertical = VmDimens.space1),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected == res,
                            onClick = { selected = res }
                        )
                        Column(modifier = Modifier.padding(start = VmDimens.space1)) {
                            Text(
                                text = stringResource(titleRes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = stringResource(descRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onResolve(selected) }) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun SetPrivacyPinDialog(
    pendingAction: PrivacyPendingAction,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = LocalVmColors.current
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }
    val (titleRes, descRes) = when (pendingAction) {
        is PrivacyPendingAction.HideItems -> R.string.privacy_set_pin_hide_title to R.string.privacy_set_pin_hide_desc
        is PrivacyPendingAction.LockFolders -> R.string.privacy_set_pin_lock_title to R.string.privacy_set_pin_lock_desc
        else -> R.string.privacy_set_pin_title to R.string.privacy_set_pin_desc
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space3)) {
                Text(
                    text = stringResource(descRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { v ->
                        pin = v.filter { it.isDigit() }.take(4)
                        errorRes = null
                    },
                    label = { Text(stringResource(R.string.privacy_pin_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { v ->
                        confirmPin = v.filter { it.isDigit() }.take(4)
                        errorRes = null
                    },
                    label = { Text(stringResource(R.string.privacy_pin_confirm_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                errorRes?.let { res ->
                    Text(
                        text = stringResource(res),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.error
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    pin.length < 4 -> errorRes = R.string.privacy_pin_length_err
                    pin != confirmPin -> errorRes = R.string.privacy_pin_mismatch
                    else -> onConfirm(pin)
                }
            }) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun EnterPrivacyPinDialog(
    onDismiss: () -> Unit,
    onVerify: (String) -> Boolean
) {
    val colors = LocalVmColors.current
    var pin by remember { mutableStateOf("") }
    var wrongPin by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.privacy_enter_pin_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space3)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { v ->
                        val next = v.filter { it.isDigit() }.take(4)
                        pin = next
                        wrongPin = false
                        if (next.length == 4) {
                            if (!onVerify(next)) {
                                wrongPin = true
                                pin = ""
                            }
                        }
                    },
                    label = { Text(stringResource(R.string.privacy_pin_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                if (wrongPin) {
                    Text(
                        text = stringResource(R.string.privacy_pin_wrong),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = pin.length == 4,
                onClick = {
                    if (!onVerify(pin)) {
                        wrongPin = true
                        pin = ""
                    }
                }
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun LockedFolderActionsDialog(
    folderName: String,
    onDismiss: () -> Unit,
    onUnlock: () -> Unit,
    onHideToVault: () -> Unit
) {
    val colors = LocalVmColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.locked_folder_dialog_title)) },
        text = {
            Text(
                text = stringResource(R.string.locked_folder_dialog_body, folderName),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        },
        confirmButton = {
            Button(onClick = onUnlock) {
                Text(stringResource(R.string.explorer_action_unlock_folder))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                TextButton(onClick = onHideToVault) {
                    Text(stringResource(R.string.explorer_action_hide))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorSwatchRow(
    selectedColorId: String?,
    recentCustomColors: List<String> = emptyList(),
    onSelectColor: (String?) -> Unit
) {
    val colors = LocalVmColors.current
    val initialHex = remember(selectedColorId) {
        FolderColorOption.parseHex(selectedColorId)?.let { Color(it) } ?: Color(0xFF1E88E5)
    }
    val initialHsv = remember(initialHex) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialHex.toArgb(), it) }
    }
    var hue by remember(selectedColorId) { mutableFloatStateOf(initialHsv[0]) }
    var brightness by remember(selectedColorId) { mutableFloatStateOf(initialHsv[2].coerceIn(0.35f, 0.95f)) }
    val liveArgb = android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.78f, brightness))
    val liveColor = Color(liveArgb)
    val liveHexId = String.format("#%08X", liveArgb)
    val customSwatches = (recentCustomColors + listOfNotNull(selectedColorId?.takeIf { it.startsWith("#") }))
        .distinct()
        .take(5)

    Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space3)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val isDefault = selectedColorId == null
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant)
                    .border(
                        width = if (isDefault) 2.dp else 1.dp,
                        color = if (isDefault) colors.primary else colors.outline,
                        shape = CircleShape
                    )
                    .clickable { onSelectColor(null) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.FormatColorReset,
                    contentDescription = stringResource(R.string.folder_color_default),
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            FolderColorOption.entries.forEach { option ->
                val selected = selectedColorId == option.id
                val swatch = Color(option.hex)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) colors.textPrimary else swatch.copy(alpha = 0.5f),
                            shape = CircleShape
                        )
                        .clickable { onSelectColor(option.id) },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            customSwatches.forEach { hexId ->
                val parsed = FolderColorOption.parseHex(hexId) ?: return@forEach
                val selected = selectedColorId.equals(hexId, ignoreCase = true)
                val swatch = Color(parsed)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) colors.textPrimary else swatch.copy(alpha = 0.5f),
                            shape = CircleShape
                        )
                        .clickable { onSelectColor(hexId) },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space1)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(VmShapes.medium)
                            .background(liveColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = null,
                            tint = liveColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.custom_color_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary
                    )
                }
                TextButton(onClick = { onSelectColor(liveHexId) }) {
                    Text(stringResource(R.string.custom_color_apply))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                ) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Red, Color.Yellow, Color.Green,
                                Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                            )
                        )
                    )
                }
                Slider(
                    value = hue,
                    onValueChange = { hue = it },
                    valueRange = 0f..360f,
                    colors = SliderDefaults.colors(
                        thumbColor = liveColor,
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
                contentAlignment = Alignment.Center
            ) {
                val darkEnd = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.78f, 0.35f)))
                val brightEnd = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.78f, 0.95f)))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                ) {
                    drawRect(brush = Brush.horizontalGradient(listOf(darkEnd, brightEnd)))
                }
                Slider(
                    value = brightness,
                    onValueChange = { brightness = it },
                    valueRange = 0.35f..0.95f,
                    colors = SliderDefaults.colors(
                        thumbColor = liveColor,
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun ItemColorPickerDialog(
    selectedColorId: String?,
    recentCustomColors: List<String> = emptyList(),
    onSelectColor: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.folder_color_label), style = MaterialTheme.typography.titleMedium) },
        text = {
            ColorSwatchRow(
                selectedColorId = selectedColorId,
                recentCustomColors = recentCustomColors,
                onSelectColor = onSelectColor
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
