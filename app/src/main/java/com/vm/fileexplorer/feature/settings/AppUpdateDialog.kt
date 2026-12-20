package com.vm.fileexplorer.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vm.fileexplorer.BuildConfig
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.data.filesystem.FileShareHelper
import com.vm.fileexplorer.data.network.AppUpdateChecker
import com.vm.fileexplorer.data.network.AppUpdateInfo
import kotlinx.coroutines.launch
import java.io.File
import com.vm.fileexplorer.core.ui.theme.VmGlass
import androidx.compose.foundation.shape.RoundedCornerShape

private sealed interface UpdateDialogState {
    data object Checking : UpdateDialogState
    data object UpToDate : UpdateDialogState
    data class Available(val info: AppUpdateInfo) : UpdateDialogState
    data class Downloading(val info: AppUpdateInfo) : UpdateDialogState
    data class Error(val message: String?) : UpdateDialogState
}

@Composable
fun AppUpdateDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalVmColors.current
    val scope = rememberCoroutineScope()

    var uiState by remember { mutableStateOf<UpdateDialogState>(UpdateDialogState.Checking) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(-1L) }

    fun runCheck() {
        uiState = UpdateDialogState.Checking
        scope.launch {
            when (val res = AppUpdateChecker.checkForUpdate()) {
                is AppResult.Success -> {
                    val remote = res.data
                    uiState = if (AppUpdateChecker.isUpdateAvailable(BuildConfig.VERSION_CODE, remote)) {
                        UpdateDialogState.Available(remote)
                    } else {
                        UpdateDialogState.UpToDate
                    }
                }
                is AppResult.Failure -> {
                    uiState = UpdateDialogState.Error(res.detail)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        runCheck()
    }

    AlertDialog(
        onDismissRequest = {
            if (uiState !is UpdateDialogState.Downloading) onDismiss()
        },
        containerColor = VmGlass.surfaceColor(LocalVmColors.current),
        shape = RoundedCornerShape(24.dp),
        title = { Text(stringResource(R.string.update_dialog_title)) },
        text = {
            when (val s = uiState) {
                UpdateDialogState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = colors.primary
                        )
                        Text(
                            text = stringResource(R.string.update_checking_msg),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
                UpdateDialogState.UpToDate -> {
                    Text(
                        text = stringResource(R.string.update_up_to_date_msg, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                }
                is UpdateDialogState.Available -> {
                    Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                        Text(
                            text = stringResource(
                                R.string.update_available_msg,
                                s.info.versionName,
                                BuildConfig.VERSION_NAME
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        val cleanNotes = remember(s.info.notes) {
                            AppUpdateChecker.formatUserFacingNotes(s.info.notes)
                        }
                        Text(
                            text = cleanNotes.ifBlank { stringResource(R.string.update_generic_notes) },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
                is UpdateDialogState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                        Text(
                            text = stringResource(R.string.update_downloading_msg, s.info.versionName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        if (totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = colors.primary
                            )
                            Text(
                                text = "${FileFormatters.formatBytes(downloadedBytes)} / ${FileFormatters.formatBytes(totalBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = colors.primary
                            )
                            Text(
                                text = FileFormatters.formatBytes(downloadedBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
                is UpdateDialogState.Error -> {
                    val text = when (s.message) {
                        "RELEASE_CHANNEL_NOT_READY", "APP_ENTRY_NOT_FOUND" ->
                            stringResource(R.string.update_channel_not_ready_msg)
                        else -> stringResource(R.string.update_error_msg, s.message ?: "")
                    }
                    Column {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        },
        confirmButton = {
            when (val s = uiState) {
                is UpdateDialogState.Available -> {
                    TextButton(
                        onClick = {
                            uiState = UpdateDialogState.Downloading(s.info)
                            downloadedBytes = 0L
                            totalBytes = -1L
                            scope.launch {
                                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                                val apkFile = File(updatesDir, "vm-file-explorer-v${s.info.versionName}.apk")
                                when (val res = AppUpdateChecker.downloadApk(
                                    apkUrl = s.info.apkUrl,
                                    destFile = apkFile,
                                    onProgress = { got, tot ->
                                        downloadedBytes = got
                                        totalBytes = tot
                                    }
                                )) {
                                    is AppResult.Success -> {
                                        onDismiss()
                                        FileShareHelper.installApk(context, res.data.absolutePath)
                                    }
                                    is AppResult.Failure -> {
                                        uiState = UpdateDialogState.Error(res.detail)
                                    }
                                }
                            }
                        }
                    ) {
                        Text(stringResource(R.string.update_download_install_action))
                    }
                }
                is UpdateDialogState.Error -> {
                    TextButton(onClick = { runCheck() }) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
                else -> {}
            }
        },
        dismissButton = {
            if (uiState !is UpdateDialogState.Downloading) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_close))
                }
            }
        }
    )
}
