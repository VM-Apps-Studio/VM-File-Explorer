package com.vm.fileexplorer.data.repository

import com.vm.fileexplorer.core.ui.theme.AccentTheme
import com.vm.fileexplorer.core.ui.theme.AppLanguage
import com.vm.fileexplorer.core.ui.theme.TextSizeOption
import com.vm.fileexplorer.core.ui.theme.ThemeMode
import com.vm.fileexplorer.core.ui.theme.ThemePreferences
import com.vm.fileexplorer.data.local.ThemePreferencesDataStore
import kotlinx.coroutines.flow.Flow

class PreferencesRepository(private val dataStore: ThemePreferencesDataStore) {
    val themePreferences: Flow<ThemePreferences> = dataStore.preferencesFlow

    suspend fun getInitialPreferences(): ThemePreferences = dataStore.getCurrent()

    suspend fun setMode(mode: ThemeMode) = dataStore.setMode(mode)
    suspend fun setAccent(accent: AccentTheme) = dataStore.setAccent(accent)
    suspend fun setAmoled(enabled: Boolean) = dataStore.setAmoled(enabled)
    suspend fun setTextSize(option: TextSizeOption) = dataStore.setTextSize(option)
    suspend fun setLanguage(language: AppLanguage) = dataStore.setLanguage(language)
    suspend fun setAppLockPin(pin: String?) = dataStore.setAppLockPin(pin)
    suspend fun resetToDefaults() = dataStore.resetToDefaults()
}
