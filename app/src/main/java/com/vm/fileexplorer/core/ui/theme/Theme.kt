package com.vm.fileexplorer.core.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.vm.fileexplorer.core.ui.components.FileFormatters

enum class TimeFormatOption { HOUR_12, HOUR_24 }

enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    ENGLISH("en"),
    HINDI("hi")
}

@Immutable
data class ThemePreferences(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentTheme = AccentTheme.BLUE,
    val amoled: Boolean = false,
    val textSize: TextSizeOption = TextSizeOption.DEFAULT,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val timeFormat: TimeFormatOption = TimeFormatOption.HOUR_12,
    val appLockPinHash: String = "",
    val privacyPinHash: String = ""
) {
    val isAppLockEnabled: Boolean get() = appLockPinHash.isNotEmpty()
    val isPrivacyPinSet: Boolean get() = privacyPinHash.isNotEmpty()
}

val LocalVmColors = staticCompositionLocalOf { VmPalette.light(AccentTheme.BLUE) }

private fun VmColorTokens.toMaterialLightScheme(): ColorScheme = lightColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primary.copy(alpha = 0.14f),
    onPrimaryContainer = primary,
    secondary = primary,
    onSecondary = onPrimary,
    secondaryContainer = primary.copy(alpha = 0.14f),
    onSecondaryContainer = primary,
    background = background,
    onBackground = textPrimary,
    surface = surface,
    onSurface = textPrimary,
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = textSecondary,
    surfaceContainerLowest = background,
    surfaceContainerLow = surface,
    surfaceContainer = surface,
    surfaceContainerHigh = surface,
    surfaceContainerHighest = surfaceVariant,
    outline = outlineStrong,
    outlineVariant = outline,
    error = error,
    onError = onPrimary
)

private fun VmColorTokens.toMaterialDarkScheme(): ColorScheme = darkColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primary.copy(alpha = 0.18f),
    onPrimaryContainer = primary,
    secondary = primary,
    onSecondary = onPrimary,
    secondaryContainer = primary.copy(alpha = 0.18f),
    onSecondaryContainer = primary,
    background = background,
    onBackground = textPrimary,
    surface = surface,
    onSurface = textPrimary,
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = textSecondary,
    surfaceContainerLowest = background,
    surfaceContainerLow = surface,
    surfaceContainer = surface,
    surfaceContainerHigh = surface,
    surfaceContainerHighest = surfaceVariant,
    outline = outlineStrong,
    outlineVariant = outline,
    error = error,
    onError = onPrimary
)

@Composable
fun VmFileExplorerTheme(
    preferences: ThemePreferences,
    forceDark: Boolean? = null,
    updateSystemBars: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = forceDark ?: when (preferences.mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val tokens = if (useDark) {
        VmPalette.dark(preferences.accent, amoled = preferences.amoled)
    } else {
        VmPalette.light(preferences.accent)
    }

    val colorScheme = if (useDark) {
        tokens.toMaterialDarkScheme()
    } else {
        tokens.toMaterialLightScheme()
    }

    if (updateSystemBars) {
        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as? Activity)?.window ?: return@SideEffect
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    FileFormatters.use24Hour = (preferences.timeFormat == TimeFormatOption.HOUR_24)

    val locales = LocalConfiguration.current.locales
    val isDevanagari = !locales.isEmpty && locales[0].language == "hi"

    CompositionLocalProvider(LocalVmColors provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildVmTypography(
                textSize = preferences.textSize,
                isDevanagari = isDevanagari
            ),
            shapes = VmShapes,
            content = content
        )
    }
}
