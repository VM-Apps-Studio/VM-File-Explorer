package com.vm.fileexplorer.data.filesystem

import java.util.Locale

enum class RenameCaseMode {
    NONE, LOWER, UPPER, TITLE
}

data class BatchRenameRule(
    val findText: String = "",
    val replaceText: String = "",
    val prefix: String = "",
    val suffix: String = "",
    val addNumbering: Boolean = false,
    val startNumber: Int = 1,
    val caseMode: RenameCaseMode = RenameCaseMode.NONE
)

object BatchRenameEngine {

    fun previewRenames(
        items: List<FileItem>,
        rule: BatchRenameRule
    ): List<Pair<FileItem, String>> {
        val totalDigits = (rule.startNumber + items.size).toString().length.coerceAtLeast(2)
        return items.mapIndexed { index, item ->
            val dotIdx = if (!item.isDirectory) item.name.lastIndexOf('.') else -1
            val baseName = if (dotIdx > 0) item.name.substring(0, dotIdx) else item.name
            val ext = if (dotIdx > 0) item.name.substring(dotIdx) else ""

            var transformed = if (rule.findText.isNotEmpty()) {
                baseName.replace(rule.findText, rule.replaceText, ignoreCase = false)
            } else {
                baseName
            }

            transformed = "${rule.prefix}$transformed${rule.suffix}"

            if (rule.addNumbering) {
                val num = (rule.startNumber + index).toString().padStart(totalDigits, '0')
                transformed = "${transformed}_$num"
            }

            transformed = when (rule.caseMode) {
                RenameCaseMode.NONE -> transformed
                RenameCaseMode.LOWER -> transformed.lowercase(Locale.ROOT)
                RenameCaseMode.UPPER -> transformed.uppercase(Locale.ROOT)
                RenameCaseMode.TITLE -> transformed.split(Regex("\\s+")).joinToString(" ") { word ->
                    word.lowercase(Locale.ROOT).replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
                    }
                }
            }

            val finalName = (transformed.ifBlank { baseName }) + ext
            item to finalName
        }
    }
}
