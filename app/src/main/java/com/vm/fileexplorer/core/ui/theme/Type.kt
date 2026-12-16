package com.vm.fileexplorer.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

enum class TextSizeOption(val scale: Float) {
    SMALL(0.90f),
    DEFAULT(1.00f),
    LARGE(1.15f)
}

@Suppress("DEPRECATION")
private val vmPlatformStyle = PlatformTextStyle(includeFontPadding = false)

private val vmLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

private fun vmStyle(
    fontSizeSp: Float,
    lineHeightSp: Float,
    fontWeight: FontWeight,
    sizeScale: Float,
    opticalScale: Float
): TextStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = fontWeight,
    fontSize = (fontSizeSp * sizeScale * opticalScale).sp,
    lineHeight = (lineHeightSp * sizeScale).sp,
    platformStyle = vmPlatformStyle,
    lineHeightStyle = vmLineHeightStyle
)

fun buildVmTypography(
    textSize: TextSizeOption,
    isDevanagari: Boolean = false
): Typography {
    val s = textSize.scale
    val opt = if (isDevanagari) 0.94f else 1.00f
    return Typography(
        headlineMedium = vmStyle(28f, 36f, FontWeight.SemiBold, s, opt),
        headlineSmall = vmStyle(24f, 32f, FontWeight.SemiBold, s, opt),
        titleLarge = vmStyle(22f, 30f, FontWeight.SemiBold, s, opt),
        titleMedium = vmStyle(18f, 25f, FontWeight.SemiBold, s, opt),
        titleSmall = vmStyle(16f, 23f, FontWeight.SemiBold, s, opt),
        bodyLarge = vmStyle(15.5f, 23f, FontWeight.Normal, s, opt),
        bodyMedium = vmStyle(14f, 21f, FontWeight.Normal, s, opt),
        bodySmall = vmStyle(12.5f, 18f, FontWeight.Normal, s, opt),
        labelLarge = vmStyle(14.5f, 20f, FontWeight.SemiBold, s, opt),
        labelMedium = vmStyle(12.5f, 17f, FontWeight.Medium, s, opt),
        labelSmall = vmStyle(11.5f, 16f, FontWeight.Medium, s, opt)
    )
}
