package com.vm.fileexplorer.feature.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmColorTokens
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmShapes
import kotlinx.coroutines.delay

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class CodeBlock(val code: String, val language: String = "") : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Bullet(val marker: String, val text: String) : MdBlock
    data object Divider : MdBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data class Paragraph(val text: String) : MdBlock
}

@Composable
fun MarkdownRenderer(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColors.current
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(VmDimens.space3)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.headlineMedium
                        2 -> MaterialTheme.typography.titleLarge
                        3 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    Text(
                        text = renderInlineMarkdown(block.text, colors),
                        style = style,
                        color = colors.textPrimary
                    )
                    if (block.level <= 2) {
                        HorizontalDivider(color = colors.outline)
                    }
                }
                is MdBlock.CodeBlock -> {
                    MarkdownCodeBlock(
                        code = block.code,
                        language = block.language
                    )
                }
                is MdBlock.Table -> {
                    MarkdownTableBlock(
                        headers = block.headers,
                        rows = block.rows
                    )
                }
                is MdBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(VmDimens.space1)
                                .fillMaxHeight()
                                .background(colors.primary)
                        )
                        Spacer(modifier = Modifier.width(VmDimens.space3))
                        Text(
                            text = renderInlineMarkdown(block.text, colors),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
                is MdBlock.Bullet -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
                    ) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.primary
                        )
                        Text(
                            text = renderInlineMarkdown(block.text, colors),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                MdBlock.Divider -> {
                    HorizontalDivider(color = colors.outline)
                }
                is MdBlock.Paragraph -> {
                    Text(
                        text = renderInlineMarkdown(block.text, colors),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun MarkdownCodeBlock(
    code: String,
    language: String
) {
    val colors = LocalVmColors.current
    val clipboard = LocalClipboardManager.current
    var copied by remember(code) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600L)
            copied = false
        }
    }

    Surface(
        color = colors.surfaceVariant,
        shape = VmShapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Fixed header bar: language on left, 1-tap Copy button always visible on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface.copy(alpha = 0.6f))
                    .padding(horizontal = VmDimens.space3, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = language.ifBlank { "code" }.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (copied) colors.primary.copy(alpha = 0.18f)
                            else colors.primary.copy(alpha = 0.12f)
                        )
                        .clickable {
                            clipboard.setText(AnnotatedString(code))
                            copied = true
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(
                            if (copied) R.string.viewer_code_copied else R.string.viewer_code_copy
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            HorizontalDivider(color = colors.outline.copy(alpha = 0.35f))
            Text(
                text = code,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = colors.textPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(VmDimens.space3)
            )
        }
    }
}

@Composable
private fun MarkdownTableBlock(
    headers: List<String>,
    rows: List<List<String>>
) {
    val colors = LocalVmColors.current
    val colWidthsDp = remember(headers, rows) {
        computeUniformColumnWidthsDp(
            rows = listOf(headers) + rows,
            minDp = 96,
            maxDp = 260
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(VmShapes.small)
            .horizontalScroll(rememberScrollState())
            .border(0.5.dp, colors.outline, VmShapes.small)
    ) {
        // Header row
        Row(
            modifier = Modifier
                .height(IntrinsicSize.Min)
                .background(colors.primary.copy(alpha = 0.14f))
        ) {
            colWidthsDp.forEachIndexed { idx, w ->
                val text = headers.getOrElse(idx) { "" }
                Box(
                    modifier = Modifier
                        .width(w.dp)
                        .fillMaxHeight()
                        .border(0.5.dp, colors.outline.copy(alpha = 0.6f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = renderInlineMarkdown(text, colors),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        softWrap = false
                    )
                }
            }
        }
        // Data rows
        rows.forEachIndexed { rIdx, row ->
            val bg = if (rIdx % 2 == 1) colors.surfaceVariant.copy(alpha = 0.4f) else colors.surface
            Row(
                modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .background(bg)
            ) {
                colWidthsDp.forEachIndexed { cIdx, w ->
                    val cell = row.getOrElse(cIdx) { "" }
                    Box(
                        modifier = Modifier
                            .width(w.dp)
                            .fillMaxHeight()
                            .border(0.5.dp, colors.outline.copy(alpha = 0.45f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = renderInlineMarkdown(cell, colors),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}

private fun splitMdTableRow(line: String): List<String> {
    val cleaned = line.trim().removePrefix("|").removeSuffix("|")
    return cleaned.split("|").map { it.trim() }
}

private fun isMdTableSeparator(line: String): Boolean {
    val trimmed = line.trim()
    if (!trimmed.contains("|")) return false
    val cells = splitMdTableRow(trimmed)
    return cells.isNotEmpty() && cells.all { it.matches(Regex("^:?-{2,}:?$")) }
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val lines = raw.lines()
    val blocks = mutableListOf<MdBlock>()
    var i = 0
    val numberedRegex = Regex("^(\\d+\\.)\\s+(.*)$")

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.isEmpty()) {
            i++
            continue
        }

        if (trimmed.startsWith("```")) {
            val lang = trimmed.removePrefix("```").trim()
            val sb = StringBuilder()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                if (sb.isNotEmpty()) sb.append('\n')
                sb.append(lines[i])
                i++
            }
            if (i < lines.size) i++
            blocks.add(MdBlock.CodeBlock(code = sb.toString(), language = lang))
            continue
        }

        if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
            blocks.add(MdBlock.Divider)
            i++
            continue
        }

        val headingMatch = Regex("^(#{1,6})\\s+(.*)$").find(trimmed)
        if (headingMatch != null) {
            blocks.add(MdBlock.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2]))
            i++
            continue
        }

        if (trimmed.startsWith("> ")) {
            blocks.add(MdBlock.Quote(trimmed.removePrefix("> ")))
            i++
            continue
        }

        if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
            blocks.add(MdBlock.Bullet("•", trimmed.drop(2)))
            i++
            continue
        }

        val numMatch = numberedRegex.find(trimmed)
        if (numMatch != null) {
            blocks.add(MdBlock.Bullet(numMatch.groupValues[1], numMatch.groupValues[2]))
            i++
            continue
        }

        if (trimmed.contains("|") && i + 1 < lines.size && isMdTableSeparator(lines[i + 1])) {
            val headers = splitMdTableRow(trimmed)
            val tableRows = mutableListOf<List<String>>()
            i += 2
            while (i < lines.size) {
                val rTrim = lines[i].trim()
                if (rTrim.isEmpty() || !rTrim.contains("|")) break
                tableRows.add(splitMdTableRow(rTrim))
                i++
            }
            blocks.add(MdBlock.Table(headers = headers, rows = tableRows))
            continue
        }

        val paraLines = mutableListOf(trimmed)
        i++
        while (i < lines.size) {
            val next = lines[i].trim()
            if (next.isEmpty() ||
                next.startsWith("#") ||
                next.startsWith("```") ||
                next.startsWith("> ") ||
                next.startsWith("- ") ||
                next.startsWith("* ") ||
                numberedRegex.matches(next) ||
                next == "---" ||
                next == "***" ||
                (next.contains("|") && i + 1 < lines.size && isMdTableSeparator(lines[i + 1]))
            ) {
                break
            }
            paraLines.add(next)
            i++
        }
        blocks.add(MdBlock.Paragraph(paraLines.joinToString(" ")))
    }
    return blocks
}

private fun renderInlineMarkdown(text: String, colors: VmColorTokens): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(text[i])
                    i++
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = colors.surfaceVariant,
                            color = colors.primary
                        )
                    ) {
                        append(" ${text.substring(i + 1, end)} ")
                    }
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }
            text[i] == '*' -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}
