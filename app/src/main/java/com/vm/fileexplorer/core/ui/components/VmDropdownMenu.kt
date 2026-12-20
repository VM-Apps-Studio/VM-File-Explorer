package com.vm.fileexplorer.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmGlass
import com.vm.fileexplorer.core.ui.theme.VmDimens

private class VmEdgeAlignedPopupPositionProvider(
    private val edgeMarginPx: Int,
    private val anchorGapPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val alignToRight = anchorBounds.center.x >= windowSize.width / 2
        val rawX = if (alignToRight) {
            windowSize.width - popupContentSize.width - edgeMarginPx
        } else {
            edgeMarginPx
        }
        val maxX = (windowSize.width - popupContentSize.width - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        val x = rawX.coerceIn(edgeMarginPx, maxX)

        val spaceBelow = windowSize.height - anchorBounds.bottom - anchorGapPx - edgeMarginPx
        val spaceAbove = anchorBounds.top - anchorGapPx - edgeMarginPx
        val rawY = if (popupContentSize.height <= spaceBelow || spaceBelow >= spaceAbove) {
            anchorBounds.bottom + anchorGapPx
        } else {
            anchorBounds.top - popupContentSize.height - anchorGapPx
        }
        val maxY = (windowSize.height - popupContentSize.height - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        val y = rawY.coerceIn(edgeMarginPx, maxY)

        return IntOffset(x, y)
    }
}

@Composable
fun VmDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER")
    offset: DpOffset = DpOffset(x = 0.dp, y = 4.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    if (!expanded) return
    val colors = LocalVmColors.current
    val density = LocalDensity.current
    val positionProvider = remember(density) {
        with(density) {
            VmEdgeAlignedPopupPositionProvider(
                edgeMarginPx = 12.dp.roundToPx(),
                anchorGapPx = 8.dp.roundToPx()
            )
        }
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true)
    ) {
        Surface(
            modifier = modifier
                .width(IntrinsicSize.Max)
                .widthIn(min = 224.dp, max = 264.dp)
                .heightIn(max = 420.dp),
            shape = RoundedCornerShape(16.dp),
            color = VmGlass.surfaceColor(colors),
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            border = VmGlass.borderStroke(colors)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                content = content
            )
        }
    }
}

@Composable
fun VmDropdownMenuItem(
    text: String,
    icon: ImageVector? = null,
    tint: Color = LocalVmColors.current.primary,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalVmColors.current
    val effectiveTint = if (isDestructive) colors.error else tint
    val textColor = if (isDestructive) colors.error else colors.textPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = VmDimens.space2 + 2.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VmDimens.space3)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(effectiveTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = effectiveTint,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
