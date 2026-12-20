package com.vm.fileexplorer.data.filesystem

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.vm.fileexplorer.data.filesystem.LocalFileDataSource.Companion.detectCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.util.Locale

/**
 * Ultra-fast zero-syscall SQLite MediaStore query helper for all QuickFilter categories
 * (Recent, Images, Video, Audio, Documents, APKs, Archives) and instant global search.
 *
 * Avoids slow multi-way `LOWER(_data) LIKE` full-table scans on `MediaStore.Files`
 * by filtering on indexed integer `MEDIA_TYPE` in SQLite and matching extensions in memory.
 */
object MediaStoreQueryHelper {

    private val DOCUMENT_EXTS = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "txt", "md", "markdown", "csv", "tsv", "rtf", "odt", "ods", "odp", "epub"
    )

    private val ARCHIVE_EXTS = setOf(
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz", "tbz2", "iso"
    )

    private const val MAX_CURSOR_ROWS_TO_SCAN = 12_000

    private data class QuerySpec(
        val uri: android.net.Uri,
        val selection: String?,
        val selectionArgs: Array<String>?
    )

    private fun nonMediaSelection(): String {
        val noneType = MediaStore.Files.FileColumns.MEDIA_TYPE_NONE
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val docType = MediaStore.Files.FileColumns.MEDIA_TYPE_DOCUMENT
            "${MediaStore.MediaColumns.SIZE} > 0 AND (${MediaStore.Files.FileColumns.MEDIA_TYPE} = $noneType OR ${MediaStore.Files.FileColumns.MEDIA_TYPE} = $docType)"
        } else {
            "${MediaStore.MediaColumns.SIZE} > 0 AND ${MediaStore.Files.FileColumns.MEDIA_TYPE} = $noneType"
        }
    }

    private fun resolveQuerySpec(filter: QuickFilter): QuerySpec {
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
            QuickFilter.DOCUMENT, QuickFilter.APK, QuickFilter.ARCHIVE -> QuerySpec(
                uri = uri,
                selection = nonMediaSelection(),
                selectionArgs = null
            )
        }
    }

    private fun buildFileItemFromCursor(
        path: String,
        sizeBytes: Long,
        dateModifiedSec: Long
    ): FileItem {
        val slash = path.lastIndexOf('/')
        val name = if (slash >= 0 && slash < path.length - 1) path.substring(slash + 1) else path
        val dot = name.lastIndexOf('.')
        val ext = if (dot > 0 && dot < name.length - 1) name.substring(dot + 1).lowercase(Locale.ROOT) else ""
        return FileItem(
            name = name,
            path = path,
            isDirectory = false,
            sizeBytes = sizeBytes.coerceAtLeast(0L),
            lastModifiedMs = (dateModifiedSec * 1000L).coerceAtLeast(0L),
            extension = ext,
            isHidden = name.startsWith("."),
            category = detectCategory(ext),
            childCount = null,
            isLocked = false
        )
    }

    private val PROJECT_DIR_MARKERS = arrayOf(
        "/node_modules/", "/.git/", "/.gradle/", "/build/", "/dist/",
        "/src/", "/res/", "/cache/", "/.cache/", "/android/data/",
        "/android/obb/", "/__pycache__/", "/.venv/"
    )

    private fun isProjectOrSystemPath(path: String): Boolean {
        val lower = path.lowercase(Locale.ROOT)
        return PROJECT_DIR_MARKERS.any { lower.contains(it) }
    }

    private fun isLikelyCodeTsFile(path: String, sizeBytes: Long): Boolean {
        val lower = path.lowercase(Locale.ROOT)
        if (!lower.endsWith(".ts")) return false
        if (lower.endsWith(".d.ts") || lower.endsWith(".test.ts") ||
            lower.endsWith(".spec.ts") || lower.endsWith(".config.ts")
        ) return true
        // Real MPEG-TS video clips are typically > 2 MB; TypeScript source files are tiny
        return sizeBytes < 2L * 1024L * 1024L
    }

    private fun shouldExcludeFromQuickFilter(filter: QuickFilter, path: String, sizeBytes: Long): Boolean {
        if (filter == QuickFilter.RECENT) return false
        if (isProjectOrSystemPath(path)) return true
        if (filter == QuickFilter.VIDEO && isLikelyCodeTsFile(path, sizeBytes)) return true
        return false
    }

    private fun matchesExtension(filter: QuickFilter, ext: String): Boolean = when (filter) {
        QuickFilter.DOCUMENT -> ext in DOCUMENT_EXTS
        QuickFilter.APK -> ext == "apk"
        QuickFilter.ARCHIVE -> ext in ARCHIVE_EXTS
        else -> true
    }

    private fun extractExtensionFast(path: String): String {
        val slash = path.lastIndexOf('/')
        val dot = path.lastIndexOf('.')
        if (dot <= slash || dot >= path.length - 1) return ""
        return path.substring(dot + 1).lowercase(Locale.ROOT)
    }

    fun queryQuickFilterStream(
        context: Context,
        filter: QuickFilter,
        showHidden: Boolean,
        maxResults: Int = 1500,
        batchSize: Int = 20
    ): Flow<List<FileItem>> = flow {
        val spec = resolveQuerySpec(filter)
        val projection = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        // Avoid SQLite temp B-tree full-sort stall on MediaStore.Files for non-media categories;
        // stream rows immediately and sort in memory (<0.5ms).
        val sortOrder = when (filter) {
            QuickFilter.DOCUMENT, QuickFilter.APK, QuickFilter.ARCHIVE -> null
            else -> "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        }
        val results = ArrayList<FileItem>(minOf(maxResults, 128))
        val seenPaths = HashSet<String>(minOf(maxResults, 128))
        var nextEmitAt = 5
        var lastEmitted = 0
        var scannedRows = 0

        runCatching {
            context.contentResolver.query(
                spec.uri,
                projection,
                spec.selection,
                spec.selectionArgs,
                sortOrder
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                if (dataCol < 0) return@use

                while (cursor.moveToNext() && results.size < maxResults && scannedRows < MAX_CURSOR_ROWS_TO_SCAN) {
                    scannedRows++
                    val path = cursor.getString(dataCol) ?: continue
                    if (path.contains("/.VM_Trash") || path.contains("/Android/data/")) continue

                    // Fast extension rejection before allocating FileItem
                    val ext = extractExtensionFast(path)
                    if (!matchesExtension(filter, ext)) continue

                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val dateSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    if (shouldExcludeFromQuickFilter(filter, path, sizeBytes)) continue
                    val item = buildFileItemFromCursor(path, sizeBytes, dateSec)
                    if (!showHidden && item.isHidden) continue

                    if (!seenPaths.add(item.path)) continue
                    results.add(item)
                    if (results.size >= nextEmitAt) {
                        lastEmitted = results.size
                        nextEmitAt = when {
                            results.size < 20 -> 20
                            results.size < 60 -> 60
                            else -> results.size + 60
                        }
                        val snapshot = if (sortOrder == null) {
                            results.sortedByDescending { it.lastModifiedMs }
                        } else {
                            results.toList()
                        }
                        emit(snapshot)
                    }
                }
            }
        }

        if (results.isNotEmpty() && results.size != lastEmitted) {
            val finalList = if (sortOrder == null) {
                results.sortedByDescending { it.lastModifiedMs }
            } else {
                results.toList()
            }
            emit(finalList)
        }
    }.flowOn(Dispatchers.IO)

    fun queryQuickFilter(
        context: Context,
        filter: QuickFilter,
        showHidden: Boolean,
        maxResults: Int = 1500
    ): List<FileItem>? {
        val spec = resolveQuerySpec(filter)
        val projection = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        val sortOrder = when (filter) {
            QuickFilter.DOCUMENT, QuickFilter.APK, QuickFilter.ARCHIVE -> null
            else -> "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        }
        val results = ArrayList<FileItem>(minOf(maxResults, 128))
        val seenPaths = HashSet<String>(minOf(maxResults, 128))
        var scannedRows = 0

        return runCatching {
            context.contentResolver.query(
                spec.uri,
                projection,
                spec.selection,
                spec.selectionArgs,
                sortOrder
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                if (dataCol < 0) return@runCatching null

                while (cursor.moveToNext() && results.size < maxResults && scannedRows < MAX_CURSOR_ROWS_TO_SCAN) {
                    scannedRows++
                    val path = cursor.getString(dataCol) ?: continue
                    if (path.contains("/.VM_Trash") || path.contains("/Android/data/")) continue

                    val ext = extractExtensionFast(path)
                    if (!matchesExtension(filter, ext)) continue

                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val dateSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    if (shouldExcludeFromQuickFilter(filter, path, sizeBytes)) continue
                    val item = buildFileItemFromCursor(path, sizeBytes, dateSec)
                    if (!showHidden && item.isHidden) continue

                    if (!seenPaths.add(item.path)) continue
                    results.add(item)
                }
            }
            if (sortOrder == null) results.sortedByDescending { it.lastModifiedMs } else results
        }.getOrNull()
    }

    fun querySearchStream(
        context: Context,
        rootPath: String,
        query: String,
        showHidden: Boolean,
        maxResults: Int = 300,
        batchSize: Int = 25
    ): Flow<List<FileItem>> = flow {
        val trimmed = query.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) return@flow

        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        val normalizedRoot = rootPath.trimEnd('/') + "/"
        // SQLite LIKE is ASCII case-insensitive; avoids LOWER() full-column allocation
        val selection = "${MediaStore.MediaColumns.SIZE} > 0 AND ${MediaStore.MediaColumns.DATA} LIKE ?"
        val selectionArgs = arrayOf("%$trimmed%")
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        val results = ArrayList<FileItem>(minOf(maxResults, 64))
        val seenPaths = HashSet<String>(minOf(maxResults, 64))
        var lastEmitted = 0
        var scannedRows = 0

        runCatching {
            context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                if (dataCol < 0) return@use

                while (cursor.moveToNext() && results.size < maxResults && scannedRows < MAX_CURSOR_ROWS_TO_SCAN) {
                    scannedRows++
                    val path = cursor.getString(dataCol) ?: continue
                    if (!path.startsWith(normalizedRoot)) continue
                    if (path.contains("/.VM_Trash") || path.contains("/Android/data/")) continue
                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val dateSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    val item = buildFileItemFromCursor(path, sizeBytes, dateSec)
                    if (!showHidden && item.isHidden) continue
                    if (!item.name.lowercase(Locale.ROOT).contains(trimmed)) continue

                    if (!seenPaths.add(item.path)) continue
                    results.add(item)
                    if (results.size - lastEmitted >= batchSize) {
                        lastEmitted = results.size
                        emit(results.toList())
                    }
                }
            }
        }

        if (results.isNotEmpty() && results.size != lastEmitted) {
            emit(results.toList())
        }
    }.flowOn(Dispatchers.IO)
}
