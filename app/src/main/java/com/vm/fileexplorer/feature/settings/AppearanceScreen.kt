package com.vm.fileexplorer.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vm.fileexplorer.BuildConfig
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.components.VmSoftTextField
import com.vm.fileexplorer.core.ui.theme.AccentTheme
import com.vm.fileexplorer.core.ui.theme.AppLanguage
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.TextSizeOption
import com.vm.fileexplorer.core.ui.theme.ThemeMode
import com.vm.fileexplorer.core.ui.theme.ThemePreferences
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmFileExplorerTheme
import com.vm.fileexplorer.core.ui.theme.VmShapes
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    viewModel: AppearanceViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalVmColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showResetConfirm by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    val resetDoneMsg = stringResource(R.string.settings_reset_done)

    val segmentedColors = SegmentedButtonDefaults.colors(
        activeContainerColor = colors.primary.copy(alpha = 0.14f),
        activeContentColor = colors.primary,
        activeBorderColor = colors.primary.copy(alpha = 0.45f),
        inactiveContainerColor = colors.surfaceVariant.copy(alpha = 0.45f),
        inactiveContentColor = colors.textSecondary,
        inactiveBorderColor = colors.outline.copy(alpha = 0.45f)
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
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
                    containerColor = colors.background,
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
                .navigationBarsPadding()
                .padding(horizontal = VmDimens.screenHorizontal, vertical = VmDimens.space3),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = VmDimens.maxContentWidth)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(VmDimens.space5)
            ) {
                // Category 1: Appearance (Theme Mode + AMOLED + Accent Color + Live Preview)
                SettingsCategoryGroup(title = stringResource(R.string.settings_category_appearance)) {
                    // Theme Mode
                    Column(modifier = Modifier.padding(VmDimens.cardPadding)) {
                        Text(
                            text = stringResource(R.string.appearance_section_mode),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(VmDimens.space3))
                        val modes = listOf(
                            ThemeMode.SYSTEM to R.string.appearance_mode_system,
                            ThemeMode.LIGHT to R.string.appearance_mode_light,
                            ThemeMode.DARK to R.string.appearance_mode_dark
                        )
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(VmDimens.buttonHeight)
                        ) {
                            modes.forEachIndexed { index, (mode, labelRes) ->
                                SegmentedButton(
                                    selected = prefs.mode == mode,
                                    onClick = { viewModel.onModeSelected(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                                    colors = segmentedColors
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(VmDimens.space3))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(VmShapes.small)
                                .clickable { viewModel.onAmoledToggled(!prefs.amoled) }
                                .padding(vertical = VmDimens.space1),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = VmDimens.space3)) {
                                Text(
                                    text = stringResource(R.string.appearance_amoled_title),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.appearance_amoled_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = prefs.amoled,
                                onCheckedChange = viewModel::onAmoledToggled
                            )
                        }
                    }

                    GroupDivider()

                    // Circular Accent Color Swatches (zero nested card borders)
                    Column(modifier = Modifier.padding(VmDimens.cardPadding)) {
                        Text(
                            text = stringResource(R.string.appearance_section_accent),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(VmDimens.space3))
                        val accents = listOf(
                            AccentTheme.BLUE to R.string.accent_blue,
                            AccentTheme.TEAL to R.string.accent_teal,
                            AccentTheme.GREEN to R.string.accent_green,
                            AccentTheme.PURPLE to R.string.accent_purple,
                            AccentTheme.SAFFRON to R.string.accent_saffron,
                            AccentTheme.ROSE to R.string.accent_rose
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space3)) {
                            accents.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    rowItems.forEach { (accent, labelRes) ->
                                        AccentSwatchItem(
                                            accent = accent,
                                            label = stringResource(labelRes),
                                            selected = prefs.accent == accent,
                                            onClick = { viewModel.onAccentSelected(accent) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    GroupDivider()

                    // Compact Borderless Live Preview
                    Column(modifier = Modifier.padding(VmDimens.cardPadding)) {
                        Text(
                            text = stringResource(R.string.appearance_section_preview),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(VmDimens.space3))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
                        ) {
                            ThemePreviewCard(
                                label = stringResource(R.string.preview_light_label),
                                preferences = prefs,
                                forceDark = false,
                                modifier = Modifier.weight(1f)
                            )
                            ThemePreviewCard(
                                label = stringResource(R.string.preview_dark_label),
                                preferences = prefs,
                                forceDark = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Category 2: Display & Language (Text Size + Language)
                SettingsCategoryGroup(title = stringResource(R.string.settings_category_display)) {
                    Column(modifier = Modifier.padding(VmDimens.cardPadding)) {
                        Text(
                            text = stringResource(R.string.appearance_section_text_size),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(VmDimens.space3))
                        val sizes = listOf(
                            TextSizeOption.SMALL to R.string.text_size_small,
                            TextSizeOption.DEFAULT to R.string.text_size_default,
                            TextSizeOption.LARGE to R.string.text_size_large
                        )
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(VmDimens.buttonHeight)
                        ) {
                            sizes.forEachIndexed { index, (option, labelRes) ->
                                SegmentedButton(
                                    selected = prefs.textSize == option,
                                    onClick = { viewModel.onTextSizeSelected(option) },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = sizes.size),
                                    colors = segmentedColors
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(VmDimens.space2))
                        Text(
                            text = stringResource(R.string.text_size_preview_sample),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }

                    GroupDivider()

                    Column(modifier = Modifier.padding(VmDimens.cardPadding)) {
                        Text(
                            text = stringResource(R.string.appearance_section_language),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(VmDimens.space3))
                        val languages = listOf(
                            AppLanguage.SYSTEM to R.string.language_system,
                            AppLanguage.ENGLISH to R.string.language_english,
                            AppLanguage.HINDI to R.string.language_hindi
                        )
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(VmDimens.buttonHeight)
                        ) {
                            languages.forEachIndexed { index, (lang, labelRes) ->
                                SegmentedButton(
                                    selected = prefs.language == lang,
                                    onClick = { viewModel.onLanguageSelected(lang) },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = languages.size),
                                    colors = segmentedColors
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Category 3: Security (App Lock)
                SettingsCategoryGroup(title = stringResource(R.string.settings_category_security)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (!prefs.isAppLockEnabled) {
                                    showPinDialog = true
                                } else {
                                    viewModel.onSetAppLockPin(null)
                                }
                            }
                            .padding(VmDimens.cardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = VmDimens.space3)) {
                            Text(
                                text = stringResource(R.string.applock_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(
                                    if (prefs.isAppLockEnabled) R.string.applock_subtitle_on
                                    else R.string.applock_subtitle_off
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = prefs.isAppLockEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    showPinDialog = true
                                } else {
                                    viewModel.onSetAppLockPin(null)
                                }
                            }
                        )
                    }
                }

                // Category 4: About
                SettingsCategoryGroup(title = stringResource(R.string.settings_section_about)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(VmDimens.cardPadding),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.settings_version_label, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }

                // Reset to default
                OutlinedButton(
                    onClick = { showResetConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(VmDimens.buttonHeight),
                    shape = VmShapes.medium
                ) {
                    Icon(imageVector = Icons.Outlined.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.padding(start = VmDimens.space2))
                    Text(
                        text = stringResource(R.string.action_reset_defaults),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(modifier = Modifier.height(VmDimens.space3))
            }

            if (showPinDialog) {
                var pinInput by remember { mutableStateOf("") }
                var pinError by remember { mutableStateOf(false) }
                AlertDialog(
                    onDismissRequest = { showPinDialog = false },
                    title = { Text(stringResource(R.string.applock_set_pin_title)) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                            VmSoftTextField(
                                value = pinInput,
                                onValueChange = { v ->
                                    if (v.length <= 4 && v.all { it.isDigit() }) {
                                        pinInput = v
                                        pinError = false
                                    }
                                },
                                placeholder = stringResource(R.string.applock_pin_hint),
                                leadingIcon = Icons.Outlined.Lock,
                                isPassword = true,
                                isError = pinError,
                                autoFocus = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                            )
                            if (pinError) {
                                Text(
                                    text = stringResource(R.string.applock_pin_error),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.error
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            if (pinInput.length == 4) {
                                viewModel.onSetAppLockPin(pinInput)
                                showPinDialog = false
                            } else {
                                pinError = true
                            }
                        }) {
                            Text(stringResource(R.string.action_save))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showPinDialog = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }
                )
            }

            if (showResetConfirm) {
                AlertDialog(
                    onDismissRequest = { showResetConfirm = false },
                    title = { Text(stringResource(R.string.settings_reset_confirm_title)) },
                    text = { Text(stringResource(R.string.settings_reset_confirm_body)) },
                    confirmButton = {
                        Button(onClick = {
                            showResetConfirm = false
                            viewModel.onResetDefaults()
                            scope.launch { snackbarHostState.showSnackbar(resetDoneMsg) }
                        }) {
                            Text(stringResource(R.string.action_confirm))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showResetConfirm = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SettingsCategoryGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalVmColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = colors.primary,
            modifier = Modifier.padding(start = VmDimens.space2, bottom = VmDimens.space2)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = VmShapes.medium,
            color = colors.surface
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun GroupDivider() {
    val colors = LocalVmColors.current
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = VmDimens.cardPadding),
        thickness = 0.5.dp,
        color = colors.outline.copy(alpha = 0.4f)
    )
}

@Composable
private fun AccentSwatchItem(
    accent: AccentTheme,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    val cd = if (selected) {
        stringResource(R.string.accent_selected_cd, label)
    } else {
        stringResource(R.string.accent_unselected_cd, label)
    }

    Column(
        modifier = modifier
            .clip(VmShapes.small)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = cd }
            .padding(vertical = VmDimens.space2, horizontal = VmDimens.space1),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .then(
                    if (selected) {
                        Modifier.border(width = 2.dp, color = colors.primary, shape = CircleShape)
                    } else {
                        Modifier
                    }
                )
                .padding(3.dp)
                .clip(CircleShape)
                .background(accent.lightPrimary),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = accent.lightOnPrimary,
                    modifier = Modifier.size(VmDimens.iconCompact)
                )
            }
        }
        Spacer(modifier = Modifier.height(VmDimens.space1))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.primary else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ThemePreviewCard(
    label: String,
    preferences: ThemePreferences,
    forceDark: Boolean,
    modifier: Modifier = Modifier
) {
    VmFileExplorerTheme(
        preferences = preferences,
        forceDark = forceDark,
        updateSystemBars = false
    ) {
        val c = LocalVmColors.current
        Surface(
            modifier = modifier,
            shape = VmShapes.medium,
            color = c.background
        ) {
            Column(modifier = Modifier.padding(VmDimens.space3)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = c.primary
                )
                Spacer(modifier = Modifier.height(VmDimens.space2))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(VmShapes.small)
                        .background(c.surfaceVariant)
                        .padding(VmDimens.space2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = c.textSecondary,
                        modifier = Modifier.size(VmDimens.iconCompact)
                    )
                    Spacer(modifier = Modifier.padding(start = VmDimens.space1))
                    Text(
                        text = stringResource(R.string.preview_input_placeholder),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(VmDimens.space2))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = c.primary,
                        modifier = Modifier.size(VmDimens.iconCompact)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.preview_card_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.preview_card_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(VmDimens.space2))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                text = stringResource(R.string.preview_chip_label),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                    Button(
                        onClick = {},
                        contentPadding = PaddingValues(horizontal = VmDimens.space3, vertical = VmDimens.space1)
                    ) {
                        Text(
                            text = stringResource(R.string.preview_button_label),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
