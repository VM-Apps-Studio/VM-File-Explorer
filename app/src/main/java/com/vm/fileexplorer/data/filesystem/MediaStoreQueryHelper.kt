package com.vm.fileexplorer.data.filesystem

import android.content.Context
import android.provider.MediaStore
import com.vm.fileexplorer.data.filesystem.LocalFileDataSource.Companion.toFileItem
import java.io.File
import java.util.Locale

/**
 * Instant SQLite-backed MediaStore query helper for QuickFilter categories
 * (Recent, Images, Video, Audio, Documents).
 *
 * Returns results in ~20-50ms without walking the entire storage directory tree.
 * Returns null for unsupported categories (APK, Archive) or if MediaStore fails,
 * allowing callers to seamlessly fall back to progressive filesystem scanning.
 */
object MediaStoreQueryHelper {

    private val DOCUMENT_EXTS = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "txt", "md", "markdown", "csv", "tsv", "rtf", "odt", "ods", "odp", "epub"
    )

    fun queryQuickFilter(
        context: Context,
        filter: QuickFilter,
        showHidden: Boolean,
        maxResults: Int = 300
    ): List<FileItem>? {
        val uri = when (filter) {
            QuickFilter.IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            QuickFilter.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            QuickFilter.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            QuickFilter.RECENT, QuickFilter.DOCUMENT -> MediaStore.Files.getContentUri("external")
            QuickFilter.APK, QuickFilter.ARCHIVE -> return null
        }

        val sevenDaysAgoSec = (System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000L) / 1000L
        val projection = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )

        val selection: String?
        val selectionArgs: Array<String>?
        when (filter) {
            QuickFilter.RECENT -> {
                selection = "${MediaStore.MediaColumns.DATE_MODIFIED} >= ? AND ${MediaStore.MediaColumns.SIZE} > 0"
                selectionArgs = arrayOf(sevenDaysAgoSec.toString())
            }
            QuickFilter.IMAGE, QuickFilter.VIDEO, QuickFilter.AUDIO -> {
                selection = "${MediaStore.MediaColumns.SIZE} > 0"
                selectionArgs = null
            }
            QuickFilter.DOCUMENT -> {
                val likeClause = DOCUMENT_EXTS.joinToString(" OR ") { "LOWER(${MediaStore.MediaColumns.DATA}) LIKE ?" }
                selection = "${MediaStore.MediaColumns.SIZE} > 0 AND ($likeClause)"
                selectionArgs = DOCUMENT_EXTS.map { "%.$it" }.toTypedArray()
            }
            else -> return null
        }

        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        val results = ArrayList<FileItem>(minOf(maxResults, 64))

        return runCatching {
            context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                if (dataCol < 0) return@runCatching null

                while (cursor.moveToNext() && results.size < maxResults) {
                    val path = cursor.getString(dataCol) ?: continue
                    if (path.contains("/.VM_Trash") || path.contains("/Android/data/")) continue
                    val file = File(path)
                    if (!file.exists() || !file.isFile) continue
                    if (!showHidden && (file.isHidden || file.name.startsWith("."))) continue

                    if (filter == QuickFilter.DOCUMENT) {
                        val ext = file.extension.lowercase(Locale.ROOT)
                        if (ext !in DOCUMENT_EXTS) continue
                    }
                    results.add(file.toFileItem(includeChildCount = false))
                }
            }
            results.sortedByDescending { it.lastModifiedMs }
        }.getOrNull()
    }
}
