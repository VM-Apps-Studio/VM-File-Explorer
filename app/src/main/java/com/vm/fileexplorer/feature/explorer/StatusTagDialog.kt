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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.vm.fileexplorer.data.local.StatusTag
import com.vm.fileexplorer.data.local.StatusTagStore

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusTagDialog(
    initialTag: StatusTag?,
    hasExistingTag: Boolean,
    onDismiss: () -> Unit,
    onApply: (StatusTag?) -> Unit
) {
    val colors = LocalVmColors.current
    var label by remember { mutableStateOf(initialTag?.label.orEmpty()) }
    var selectedColorHex by remember {
        mutableLongStateOf(initialTag?.colorHex ?: StatusTagStore.colorSwatches.first())
    }
    val selectedColor = Color(selectedColorHex)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = stringResource(R.string.status_tag_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Quick preset chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusTagStore.presets.forEach { preset ->
                        val isSelected = label.equals(preset.label, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                label = preset.label
                                selectedColorHex = preset.colorHex
                            },
                            label = {
                                Text(text = preset.label, maxLines = 1)
                            }
                        )
                    }
                }

                // Custom label input (max 12 chars)
                OutlinedTextField(
                    value = label,
                    onValueChange = { next ->
                        label = next.take(StatusTagStore.MAX_LABEL_LENGTH)
                    },
                    singleLine = true,
                    label = { Text(stringResource(R.string.status_tag_custom_hint)) },
                    supportingText = {
                        Text("${label.length}/${StatusTagStore.MAX_LABEL_LENGTH}")
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Manual color swatches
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

                // Live badge preview
                if (label.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.status_tag_preview_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(selectedColor.copy(alpha = 0.16f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = label.trim(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = selectedColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = label.trim()
                    if (trimmed.isNotEmpty()) {
                        onApply(StatusTag(trimmed, selectedColorHex))
                    } else {
                        onApply(null)
                    }
                }
            ) {
                Text(stringResource(R.string.status_tag_apply))
            }
        },
        dismissButton = {
            Row {
                if (hasExistingTag) {
                    TextButton(onClick = { onApply(null) }) {
                        Text(
                            text = stringResource(R.string.status_tag_remove),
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
