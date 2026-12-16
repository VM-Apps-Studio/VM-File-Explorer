package com.vm.fileexplorer.data.filesystem

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class RenameCaseMode {
    NONE, LOWER, UPPER, TITLE
}

enum class RenameTargetScope {
    NAME, FULL_NAME, EXTENSION
}

enum class NumberFormatStyle {
    PAD_TWO, PAREN, PAD_THREE
}

data class BatchRenameRule(
    val scope: RenameTargetScope = RenameTargetScope.NAME,
    val findText: String = "",
    val replaceText: String = "",
    val useRegex: Boolean = false,
    val prefix: String = "",
    val suffix: String = "",
    val removeChars: String = "",
    val addNumbering: Boolean = false,
    val startNumber: Int = 1,
    val numberFormat: NumberFormatStyle = NumberFormatStyle.PAD_TWO,
    val numberAsPrefix: Boolean = false,
    val caseMode: RenameCaseMode = RenameCaseMode.NONE
)

object BatchRenameEngine {

    fun applyTokens(text: String, timestampMs: Long = System.currentTimeMillis()): String {
        if (!text.contains('{')) return text
        val date = Date(timestampMs)
        val dateStr = SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(date)
        val timeStr = SimpleDateFormat("HHmmss", Locale.ROOT).format(date)
        return text
            .replace("{date}", dateStr)
            .replace("{time}", timeStr)
    }

    fun applyCase(text: String, caseMode: RenameCaseMode): String = when (caseMode) {
        RenameCaseMode.NONE -> text
        RenameCaseMode.LOWER -> text.lowercase(Locale.ROOT)
        RenameCaseMode.UPPER -> text.uppercase(Locale.ROOT)
        RenameCaseMode.TITLE -> text.split(Regex("\\s+")).joinToString(" ") { word ->
            word.lowercase(Locale.ROOT).replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
            }
        }
    }

    fun stripChars(text: String, removeChars: String): String {
        if (removeChars.isEmpty()) return text
        val charsToRemove = removeChars.toSet()
        return text.filterNot { it in charsToRemove }
    }

    fun previewSingleRename(
        item: FileItem,
        inputText: String,
        scope: RenameTargetScope,
        caseMode: RenameCaseMode = RenameCaseMode.NONE,
        removeChars: String = ""
    ): String {
        val dotIdx = if (!item.isDirectory) item.name.lastIndexOf('.') else -1
        val origBase = if (dotIdx > 0) item.name.substring(0, dotIdx) else item.name
        val origExt = if (dotIdx > 0) item.name.substring(dotIdx) else ""
        val effectiveScope = if (item.isDirectory) RenameTargetScope.FULL_NAME else scope

        val expanded = applyTokens(inputText.trim(), item.lastModifiedMs.takeIf { it > 0L } ?: System.currentTimeMillis())
        return when (effectiveScope) {
            RenameTargetScope.NAME -> {
                var base = stripChars(expanded, removeChars)
                base = applyCase(base, caseMode)
                (base.ifBlank { origBase }) + origExt
            }
            RenameTargetScope.FULL_NAME -> {
                var full = stripChars(expanded, removeChars)
                full = applyCase(full, caseMode)
                full.ifBlank { item.name }
            }
            RenameTargetScope.EXTENSION -> {
                val cleanExt = stripChars(expanded.trimStart('.'), removeChars)
                val casedExt = applyCase(cleanExt, caseMode)
                if (casedExt.isBlank()) origBase else "$origBase.$casedExt"
            }
        }
    }

    fun previewRenames(
        items: List<FileItem>,
        rule: BatchRenameRule
    ): List<Pair<FileItem, String>> {
        val compiledRegex = if (rule.useRegex && rule.findText.isNotEmpty()) {
            try {
                Regex(rule.findText)
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }

        return items.mapIndexed { index, item ->
            val dotIdx = if (!item.isDirectory) item.name.lastIndexOf('.') else -1
            val origBase = if (dotIdx > 0) item.name.substring(0, dotIdx) else item.name
            val origExt = if (dotIdx > 0) item.name.substring(dotIdx) else ""
            val effectiveScope = if (item.isDirectory && rule.scope == RenameTargetScope.EXTENSION) {
                RenameTargetScope.FULL_NAME
            } else {
                rule.scope
            }

            val ts = item.lastModifiedMs.takeIf { it > 0L } ?: System.currentTimeMillis()
            val expandedReplace = applyTokens(rule.replaceText, ts)
            val expandedPrefix = applyTokens(rule.prefix, ts)
            val expandedSuffix = applyTokens(rule.suffix, ts)

            var target = when (effectiveScope) {
                RenameTargetScope.NAME -> origBase
                RenameTargetScope.FULL_NAME -> item.name
                RenameTargetScope.EXTENSION -> origExt.trimStart('.')
            }

            if (rule.findText.isNotEmpty()) {
                target = if (rule.useRegex) {
                    compiledRegex?.replace(target, expandedReplace) ?: target
                } else {
                    target.replace(rule.findText, expandedReplace, ignoreCase = false)
                }
            }

            target = stripChars(target, rule.removeChars)
            target = "$expandedPrefix$target$expandedSuffix"

            if (rule.addNumbering && effectiveScope != RenameTargetScope.EXTENSION) {
                val n = rule.startNumber + index
                val numStr = when (rule.numberFormat) {
                    NumberFormatStyle.PAD_TWO -> n.toString().padStart(2, '0')
                    NumberFormatStyle.PAREN -> "($n)"
                    NumberFormatStyle.PAD_THREE -> n.toString().padStart(3, '0')
                }
                target = if (rule.numberAsPrefix) {
                    "${numStr}_$target"
                } else {
                    "${target}_$numStr"
                }
            }

            target = applyCase(target, rule.caseMode)

            val finalName = when (effectiveScope) {
                RenameTargetScope.NAME -> (target.ifBlank { origBase }) + origExt
                RenameTargetScope.FULL_NAME -> target.ifBlank { item.name }
                RenameTargetScope.EXTENSION -> {
                    val cleanExt = target.trimStart('.')
                    if (cleanExt.isBlank()) origBase else "$origBase.$cleanExt"
                }
            }
            item to finalName
        }
    }
}
