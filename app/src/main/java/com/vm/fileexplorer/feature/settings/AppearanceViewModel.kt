package com.vm.fileexplorer.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vm.fileexplorer.core.ui.theme.AccentTheme
import com.vm.fileexplorer.core.ui.theme.AppLanguage
import com.vm.fileexplorer.core.ui.theme.TimeFormatOption
import com.vm.fileexplorer.core.ui.theme.TextSizeOption
import com.vm.fileexplorer.core.ui.theme.ThemeMode
import com.vm.fileexplorer.core.ui.theme.ThemePreferences
import com.vm.fileexplorer.data.repository.PreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppearanceViewModel(
    private val repository: PreferencesRepository
) : ViewModel() {

    val uiState: StateFlow<ThemePreferences> = repository.themePreferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ThemePreferences()
        )

    fun onModeSelected(mode: ThemeMode) {
        viewModelScope.launch { repository.setMode(mode) }
    }

    fun onAccentSelected(accent: AccentTheme) {
        viewModelScope.launch { repository.setAccent(accent) }
    }

    fun onAmoledToggled(enabled: Boolean) {
        viewModelScope.launch { repository.setAmoled(enabled) }
    }

    fun onTextSizeSelected(option: TextSizeOption) {
        viewModelScope.launch { repository.setTextSize(option) }
    }

    fun onLanguageSelected(language: AppLanguage) {
        viewModelScope.launch { repository.setLanguage(language) }
    }

    fun onTimeFormatSelected(option: TimeFormatOption) {
        viewModelScope.launch { repository.setTimeFormat(option) }
    }

    fun onSetAppLockPin(pin: String?) {
        viewModelScope.launch { repository.setAppLockPin(pin) }
    }

    fun onResetDefaults() {
        viewModelScope.launch { repository.resetToDefaults() }
    }

    companion object {
        fun factory(repository: PreferencesRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AppearanceViewModel(repository) as T
                }
            }
    }
}
