package com.vm.fileexplorer.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class AccentTheme(
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color
) {
    BLUE(
        lightPrimary = Color(0xFF1F5FBF),
        lightOnPrimary = Color(0xFFFFFFFF),
        darkPrimary = Color(0xFF8AB4F8),
        darkOnPrimary = Color(0xFF0B1B33)
    ),
    TEAL(
        lightPrimary = Color(0xFF0F766E),
        lightOnPrimary = Color(0xFFFFFFFF),
        darkPrimary = Color(0xFF4FD1C0),
        darkOnPrimary = Color(0xFF04201C)
    ),
    GREEN(
        lightPrimary = Color(0xFF2E7D32),
        lightOnPrimary = Color(0xFFFFFFFF),
        darkPrimary = Color(0xFF8FD99A),
        darkOnPrimary = Color(0xFF06240E)
    ),
    PURPLE(
        lightPrimary = Color(0xFF6B46C1),
        lightOnPrimary = Color(0xFFFFFFFF),
        darkPrimary = Color(0xFFCBB6FF),
        darkOnPrimary = Color(0xFF25104F)
    ),
    SAFFRON(
        lightPrimary = Color(0xFFB54708),
        lightOnPrimary = Color(0xFFFFFFFF),
        darkPrimary = Color(0xFFFFB77A),
        darkOnPrimary = Color(0xFF3B1A00)
    ),
    ROSE(
        lightPrimary = Color(0xFFBE185D),
        lightOnPrimary = Color(0xFFFFFFFF),
        darkPrimary = Color(0xFFFFADCB),
        darkOnPrimary = Color(0xFF4A0A25)
    )
}

@Immutable
data class VmColorTokens(
    val primary: Color,
    val onPrimary: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val outline: Color,
    val outlineStrong: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val info: Color
)

object VmPalette {
    fun light(accent: AccentTheme): VmColorTokens = VmColorTokens(
        primary = accent.lightPrimary,
        onPrimary = accent.lightOnPrimary,
        background = Color(0xFFFAFAFC),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFEEF1F6),
        textPrimary = Color(0xFF1B1F27),
        textSecondary = Color(0xFF4A5361),
        outline = Color(0xFFC5CBD6),
        outlineStrong = Color(0xFF7A8494),
        success = Color(0xFF1B7F3B),
        warning = Color(0xFF8A5A00),
        error = Color(0xFFB3261E),
        info = Color(0xFF0B6BA8)
    )

    fun dark(accent: AccentTheme, amoled: Boolean = false): VmColorTokens = VmColorTokens(
        primary = accent.darkPrimary,
        onPrimary = accent.darkOnPrimary,
        background = if (amoled) Color(0xFF000000) else Color(0xFF0F1115),
        surface = if (amoled) Color(0xFF0D0F12) else Color(0xFF171A20),
        surfaceVariant = if (amoled) Color(0xFF181B22) else Color(0xFF222731),
        textPrimary = Color(0xFFE6E9EF),
        textSecondary = Color(0xFFA9B1BF),
        outline = Color(0xFF3A4150),
        outlineStrong = Color(0xFF7D8797),
        success = Color(0xFF7DD69A),
        warning = Color(0xFFF2C46D),
        error = Color(0xFFF2B8B5),
        info = Color(0xFF7FC4EE)
    )
}
