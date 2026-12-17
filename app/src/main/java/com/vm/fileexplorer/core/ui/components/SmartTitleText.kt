package com.vm.fileexplorer.core.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Single-line title that sits calmly when short and performs a gentle
 * ping-pong auto-scroll with soft edge fades when overflowing.
 *
 * Touch-to-pause: pressing or dragging immediately yields to manual
 * horizontal scrolling; auto-scroll resumes after a brief idle pause.
 * Respects system Animator Duration Scale (reduced motion).
 */
@Composable
fun SmartAutoScrollTitle(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var isTouching by remember { mutableStateOf(false) }

    val animationsEnabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        }.getOrDefault(true)
    }

    val fadePx = with(LocalDensity.current) { 20.dp.toPx() }

    LaunchedEffect(text) {
        scrollState.scrollTo(0)
    }

    LaunchedEffect(text, scrollState.maxValue, isTouching, scrollState.isScrollInProgress, animationsEnabled) {
        if (!animationsEnabled || scrollState.maxValue <= 0) return@LaunchedEffect
        if (isTouching || scrollState.isScrollInProgress) return@LaunchedEffect

        // Calm initial/resume pause so the user can read or inspect naturally
        delay(2200)
        while (!isTouching && !scrollState.isScrollInProgress && scrollState.maxValue > 0) {
            val max = scrollState.maxValue
            // ~32px per dp-scaled readable speed: clamped so short and long titles both feel calm
            val toEndDuration = (max * 14).coerceIn(1400, 12000)
            scrollState.animateScrollTo(
                value = max,
                animationSpec = tween(durationMillis = toEndDuration, easing = LinearEasing)
            )
            delay(1200)
            val toStartDuration = (max * 9).coerceIn(900, 7000)
            scrollState.animateScrollTo(
                value = 0,
                animationSpec = tween(durationMillis = toStartDuration, easing = LinearEasing)
            )
            delay(1800)
        }
    }

    val showFade = scrollState.maxValue > 0

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (showFade) {
                    Modifier
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            val leftAlpha = if (scrollState.value > 0) 0f else 1f
                            val rightAlpha = if (scrollState.value < scrollState.maxValue) 0f else 1f
                            if (leftAlpha == 0f || rightAlpha == 0f) {
                                val startFrac = (fadePx / size.width.coerceAtLeast(1f)).coerceIn(0.01f, 0.2f)
                                val endFrac = (1f - startFrac).coerceIn(0.8f, 0.99f)
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0f to Color.Black.copy(alpha = leftAlpha),
                                        startFrac to Color.Black,
                                        endFrac to Color.Black,
                                        1f to Color.Black.copy(alpha = rightAlpha)
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                        }
                } else {
                    Modifier
                }
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isTouching = true
                    do {
                        val event = awaitPointerEvent()
                    } while (event.changes.any { it.pressed })
                    isTouching = false
                }
            }
            .horizontalScroll(scrollState)
    ) {
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Truncates long file or folder names in the middle so both the recognizable
 * start and the trailing suffix / file extension remain visible.
 *
 * Examples:
 * - "Ch08_Digital_Financial_Tools_2026_Final.docx" -> "Ch08_Digital_Fin…Final.docx"
 * - "My_Very_Long_Project_Folder_Backup_2026" -> "My_Very_Long_Pr…Backup_2026"
 */
fun smartMiddleEllipsize(
    name: String,
    maxChars: Int = 34,
    isDirectory: Boolean = false
): String {
    if (name.length <= maxChars || maxChars < 10) return name
    val ellipsis = "…"

    if (!isDirectory) {
        val dotIdx = name.lastIndexOf('.')
        val hasExtension = dotIdx > 0 && dotIdx < name.length - 1 && (name.length - dotIdx) <= 10
        if (hasExtension) {
            val ext = name.substring(dotIdx) // includes '.'
            val base = name.substring(0, dotIdx)
            val tailBaseKeep = minOf(6, (base.length / 4).coerceAtLeast(3))
            val available = maxChars - ext.length - ellipsis.length - tailBaseKeep
            if (available >= 6) {
                val head = base.take(available)
                val tail = base.takeLast(tailBaseKeep)
                return "$head$ellipsis$tail$ext"
            }
            val headOnly = (maxChars - ext.length - ellipsis.length).coerceAtLeast(4)
            return "${base.take(headOnly)}$ellipsis$ext"
        }
    }

    val keepTail = ((maxChars - 1) * 0.35f).toInt().coerceIn(4, 12)
    val keepHead = (maxChars - keepTail - ellipsis.length).coerceAtLeast(4)
    return "${name.take(keepHead)}$ellipsis${name.takeLast(keepTail)}"
}
