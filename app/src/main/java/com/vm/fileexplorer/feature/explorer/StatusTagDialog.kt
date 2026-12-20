package com.vm.fileexplorer.feature.explorer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmGlass
import com.vm.fileexplorer.data.local.StatusTag
import com.vm.fileexplorer.data.local.StatusTagStore

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusTagDialog(
    initialTags: List<StatusTag>,
    hasExistingTags: Boolean,
    onDismiss: () -> Unit,
    onApply: (List<StatusTag>) -> Unit
) {
    val colors = LocalVmColors.current
    val selectedTags = remember {
        mutableStateListOf<StatusTag>().apply {
            addAll(initialTags.take(StatusTagStore.MAX_TAGS_PER_ITEM))
        }
    }
    var customLabel by remember { mutableStateOf("") }
    var selectedColorHex by remember {
        mutableLongStateOf(initialTags.firstOrNull()?.colorHex ?: StatusTagStore.colorSwatches.first())
    }

    val canAddMore = selectedTags.size < StatusTagStore.MAX_TAGS_PER_ITEM

    fun addOrUpdateCustomTag() {
        val trimmed = customLabel.trim().take(StatusTagStore.MAX_LABEL_LENGTH)
        if (trimmed.isEmpty()) return
        val existingIdx = selectedTags.indexOfFirst { it.label.equals(trimmed, ignoreCase = true) }
        val newTag = StatusTag(trimmed, selectedColorHex)
        if (existingIdx >= 0) {
            selectedTags[existingIdx] = newTag
            customLabel = ""
        } else if (selectedTags.size < StatusTagStore.MAX_TAGS_PER_ITEM) {
            selectedTags.add(newTag)
            customLabel = ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VmGlass.surfaceColor(colors),
        shape = RoundedCornerShape(24.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.status_tag_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = stringResource(R.string.status_tag_max_hint, StatusTagStore.MAX_TAGS_PER_ITEM),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Selected tags preview (tap to remove)
                if (selectedTags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        selectedTags.forEach { tag ->
                            val tagColor = Color(tag.colorHex)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(tagColor.copy(alpha = 0.16f))
                                    .clickable { selectedTags.remove(tag) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tag.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = tagColor,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = null,
                                    tint = tagColor,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }

                // Quick preset chips (toggle on/off)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusTagStore.presets.forEach { preset ->
                        val existingIdx = selectedTags.indexOfFirst {
                            it.label.equals(preset.label, ignoreCase = true)
                        }
                        val isSelected = existingIdx >= 0
                        FilterChip(
                            selected = isSelected,
                            enabled = isSelected || canAddMore,
                            onClick = {
                                if (isSelected) {
                                    selectedTags.removeAt(existingIdx)
                                } else if (canAddMore) {
                                    selectedTags.add(preset)
                                }
                            },
                            label = {
                                Text(text = preset.label, maxLines = 1)
                            }
                        )
                    }
                }

                // Custom tag input + Add button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customLabel,
                        onValueChange = { next ->
                            customLabel = next.take(StatusTagStore.MAX_LABEL_LENGTH)
                        },
                        singleLine = true,
                        label = { Text(stringResource(R.string.status_tag_custom_hint)) },
                        supportingText = {
                            Text("${customLabel.length}/${StatusTagStore.MAX_LABEL_LENGTH}")
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalIconButton(
                        onClick = { addOrUpdateCustomTag() },
                        enabled = customLabel.isNotBlank() && (
                            canAddMore || selectedTags.any {
                                it.label.equals(customLabel.trim(), ignoreCase = true)
                            }
                        ),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.status_tag_add)
                        )
                    }
                }

                // Manual color swatches for new/custom tag
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.status_tag_color_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusTagStore.colorSwatches.forEach { hex ->
                            val swatch = Color(hex)
                            val active = hex == selectedColorHex
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .then(
                                        if (active) Modifier.border(2.dp, colors.textPrimary, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { selectedColorHex = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (active) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (customLabel.isNotBlank()) {
                        addOrUpdateCustomTag()
                    }
                    onApply(selectedTags.toList())
                }
            ) {
                Text(stringResource(R.string.status_tag_apply))
            }
        },
        dismissButton = {
            Row {
                if (hasExistingTags || selectedTags.isNotEmpty()) {
                    TextButton(onClick = { onApply(emptyList()) }) {
                        Text(
                            text = stringResource(R.string.status_tag_remove_all),
                            color = colors.error
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        }
    )
}
