package com.vm.fileexplorer.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vm.fileexplorer.core.ui.theme.AccentTheme
import com.vm.fileexplorer.core.ui.theme.AppLanguage
import com.vm.fileexplorer.core.ui.theme.TextSizeOption
import com.vm.fileexplorer.core.ui.theme.ThemeMode
import com.vm.fileexplorer.core.ui.theme.ThemePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "vm_theme_prefs")

class ThemePreferencesDataStore(private val context: Context) {

    private object Keys {
        val MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_theme")
        val AMOLED = booleanPreferencesKey("amoled_enabled")
        val TEXT_SIZE = stringPreferencesKey("text_size")
        val LANGUAGE = stringPreferencesKey("app_language")
        val APP_LOCK_HASH = stringPreferencesKey("app_lock_pin_hash")
    }

    val preferencesFlow: Flow<ThemePreferences> = context.themeDataStore.data.map { prefs ->
        prefs.toThemePreferences()
    }

    suspend fun getCurrent(): ThemePreferences = preferencesFlow.first()

    suspend fun setMode(mode: ThemeMode) {
        context.themeDataStore.edit { it[Keys.MODE] = mode.name }
    }

    suspend fun setAccent(accent: AccentTheme) {
        context.themeDataStore.edit { it[Keys.ACCENT] = accent.name }
    }

    suspend fun setAmoled(enabled: Boolean) {
        context.themeDataStore.edit { it[Keys.AMOLED] = enabled }
    }

    suspend fun setTextSize(option: TextSizeOption) {
        context.themeDataStore.edit { it[Keys.TEXT_SIZE] = option.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.themeDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setAppLockPin(pin: String?) {
        context.themeDataStore.edit { prefs ->
            if (pin.isNullOrEmpty()) prefs.remove(Keys.APP_LOCK_HASH)
            else prefs[Keys.APP_LOCK_HASH] = hashPin(pin)
        }
    }

    companion object {
        fun hashPin(pin: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            return md.digest(pin.toByteArray()).joinToString("") { "%02x".format(it) }
        }
    }

    suspend fun resetToDefaults() {
        context.themeDataStore.edit { it.clear() }
    }

    private fun Preferences.toThemePreferences(): ThemePreferences {
        val mode = this[Keys.MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM
        val accent = this[Keys.ACCENT]?.let { runCatching { AccentTheme.valueOf(it) }.getOrNull() }
            ?: AccentTheme.BLUE
        val amoled = this[Keys.AMOLED] ?: false
        val textSize = this[Keys.TEXT_SIZE]?.let { runCatching { TextSizeOption.valueOf(it) }.getOrNull() }
            ?: TextSizeOption.DEFAULT
        val language = this[Keys.LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
            ?: AppLanguage.SYSTEM
        val appLockPinHash = this[Keys.APP_LOCK_HASH].orEmpty()
        return ThemePreferences(
            mode = mode,
            accent = accent,
            amoled = amoled,
            textSize = textSize,
            language = language,
            appLockPinHash = appLockPinHash
        )
    }
}
