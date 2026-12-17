package com.vm.fileexplorer.data.filesystem

import android.content.Context
import android.provider.MediaStore
import com.vm.fileexplorer.data.filesystem.LocalFileDataSource.Companion.toFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.util.Locale

/**
 * Instant SQLite-backed MediaStore query helper for all QuickFilter categories
 * (Recent, Images, Video, Audio, Documents, APKs, Archives).
 *
 * Streams results in progressive batches (first batch in ~15-30ms) up to maxResults (1500)
 * without walking the entire storage directory tree.
 */
object MediaStoreQueryHelper {

    private val DOCUMENT_EXTS = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "txt", "md", "markdown", "csv", "tsv", "rtf", "odt", "ods", "odp", "epub"
    )

    private val ARCHIVE_EXTS = setOf(
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz", "tbz2", "iso"
    )

    private fun resolveQuerySpec(filter: QuickFilter): QuerySpec? {
        val uri = when (filter) {
            QuickFilter.IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            QuickFilter.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            QuickFilter.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            QuickFilter.RECENT, QuickFilter.DOCUMENT, QuickFilter.APK, QuickFilter.ARCHIVE ->
                MediaStore.Files.getContentUri("external")
        }

        val sevenDaysAgoSec = (System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000L) / 1000L
        return when (filter) {
            QuickFilter.RECENT -> QuerySpec(
                uri = uri,
                selection = "${MediaStore.MediaColumns.DATE_MODIFIED} >= ? AND ${MediaStore.MediaColumns.SIZE} > 0",
                selectionArgs = arrayOf(sevenDaysAgoSec.toString())
            )
            QuickFilter.IMAGE, QuickFilter.VIDEO, QuickFilter.AUDIO -> QuerySpec(
                uri = uri,
                selection = "${MediaStore.MediaColumns.SIZE} > 0",
                selectionArgs = null
            )
            QuickFilter.DOCUMENT -> {
                val likeClause = DOCUMENT_EXTS.joinToString(" OR ") { "LOWER(${MediaStore.MediaColumns.DATA}) LIKE ?" }
                QuerySpec(
                    uri = uri,
                    selection = "${MediaStore.MediaColumns.SIZE} > 0 AND ($likeClause)",
                    selectionArgs = DOCUMENT_EXTS.map { "%.$it" }.toTypedArray()
                )
            }
            QuickFilter.APK -> QuerySpec(
                uri = uri,
                selection = "${MediaStore.MediaColumns.SIZE} > 0 AND LOWER(${MediaStore.MediaColumns.DATA}) LIKE ?",
                selectionArgs = arrayOf("%.apk")
            )
            QuickFilter.ARCHIVE -> {
                val likeClause = ARCHIVE_EXTS.joinToString(" OR ") { "LOWER(${MediaStore.MediaColumns.DATA}) LIKE ?" }
                QuerySpec(
                    uri = uri,
                    selection = "${MediaStore.MediaColumns.SIZE} > 0 AND ($likeClause)",
                    selectionArgs = ARCHIVE_EXTS.map { "%.$it" }.toTypedArray()
                )
            }
        }
    }

    private data class QuerySpec(
        val uri: android.net.Uri,
        val selection: String?,
        val selectionArgs: Array<String>?
    )

    fun queryQuickFilterStream(
        context: Context,
        filter: QuickFilter,
        showHidden: Boolean,
        maxResults: Int = 1500,
        batchSize: Int = 30
    ): Flow<List<FileItem>> = flow {
        val spec = resolveQuerySpec(filter) ?: return@flow
        val projection = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        val results = ArrayList<FileItem>(minOf(maxResults, 128))
        var lastEmitted = 0

        runCatching {
            context.contentResolver.query(
                spec.uri,
                projection,
                spec.selection,
                spec.selectionArgs,
                sortOrder
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                if (dataCol < 0) return@use

                while (cursor.moveToNext() && results.size < maxResults) {
                    val path = cursor.getString(dataCol) ?: continue
                    if (path.contains("/.VM_Trash") || path.contains("/Android/data/")) continue
                    val file = File(path)
                    if (!file.exists() || !file.isFile) continue
                    if (!showHidden && (file.isHidden || file.name.startsWith("."))) continue

                    when (filter) {
                        QuickFilter.DOCUMENT -> {
                            if (file.extension.lowercase(Locale.ROOT) !in DOCUMENT_EXTS) continue
                        }
                        QuickFilter.APK -> {
                            if (file.extension.lowercase(Locale.ROOT) != "apk") continue
                        }
                        QuickFilter.ARCHIVE -> {
                            if (file.extension.lowercase(Locale.ROOT) !in ARCHIVE_EXTS) continue
                        }
                        else -> Unit
                    }

                    results.add(file.toFileItem(includeChildCount = false))
                    if (results.size - lastEmitted >= batchSize) {
                        lastEmitted = results.size
                        emit(results.toList())
                    }
                }
            }
        }

        if (results.isNotEmpty() && results.size != lastEmitted) {
            emit(results.sortedByDescending { it.lastModifiedMs })
        }
    }.flowOn(Dispatchers.IO)

    fun queryQuickFilter(
        context: Context,
        filter: QuickFilter,
        showHidden: Boolean,
        maxResults: Int = 1500
    ): List<FileItem>? {
        val spec = resolveQuerySpec(filter) ?: return null
        val projection = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        val results = ArrayList<FileItem>(minOf(maxResults, 128))

        return runCatching {
            context.contentResolver.query(
                spec.uri,
                projection,
                spec.selection,
                spec.selectionArgs,
                sortOrder
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                if (dataCol < 0) return@runCatching null

                while (cursor.moveToNext() && results.size < maxResults) {
                    val path = cursor.getString(dataCol) ?: continue
                    if (path.contains("/.VM_Trash") || path.contains("/Android/data/")) continue
                    val file = File(path)
                    if (!file.exists() || !file.isFile) continue
                    if (!showHidden && (file.isHidden || file.name.startsWith("."))) continue

                    when (filter) {
                        QuickFilter.DOCUMENT -> {
                            if (file.extension.lowercase(Locale.ROOT) !in DOCUMENT_EXTS) continue
                        }
                        QuickFilter.APK -> {
                            if (file.extension.lowercase(Locale.ROOT) != "apk") continue
                        }
                        QuickFilter.ARCHIVE -> {
                            if (file.extension.lowercase(Locale.ROOT) !in ARCHIVE_EXTS) continue
                        }
                        else -> Unit
                    }
                    results.add(file.toFileItem(includeChildCount = false))
                }
            }
            results.sortedByDescending { it.lastModifiedMs }
        }.getOrNull()
    }
}
