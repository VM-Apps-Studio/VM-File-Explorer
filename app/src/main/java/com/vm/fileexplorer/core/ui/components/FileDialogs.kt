package com.vm.fileexplorer.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.data.filesystem.FileOperationProgress

@Composable
fun ConfirmActionDialog(
    title: String,
    body: String,
    confirmLabel: String,
    isDestructive: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalVmColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = MaterialTheme.typography.titleSmall) },
        text = { Text(text = body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = colors.error,
                        contentColor = colors.onPrimary
                    )
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun TextInputDialog(
    title: String,
    initialValue: String = "",
    placeholder: String = stringResource(R.string.dialog_name_label),
    leadingIcon: ImageVector? = null,
    selectBaseNameOnStart: Boolean = false,
    defaultIfEmpty: String? = null,
    confirmLabel: String = stringResource(R.string.action_save),
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    var submitted by remember { mutableStateOf(false) }

    val trimmed = text.trim()
    val errorText: String? = when {
        submitted && trimmed.isEmpty() && defaultIfEmpty.isNullOrBlank() -> stringResource(R.string.dialog_name_empty_error)
        trimmed.contains('/') || trimmed.contains('\\') -> stringResource(R.string.dialog_name_invalid_error)
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = MaterialTheme.typography.titleSmall) },
        text = {
            VmSoftTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = placeholder,
                leadingIcon = leadingIcon,
                isError = errorText != null,
                supportingText = errorText,
                autoFocus = true,
                selectBaseNameOnStart = selectBaseNameOnStart,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = {
                submitted = true
                val resolved = trimmed.ifEmpty { defaultIfEmpty.orEmpty() }
                if (resolved.isNotEmpty() && !resolved.contains('/') && !resolved.contains('\\')) {
                    onConfirm(resolved)
                }
            }) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun OperationProgressDialog(
    title: String,
    progress: FileOperationProgress
) {
    val colors = LocalVmColors.current
    AlertDialog(
        onDismissRequest = {},
        title = { Text(text = title, style = MaterialTheme.typography.titleSmall) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = progress.currentFileName.ifEmpty { stringResource(R.string.progress_working) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(VmDimens.space3))
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.primary
                )
                if (progress.totalCount > 0) {
                    Spacer(modifier = Modifier.height(VmDimens.space2))
                    Text(
                        text = stringResource(R.string.progress_count, progress.completedCount, progress.totalCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
fun DeleteOptionsDialog(
    count: Int,
    onMoveToTrash: () -> Unit,
    onDeletePermanently: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalVmColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.dialog_trash_title), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space3)) {
                Text(
                    text = stringResource(R.string.dialog_delete_choice_body, count),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Button(
                    onClick = onMoveToTrash,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.dialog_trash_confirm))
                }
                Button(
                    onClick = onDeletePermanently,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.error,
                        contentColor = colors.onPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.dialog_delete_permanently))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
