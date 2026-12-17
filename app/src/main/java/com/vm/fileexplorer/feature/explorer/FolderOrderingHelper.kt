package com.vm.fileexplorer.feature.explorer

import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.FileItem

/**
 * Pure helpers for smart custom ordering, fresh-download detection, and
 * instant Download-folder quick filtering.
 */
enum class DownloadQuickFilter {
    ALL,
    APK,
    PDF,
    IMAGES,
    AUDIO,
    VIDEO,
    ARCHIVES,
    DOCS
}

object FolderOrderingHelper {
    const val NEW_FILE_WINDOW_MS = 10L * 60L * 1000L // 10 minutes

    /**
     * Applies a saved custom order WITHOUT burying newly added items at the bottom.
     * Any item not present in [customOrderPaths] (freshly downloaded, copied, pasted,
     * or created) is placed FIRST, sorted newest-first by [FileItem.lastModifiedMs],
     * followed by the custom-ordered items in their saved positions.
     */
    fun applySmartCustomOrder(
        items: List<FileItem>,
        customOrderPaths: List<String>?
    ): List<FileItem> {
        if (customOrderPaths.isNullOrEmpty()) return items
        val rank = customOrderPaths.withIndex().associate { it.value to it.index }
        val (known, newlyAdded) = items.partition { it.path in rank }
        val sortedNew = newlyAdded.sortedByDescending { it.lastModifiedMs }
        val sortedKnown = known.sortedBy { rank[it.path] ?: Int.MAX_VALUE }
        return sortedNew + sortedKnown
    }

    fun isDownloadFolder(path: String): Boolean {
        val clean = path.trimEnd('/')
        return clean.endsWith("/Download", ignoreCase = true) ||
            clean.endsWith("/Downloads", ignoreCase = true)
    }

    fun isRecentNewFile(
        item: FileItem,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (item.isDirectory) return false
        val age = nowMs - item.lastModifiedMs
        return age in 0L..NEW_FILE_WINDOW_MS
    }

    fun filterDownloadItems(
        items: List<FileItem>,
        filter: DownloadQuickFilter
    ): List<FileItem> {
        if (filter == DownloadQuickFilter.ALL) return items
        return items.filter { item ->
            if (item.isDirectory) return@filter false
            when (filter) {
                DownloadQuickFilter.ALL -> true
                DownloadQuickFilter.APK -> item.extension.equals("apk", ignoreCase = true)
                DownloadQuickFilter.PDF -> item.extension.equals("pdf", ignoreCase = true)
                DownloadQuickFilter.IMAGES -> item.category == FileCategory.IMAGE
                DownloadQuickFilter.AUDIO -> item.category == FileCategory.AUDIO
                DownloadQuickFilter.VIDEO -> item.category == FileCategory.VIDEO
                DownloadQuickFilter.ARCHIVES -> item.category == FileCategory.ARCHIVE || item.extension.lowercase() in setOf(
                    "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz", "tbz2", "iso"
                )
                DownloadQuickFilter.DOCS -> item.extension.lowercase() in setOf(
                    "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "tsv", "txt", "md", "html", "htm"
                )
            }
        }
    }
}
