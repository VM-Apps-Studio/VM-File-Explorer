package com.vm.fileexplorer.feature.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.vm.fileexplorer.core.ui.components.VmSwitch
import com.vm.fileexplorer.core.ui.components.VmSoftTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmShapes
import com.vm.fileexplorer.core.ui.theme.VmGlass
import androidx.compose.foundation.shape.RoundedCornerShape

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ComponentGalleryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    var searchQuery by remember { mutableStateOf("") }
    var folderName by remember { mutableStateOf("Documents/Work") }
    var switchChecked by remember { mutableStateOf(true) }
    var checkboxChecked by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.gallery_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surface,
                    titleContentColor = colors.textPrimary,
                    navigationIconContentColor = colors.textPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = VmDimens.screenHorizontal, vertical = VmDimens.space4),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = VmDimens.maxContentWidth)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(VmDimens.sectionGap)
            ) {
                Text(
                    text = stringResource(R.string.gallery_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )

                // Buttons
                GalleryCard(title = stringResource(R.string.gallery_section_buttons)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(VmDimens.space2),
                        verticalArrangement = Arrangement.spacedBy(VmDimens.space2)
                    ) {
                        Button(onClick = {}) { Text(stringResource(R.string.gallery_btn_primary)) }
                        FilledTonalButton(onClick = {}) { Text(stringResource(R.string.gallery_btn_secondary)) }
                        TextButton(onClick = {}) { Text(stringResource(R.string.gallery_btn_text)) }
                        Button(onClick = {}, enabled = false) { Text(stringResource(R.string.gallery_btn_disabled)) }
                    }
                    Spacer(modifier = Modifier.height(VmDimens.space3))
                    FilledTonalButton(onClick = { showConfirmDialog = true }) {
                        Text(stringResource(R.string.gallery_dialog_trigger))
                    }
                }

                // Inputs
                GalleryCard(title = stringResource(R.string.gallery_section_inputs)) {
                    VmSoftTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = stringResource(R.string.gallery_search_label),
                        leadingIcon = Icons.Outlined.Search,
                        shape = VmShapes.large
                    )
                    Spacer(modifier = Modifier.height(VmDimens.space3))
                    val hasSlash = folderName.contains("/")
                    VmSoftTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        placeholder = stringResource(R.string.gallery_text_label),
                        isError = hasSlash
                    )
                    if (hasSlash) {
                        Spacer(modifier = Modifier.height(VmDimens.space1))
                        Text(
                            text = stringResource(R.string.gallery_text_error),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.error
                        )
                    }
                    Spacer(modifier = Modifier.height(VmDimens.space2))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.gallery_switch_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary
                        )
                        VmSwitch(checked = switchChecked, onCheckedChange = { switchChecked = it })
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(VmShapes.small)
                            .clickable { checkboxChecked = !checkboxChecked }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    if (checkboxChecked) colors.primary
                                    else colors.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (checkboxChecked) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.gallery_checkbox_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary
                        )
                    }
                }

                // Status badges (never color-only: icon + text)
                GalleryCard(title = stringResource(R.string.gallery_section_status)) {
                    Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                        StatusRow(Icons.Outlined.CheckCircle, stringResource(R.string.gallery_status_success), colors.success)
                        StatusRow(Icons.Outlined.WarningAmber, stringResource(R.string.gallery_status_warning), colors.warning)
                        StatusRow(Icons.Outlined.ErrorOutline, stringResource(R.string.gallery_status_error), colors.error)
                        StatusRow(Icons.Outlined.Info, stringResource(R.string.gallery_status_info), colors.info)
                    }
                }

                // States
                GalleryCard(title = stringResource(R.string.gallery_section_states)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(VmDimens.iconDefault))
                        Text(
                            text = stringResource(R.string.gallery_state_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(VmDimens.space3))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = colors.textSecondary
                        )
                        Text(
                            text = stringResource(R.string.gallery_state_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
        containerColor = VmGlass.surfaceColor(LocalVmColors.current),
        shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.gallery_dialog_title)) },
            text = { Text(stringResource(R.string.gallery_dialog_body)) },
            confirmButton = {
                Button(onClick = { showConfirmDialog = false }) {
                    Text(stringResource(R.string.gallery_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text(stringResource(R.string.gallery_dialog_cancel))
                }
            }
        )
    }
}

@Composable
private fun GalleryCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = LocalVmColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = VmShapes.medium,
        colors = CardDefaults.cardColors(containerColor = colors.surface)
    ) {
        Column(modifier = Modifier.padding(VmDimens.cardPadding)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(VmDimens.space3))
            content()
        }
    }
}

@Composable
private fun StatusRow(
    icon: ImageVector,
    label: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(VmDimens.iconCompact))
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = tint)
    }
}
