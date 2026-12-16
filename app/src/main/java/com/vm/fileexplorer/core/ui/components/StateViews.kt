package com.vm.fileexplorer.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.ThemePreferences
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmFileExplorerTheme

@Composable
fun LoadingStateView(
    message: String = stringResource(R.string.state_loading),
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(VmDimens.space6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = colors.primary)
        Spacer(modifier = Modifier.height(VmDimens.space4))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun EmptyStateView(
    message: String = stringResource(R.string.state_empty_folder),
    icon: ImageVector = Icons.Outlined.FolderOpen,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(VmDimens.space6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(VmDimens.space12)
        )
        Spacer(modifier = Modifier.height(VmDimens.space3))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ErrorStateView(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(VmDimens.space6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = colors.error,
            modifier = Modifier.size(VmDimens.space12)
        )
        Spacer(modifier = Modifier.height(VmDimens.space3))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = VmDimens.maxContentWidth)
        )
        Spacer(modifier = Modifier.height(VmDimens.space4))
        FilledTonalButton(
            onClick = onRetry,
            modifier = Modifier.height(VmDimens.buttonHeight)
        ) {
            Text(text = stringResource(R.string.action_retry))
        }
    }
}

@Composable
fun PermissionRequiredView(
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(VmDimens.space6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.FolderOff,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(VmDimens.space12)
        )
        Spacer(modifier = Modifier.height(VmDimens.space4))
        Text(
            text = stringResource(R.string.permission_storage_title),
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(VmDimens.space2))
        Text(
            text = stringResource(R.string.permission_storage_rationale),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = VmDimens.maxContentWidth)
        )
        Spacer(modifier = Modifier.height(VmDimens.space5))
        Button(
            onClick = onGrantClick,
            modifier = Modifier.height(VmDimens.buttonHeight)
        ) {
            Icon(imageVector = Icons.Outlined.LockOpen, contentDescription = null)
            Spacer(modifier = Modifier.padding(start = VmDimens.space2))
            Text(text = stringResource(R.string.action_grant_permission))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PermissionRequiredPreview() {
    VmFileExplorerTheme(preferences = ThemePreferences()) {
        PermissionRequiredView(onGrantClick = {})
    }
}
