package com.vm.fileexplorer.core.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

object VmGlass {
    fun isDark(colors: VmColorTokens): Boolean = colors.background.luminance() < 0.5f

    /** Subtle frosted-glass surface for floating overlays (menus, sheets, dialogs, drawers). */
    fun surfaceColor(colors: VmColorTokens, isElevated: Boolean = true): Color {
        val alpha = when {
            isDark(colors) && isElevated -> 0.89f
            isDark(colors) -> 0.92f
            isElevated -> 0.93f
            else -> 0.95f
        }
        return colors.surface.copy(alpha = alpha)
    }

    /** Crisp hairline border giving translucent cards a clean glass edge. */
    fun borderStroke(colors: VmColorTokens, widthDp: Float = 0.8f): BorderStroke {
        val edgeColor = if (isDark(colors)) {
            Color.White.copy(alpha = 0.14f)
        } else {
            colors.outline.copy(alpha = 0.48f)
        }
        return BorderStroke(widthDp.dp, edgeColor)
    }

    /** Lighter, modern backdrop scrim so background context stays softly visible. */
    fun scrimColor(): Color = Color.Black.copy(alpha = 0.28f)
}
