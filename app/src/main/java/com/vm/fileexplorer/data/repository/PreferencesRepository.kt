package com.vm.fileexplorer.data.repository

import com.vm.fileexplorer.core.ui.theme.AccentTheme
import com.vm.fileexplorer.core.ui.theme.AppLanguage
import com.vm.fileexplorer.core.ui.theme.TimeFormatOption
import com.vm.fileexplorer.core.ui.theme.TextSizeOption
import com.vm.fileexplorer.core.ui.theme.ThemeMode
import com.vm.fileexplorer.core.ui.theme.ThemePreferences
import com.vm.fileexplorer.data.filesystem.SortField
import com.vm.fileexplorer.data.filesystem.SortOrder
import com.vm.fileexplorer.data.filesystem.ViewMode
import com.vm.fileexplorer.data.local.ExplorerViewPrefs
import com.vm.fileexplorer.data.local.ThemePreferencesDataStore
import com.vm.fileexplorer.feature.explorer.VirtualGroup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class PreferencesRepository(private val dataStore: ThemePreferencesDataStore) {
    val themePreferences: Flow<ThemePreferences> = dataStore.preferencesFlow
    val folderColors: Flow<Map<String, String>> = dataStore.folderColorsFlow
    val pinnedPaths: Flow<Set<String>> = dataStore.pinnedPathsFlow
    val customOrders: Flow<Map<String, List<String>>> = dataStore.customOrdersFlow
    val virtualGroups: Flow<List<VirtualGroup>> = dataStore.virtualGroupsFlow

    private val _resetEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val resetEvents: SharedFlow<Unit> = _resetEvents.asSharedFlow()

    suspend fun getInitialPreferences(): ThemePreferences = dataStore.getCurrent()

    suspend fun setMode(mode: ThemeMode) = dataStore.setMode(mode)
    suspend fun setAccent(accent: AccentTheme) = dataStore.setAccent(accent)
    suspend fun setAmoled(enabled: Boolean) = dataStore.setAmoled(enabled)
    suspend fun setTextSize(option: TextSizeOption) = dataStore.setTextSize(option)
    suspend fun setLanguage(language: AppLanguage) = dataStore.setLanguage(language)
    suspend fun setTimeFormat(option: TimeFormatOption) = dataStore.setTimeFormat(option)
    suspend fun setAppLockPin(pin: String?) = dataStore.setAppLockPin(pin)
    suspend fun setPrivacyPin(pin: String?) = dataStore.setPrivacyPin(pin)
    suspend fun setFolderColor(path: String, colorId: String?) = dataStore.setFolderColor(path, colorId)
    suspend fun setPinnedPaths(paths: List<String>, pin: Boolean) = dataStore.setPinnedPaths(paths, pin)
    suspend fun setCustomOrder(parentPath: String, orderedPaths: List<String>) = dataStore.setCustomOrder(parentPath, orderedPaths)
    suspend fun getExplorerViewPrefs(): ExplorerViewPrefs = dataStore.getExplorerViewPrefs()
    suspend fun saveExplorerViewSettings(
        viewMode: ViewMode,
        sortField: SortField,
        sortOrder: SortOrder,
        showHidden: Boolean,
        sectionViewModes: Map<String, ViewMode> = emptyMap()
    ) = dataStore.saveExplorerViewSettings(viewMode, sortField, sortOrder, showHidden, sectionViewModes)
    suspend fun saveExplorerTabs(tabPaths: List<String>, activeTabIndex: Int) =
        dataStore.saveExplorerTabs(tabPaths, activeTabIndex)
    suspend fun saveExplorerDualPane(isDualPane: Boolean, secondaryPath: String) =
        dataStore.saveExplorerDualPane(isDualPane, secondaryPath)
    suspend fun saveVirtualGroups(groups: List<VirtualGroup>) = dataStore.saveVirtualGroups(groups)

    suspend fun resetToDefaults() {
        dataStore.resetToDefaults()
        _resetEvents.tryEmit(Unit)
    }
}
