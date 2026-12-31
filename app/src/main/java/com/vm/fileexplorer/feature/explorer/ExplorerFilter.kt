package com.vm.fileexplorer.feature.explorer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.FileItem
import com.vm.fileexplorer.feature.editor.VmEditorChip
import com.vm.fileexplorer.feature.editor.VmTonalActionPill

enum class DateFilterMode { ANY, LAST_DAYS, OLDER_THAN_DAYS }

enum class FileTypeFilter(val label: String) {
    ALL("All"),
    ZIP("ZIP"),
    APK("APK"),
    PDF("PDF"),
    IMAGE("Images"),
    VIDEO("Video"),
    AUDIO("Audio"),
    DOCUMENT("Docs"),
    FOLDER("Folders")
}

enum class SizeFilter(val label: String, val minBytes: Long) {
    ANY("Any", 0L),
    OVER_1MB(">1 MB", 1L * 1024 * 1024),
    OVER_10MB(">10 MB", 10L * 1024 * 1024),
    OVER_50MB(">50 MB", 50L * 1024 * 1024),
    OVER_100MB(">100 MB", 100L * 1024 * 1024)
}

/**
 * Pure in-memory filter spec for Explorer folders & media sections.
 * Safety rule: Date or Size filters automatically exclude folders unless typeFilter == FOLDER,
 * so "Select all -> Delete" never accidentally deletes an old important folder.
 */
data class ExplorerFilterSpec(
    val dateMode: DateFilterMode = DateFilterMode.ANY,
    val days: Int = 7,
    val typeFilter: FileTypeFilter = FileTypeFilter.ALL,
    val sizeFilter: SizeFilter = SizeFilter.ANY
) {
    val isActive: Boolean
        get() = dateMode != DateFilterMode.ANY ||
            typeFilter != FileTypeFilter.ALL ||
            sizeFilter != SizeFilter.ANY

    fun matches(item: FileItem, nowMs: Long): Boolean {
        if (!isActive) return true

        // Type check
        when (typeFilter) {
            FileTypeFilter.ALL -> Unit
            FileTypeFilter.FOLDER -> if (!item.isDirectory) return false
            FileTypeFilter.ZIP -> {
                if (item.isDirectory) return false
                val ext = item.extension.lowercase()
                if (ext !in setOf("zip", "rar", "7z", "tar", "gz") && item.category != FileCategory.ARCHIVE) return false
            }
            FileTypeFilter.APK -> {
                if (item.isDirectory) return false
                if (item.extension.lowercase() != "apk" && item.category != FileCategory.APK) return false
            }
            FileTypeFilter.PDF -> {
                if (item.isDirectory) return false
                if (item.extension.lowercase() != "pdf") return false
            }
            FileTypeFilter.IMAGE -> if (item.isDirectory || item.category != FileCategory.IMAGE) return false
            FileTypeFilter.VIDEO -> if (item.isDirectory || item.category != FileCategory.VIDEO) return false
            FileTypeFilter.AUDIO -> if (item.isDirectory || item.category != FileCategory.AUDIO) return false
            FileTypeFilter.DOCUMENT -> if (item.isDirectory || item.category != FileCategory.DOCUMENT) return false
        }

        // Safety: exclude folders when filtering by date or size unless user explicitly picked Folders
        if (item.isDirectory && typeFilter != FileTypeFilter.FOLDER &&
            (dateMode != DateFilterMode.ANY || sizeFilter != SizeFilter.ANY)
        ) {
            return false
        }

        // Date check
        if (dateMode != DateFilterMode.ANY) {
            val safeDays = days.coerceAtLeast(0)
            val cutoffMs = nowMs - safeDays * 86_400_000L
            when (dateMode) {
                DateFilterMode.LAST_DAYS -> {
                    val effectiveCutoff = if (safeDays == 0) {
                        // "Today": last 24h window
                        nowMs - 86_400_000L
                    } else {
                        cutoffMs
                    }
                    if (item.lastModifiedMs < effectiveCutoff) return false
                }
                DateFilterMode.OLDER_THAN_DAYS -> {
                    if (item.lastModifiedMs > cutoffMs) return false
                }
                DateFilterMode.ANY -> Unit
            }
        }

        // Size check
        if (sizeFilter != SizeFilter.ANY && item.sizeBytes < sizeFilter.minBytes) {
            return false
        }

        return true
    }

    fun summaryLabel(): String = buildList {
        if (typeFilter != FileTypeFilter.ALL) add(typeFilter.label)
        when (dateMode) {
            DateFilterMode.LAST_DAYS -> add(if (days <= 0) "Today" else "${days}d")
            DateFilterMode.OLDER_THAN_DAYS -> add(">${days}d")
            DateFilterMode.ANY -> Unit
        }
        if (sizeFilter != SizeFilter.ANY) add(sizeFilter.label)
    }.joinToString(" • ").ifEmpty { "Filter" }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExplorerFilterSheet(
    initial: ExplorerFilterSpec,
    onDismiss: () -> Unit,
    onApply: (ExplorerFilterSpec) -> Unit
) {
    val colors = LocalVmColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var dateMode by remember(initial) { mutableStateOf(initial.dateMode) }
    var daysText by remember(initial) { mutableStateOf(initial.days.toString()) }
    var typeFilter by remember(initial) { mutableStateOf(initial.typeFilter) }
    var sizeFilter by remember(initial) { mutableStateOf(initial.sizeFilter) }

    val parsedDays = (daysText.toIntOrNull() ?: 0).coerceIn(0, 3650)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VmDimens.space4)
                .padding(bottom = VmDimens.space5),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.filter_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        dateMode = DateFilterMode.ANY
                        daysText = "7"
                        typeFilter = FileTypeFilter.ALL
                        sizeFilter = SizeFilter.ANY
                    }
                ) {
                    Icon(Icons.Outlined.RestartAlt, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.photo_edit_reset), style = MaterialTheme.typography.labelLarge)
                }
            }

            // Date Filter Section
            Text(
                text = stringResource(R.string.filter_date_section),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VmEditorChip(
                    label = stringResource(R.string.filter_any),
                    selected = dateMode == DateFilterMode.ANY,
                    onClick = { dateMode = DateFilterMode.ANY },
                    modifier = Modifier.weight(1f)
                )
                VmEditorChip(
                    label = stringResource(R.string.filter_last_days),
                    selected = dateMode == DateFilterMode.LAST_DAYS,
                    onClick = { dateMode = DateFilterMode.LAST_DAYS },
                    modifier = Modifier.weight(1f)
                )
                VmEditorChip(
                    label = stringResource(R.string.filter_older_than),
                    selected = dateMode == DateFilterMode.OLDER_THAN_DAYS,
                    onClick = { dateMode = DateFilterMode.OLDER_THAN_DAYS },
                    modifier = Modifier.weight(1f)
                )
            }

            if (dateMode != DateFilterMode.ANY) {
                // [-  N  +] editable numeric stepper + quick day chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.5f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.height(38.dp)
                        ) {
                            IconButton(
                                onClick = { daysText = (parsedDays - 1).coerceAtLeast(0).toString() },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Outlined.Remove, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                            }
                            BasicTextField(
                                value = daysText,
                                onValueChange = { raw -> daysText = raw.filter { it.isDigit() }.take(4) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                cursorBrush = SolidColor(colors.primary),
                                textStyle = TextStyle(
                                    color = colors.primary,
                                    fontSize = MaterialTheme.typography.titleSmall.fontSize,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                ),
                                modifier = Modifier.width(44.dp)
                            )
                            IconButton(
                                onClick = { daysText = (parsedDays + 1).coerceAtMost(3650).toString() },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Outlined.Add, null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.filter_days_unit),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "Today", 3 to "3d", 7 to "7d", 15 to "15d", 30 to "30d").forEach { (d, lbl) ->
                        VmEditorChip(
                            label = lbl,
                            selected = parsedDays == d,
                            onClick = { daysText = d.toString() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // File Type Section
            Text(
                text = stringResource(R.string.filter_type_section),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FileTypeFilter.entries.forEach { tf ->
                    VmEditorChip(
                        label = tf.label,
                        selected = typeFilter == tf,
                        onClick = { typeFilter = tf },
                        modifier = Modifier.widthIn(min = 52.dp)
                    )
                }
            }

            // Size Section
            Text(
                text = stringResource(R.string.filter_size_section),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SizeFilter.entries.forEach { sf ->
                    VmEditorChip(
                        label = sf.label,
                        selected = sizeFilter == sf,
                        onClick = { sizeFilter = sf },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // Footer Apply pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                VmTonalActionPill(
                    label = stringResource(R.string.filter_apply),
                    icon = Icons.Outlined.Check,
                    onClick = {
                        onApply(
                            ExplorerFilterSpec(
                                dateMode = dateMode,
                                days = parsedDays,
                                typeFilter = typeFilter,
                                sizeFilter = sizeFilter
                            )
                        )
                    }
                )
            }
        }
    }
}
