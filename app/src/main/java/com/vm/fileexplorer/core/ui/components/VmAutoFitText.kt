package com.vm.fileexplorer.core.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isUnspecified
import androidx.compose.ui.unit.sp

/**
 * Bounded Auto-Fit single-line text: smoothly scales down from 100% to [minScale] (default 86%)
 * when horizontal space is tight, preventing ugly wrapping or premature clipping while
 * preserving visual harmony across the UI.
 */
@Composable
fun VmAutoFitText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
    minScale: Float = 0.86f
) {
    val baseFontSize: TextUnit = if (style.fontSize.isUnspecified) 14.sp else style.fontSize
    var scale by remember(text, baseFontSize) { mutableFloatStateOf(1f) }
    val scaledStyle = style.copy(
        fontSize = (baseFontSize.value * scale).sp,
        fontWeight = fontWeight ?: style.fontWeight
    )

    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = scaledStyle,
        textAlign = textAlign,
        maxLines = maxLines,
        softWrap = maxLines > 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result ->
            if ((result.didOverflowWidth || result.hasVisualOverflow) && scale > minScale) {
                scale = (scale - 0.07f).coerceAtLeast(minScale)
            }
        }
    )
}
