package com.vm.fileexplorer.data.filesystem

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import android.os.StatFs
import com.vm.fileexplorer.core.common.AppLogger
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.ErrorReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.io.FileOutputStream
import java.util.Locale
import kotlin.coroutines.coroutineContext

enum class QuickFilter {
    RECENT, IMAGE, VIDEO, AUDIO, DOCUMENT, APK, ARCHIVE;

    companion object {
        const val SCHEME = "filter://"
        fun toVirtualPath(filter: QuickFilter): String = "$SCHEME${filter.name}"
        fun fromVirtualPath(path: String): QuickFilter? =
            if (path.startsWith(SCHEME)) {
                runCatching { valueOf(path.removePrefix(SCHEME)) }.getOrNull()
            } else null
    }
}

enum class ConflictResolution {
    REPLACE,
    MERGE,
    KEEP_BOTH,
    SKIP
}

class LocalFileDataSource(private val context: Context) {

    fun getPrimaryRootPath(): String =
        Environment.getExternalStorageDirectory().absolutePath

    suspend fun getStorageRoots(): List<StorageRoot> = withContext(Dispatchers.IO) {
        val roots = mutableListOf<StorageRoot>()
        val primary = Environment.getExternalStorageDirectory()
        if (primary.exists()) {
            roots.add(buildStorageRoot(name = "Internal Storage", dir = primary, isRemovable = false))
        }

        context.getExternalFilesDirs(null)
            .drop(1)
            .filterNotNull()
            .forEachIndexed { index, appDir ->
                val volumeRoot = extractVolumeRoot(appDir)
                if (volumeRoot != null && volumeRoot.exists() && roots.none { it.path == volumeRoot.absolutePath }) {
                    roots.add(
                        buildStorageRoot(
                            name = "SD Card ${index + 1}",
                            dir = volumeRoot,
                            isRemovable = true
                        )
                    )
                }
            }
        roots
    }

    suspend fun listDirectory(
        path: String,
        showHidden: Boolean,
        sortField: SortField,
        sortOrder: SortOrder
    ): AppResult<List<FileItem>> = withContext(Dispatchers.IO) {
        try {
            val dir = File(path)
            if (!dir.exists()) return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, path)
            if (!dir.canRead()) return@withContext AppResult.Failure(ErrorReason.PERMISSION_DENIED, path)

            val raw = dir.listFiles()
                ?: return@withContext AppResult.Failure(ErrorReason.PERMISSION_DENIED, path)

            val items = raw
                .asSequence()
                .filter { showHidden || !it.isHidden }
                .map { it.toFileItem() }
                .sortedWith(buildComparator(sortField, sortOrder))
                .toList()

            AppResult.Success(items)
        } catch (se: SecurityException) {
            AppLogger.w("LocalFileDataSource", "Permission denied listing $path", se)
            AppResult.Failure(ErrorReason.PERMISSION_DENIED, se.message)
        } catch (e: Exception) {
            AppLogger.e("LocalFileDataSource", "Error listing $path", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    fun listDirectoryStream(
        path: String,
        showHidden: Boolean,
        sortField: SortField,
        sortOrder: SortOrder,
        batchSize: Int = 40
    ): Flow<AppResult<List<FileItem>>> = flow {
        try {
            val dir = File(path)
            if (!dir.exists()) {
                emit(AppResult.Failure(ErrorReason.NOT_FOUND, path))
                return@flow
            }
            if (!dir.canRead()) {
                emit(AppResult.Failure(ErrorReason.PERMISSION_DENIED, path))
                return@flow
            }
            val raw = dir.listFiles()
            if (raw == null) {
                emit(AppResult.Failure(ErrorReason.PERMISSION_DENIED, path))
                return@flow
            }
            val visible = raw.filter { showHidden || !it.isHidden }
            val includeCounts = visible.size <= 40
            if (visible.size <= 80) {
                val items = visible
                    .map { it.toFileItem(includeChildCount = includeCounts) }
                    .sortedWith(buildComparator(sortField, sortOrder))
                emit(AppResult.Success(items))
                return@flow
            }
            val comparator = buildComparator(sortField, sortOrder)
            val collected = ArrayList<FileItem>(visible.size)
            var lastEmitted = 0
            for (f in visible) {
                kotlin.coroutines.coroutineContext.ensureActive()
                collected.add(f.toFileItem(includeChildCount = false))
                if (collected.size - lastEmitted >= batchSize) {
                    lastEmitted = collected.size
                    emit(AppResult.Success(collected.sortedWith(comparator)))
                }
            }
            if (collected.size != lastEmitted || collected.isEmpty()) {
                emit(AppResult.Success(collected.sortedWith(comparator)))
            }
        } catch (se: SecurityException) {
            AppLogger.w("LocalFileDataSource", "Permission denied listing $path", se)
            emit(AppResult.Failure(ErrorReason.PERMISSION_DENIED, se.message))
        } catch (e: Exception) {
            AppLogger.e("LocalFileDataSource", "Error listing $path", e)
            emit(AppResult.Failure(ErrorReason.IO_ERROR, e.message))
        }
    }.flowOn(Dispatchers.IO)

    fun listQuickFilterStream(
        rootPath: String,
        filter: QuickFilter,
        showHidden: Boolean,
        maxResults: Int = 1500,
        batchSize: Int = 18
    ): Flow<List<FileItem>> = flow {
        // For RECENT, also scan Download/ & Documents/ directly so newly downloaded APKs/files
        // appear immediately even if Android MediaStore hasn't indexed them yet.
        val recentCutoffMs = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000L
        val directRecentItems: List<FileItem> = if (filter == QuickFilter.RECENT) {
            val hotDirs = listOf("Download", "Documents")
            val found = ArrayList<FileItem>()
            for (name in hotDirs) {
                val dir = File(rootPath, name)
                if (!dir.exists() || !dir.isDirectory) continue
                val children = dir.listFiles() ?: continue
                for (child in children) {
                    if (!child.isFile) continue
                    if (!showHidden && child.isHidden) continue
                    if (child.length() <= 0L) continue
                    if (child.lastModified() >= recentCutoffMs) {
                        found.add(child.toFileItem(includeChildCount = false))
                    }
                }
            }
            found.sortedByDescending { it.lastModifiedMs }
        } else {
            emptyList()
        }

        // Fast path: progressive Android MediaStore SQLite index (first batch ~15-30ms)
        var emittedIndexed = false
        MediaStoreQueryHelper.queryQuickFilterStream(
            context = context,
            filter = filter,
            showHidden = showHidden,
            maxResults = maxResults,
            batchSize = 30
        ).collect { batch ->
            if (batch.isNotEmpty()) {
                emittedIndexed = true
                if (directRecentItems.isNotEmpty()) {
                    val merged = LinkedHashMap<String, FileItem>(batch.size + directRecentItems.size)
                    for (it in directRecentItems) merged[it.path] = it
                    for (it in batch) merged.putIfAbsent(it.path, it)
                    val sorted = merged.values
                        .sortedByDescending { it.lastModifiedMs }
                        .take(maxResults)
                    emit(sorted)
                } else {
                    emit(batch)
                }
            }
        }
        if (emittedIndexed) {
            return@flow
        }
        if (directRecentItems.isNotEmpty()) {
            emit(directRecentItems.take(maxResults))
            return@flow
        }

        val root = File(rootPath)
        if (!root.exists()) {
            emit(emptyList())
            return@flow
        }
        val sevenDaysAgoMs = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        val results = mutableListOf<FileItem>()
        val queue = ArrayDeque<File>()
        queue.add(root)
        var lastEmittedCount = 0

        while (queue.isNotEmpty() && results.size < maxResults) {
            kotlin.coroutines.coroutineContext.ensureActive()
            val dir = queue.removeFirst()
            if (dir.name == ".VM_Trash" || dir.absolutePath.endsWith("/Android/data")) continue
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (!showHidden && child.isHidden) continue
                if (child.isDirectory) {
                    queue.addLast(child)
                } else {
                    val item = child.toFileItem(includeChildCount = false)
                    val matches = when (filter) {
                        QuickFilter.RECENT -> item.lastModifiedMs >= sevenDaysAgoMs
                        QuickFilter.IMAGE -> item.category == FileCategory.IMAGE
                        QuickFilter.VIDEO -> item.category == FileCategory.VIDEO
                        QuickFilter.AUDIO -> item.category == FileCategory.AUDIO
                        QuickFilter.DOCUMENT -> item.category == FileCategory.DOCUMENT
                        QuickFilter.APK -> item.category == FileCategory.APK
                        QuickFilter.ARCHIVE -> item.category == FileCategory.ARCHIVE
                    }
                    if (matches) {
                        results.add(item)
                        if (results.size - lastEmittedCount >= batchSize) {
                            lastEmittedCount = results.size
                            emit(results.sortedByDescending { it.lastModifiedMs })
                        }
                        if (results.size >= maxResults) break
                    }
                }
            }
        }
        emit(results.sortedByDescending { it.lastModifiedMs })
    }.flowOn(Dispatchers.IO)

    suspend fun listQuickFilter(
        rootPath: String,
        filter: QuickFilter,
        showHidden: Boolean,
        maxResults: Int = 1500
    ): AppResult<List<FileItem>> = withContext(Dispatchers.IO) {
        val indexed = MediaStoreQueryHelper.queryQuickFilter(context, filter, showHidden, maxResults)
        if (!indexed.isNullOrEmpty()) {
            return@withContext AppResult.Success(indexed)
        }

        val root = File(rootPath)
        if (!root.exists()) return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, rootPath)

        val sevenDaysAgoMs = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        val results = mutableListOf<FileItem>()
        val queue = ArrayDeque<File>()
        queue.add(root)

        try {
            while (queue.isNotEmpty() && results.size < maxResults) {
                coroutineContext.ensureActive()
                val dir = queue.removeFirst()
                if (dir.name == ".VM_Trash" || dir.absolutePath.endsWith("/Android/data")) continue
                val children = dir.listFiles() ?: continue
                for (child in children) {
                    if (!showHidden && child.isHidden) continue
                    if (child.isDirectory) {
                        queue.addLast(child)
                    } else {
                        val item = child.toFileItem(includeChildCount = false)
                        val matches = when (filter) {
                            QuickFilter.RECENT -> item.lastModifiedMs >= sevenDaysAgoMs
                            QuickFilter.IMAGE -> item.category == FileCategory.IMAGE
                            QuickFilter.VIDEO -> item.category == FileCategory.VIDEO
                            QuickFilter.AUDIO -> item.category == FileCategory.AUDIO
                            QuickFilter.DOCUMENT -> item.category == FileCategory.DOCUMENT
                            QuickFilter.APK -> item.category == FileCategory.APK
                            QuickFilter.ARCHIVE -> item.category == FileCategory.ARCHIVE
                        }
                        if (matches) {
                            results.add(item)
                            if (results.size >= maxResults) break
                        }
                    }
                }
            }
            AppResult.Success(results.sortedByDescending { it.lastModifiedMs })
        } catch (e: Exception) {
            AppLogger.e("LocalFileDataSource", "Quick filter failed", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun calculateFolderSize(path: String): Pair<Long, Int> = withContext(Dispatchers.IO) {
        val root = File(path)
        if (!root.exists()) return@withContext 0L to 0
        if (!root.isDirectory) return@withContext root.length() to 1

        var totalBytes = 0L
        var itemCount = 0
        val queue = ArrayDeque<File>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            coroutineContext.ensureActive()
            val current = queue.removeFirst()
            val children = current.listFiles() ?: continue
            for (child in children) {
                itemCount++
                if (child.isDirectory) {
                    queue.addLast(child)
                } else {
                    totalBytes += child.length()
                }
            }
        }
        totalBytes to itemCount
    }

    suspend fun createFolder(parentPath: String, name: String): AppResult<FileItem> = withContext(Dispatchers.IO) {
        val sanitized = name.trim()
        if (sanitized.isEmpty() || sanitized.contains('/') || sanitized.contains('\\')) {
            return@withContext AppResult.Failure(ErrorReason.INVALID_INPUT, name)
        }
        val target = File(parentPath, sanitized)
        if (target.exists()) {
            return@withContext AppResult.Failure(ErrorReason.INVALID_INPUT, "Already exists")
        }
        if (target.mkdirs()) {
            AppResult.Success(target.toFileItem())
        } else {
            AppResult.Failure(ErrorReason.IO_ERROR, "Could not create folder")
        }
    }

    suspend fun createFile(parentPath: String, name: String): AppResult<FileItem> = withContext(Dispatchers.IO) {
        val sanitized = name.trim()
        if (sanitized.isEmpty() || sanitized.contains('/') || sanitized.contains('\\')) {
            return@withContext AppResult.Failure(ErrorReason.INVALID_INPUT, name)
        }
        val target = File(parentPath, sanitized)
        if (target.exists()) {
            return@withContext AppResult.Failure(ErrorReason.INVALID_INPUT, "Already exists")
        }
        return@withContext try {
            if (target.createNewFile()) {
                AppResult.Success(target.toFileItem())
            } else {
                AppResult.Failure(ErrorReason.IO_ERROR, "Could not create file")
            }
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun rename(path: String, newName: String): AppResult<FileItem> = withContext(Dispatchers.IO) {
        val sanitized = newName.trim()
        if (sanitized.isEmpty() || sanitized.contains('/') || sanitized.contains('\\')) {
            return@withContext AppResult.Failure(ErrorReason.INVALID_INPUT, newName)
        }
        val source = File(path)
        if (!source.exists()) return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, path)
        val dest = File(source.parentFile, sanitized)
        if (dest.exists()) return@withContext AppResult.Failure(ErrorReason.INVALID_INPUT, "Target exists")
        if (source.renameTo(dest)) {
            AppResult.Success(dest.toFileItem())
        } else {
            AppResult.Failure(ErrorReason.IO_ERROR, "Rename failed")
        }
    }

    suspend fun deletePaths(
        paths: List<String>,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        var deleted = 0
        val total = paths.size
        try {
            val scanned = mutableListOf<String>()
            paths.forEachIndexed { index, path ->
                coroutineContext.ensureActive()
                val file = File(path)
                onProgress(FileOperationProgress(file.name, index, total))
                if (file.exists() && file.deleteRecursively()) {
                    scanned.add(file.absolutePath)
                    deleted++
                }
                onProgress(FileOperationProgress(file.name, index + 1, total))
            }
            notifyMediaScanner(scanned)
            if (paths.isNotEmpty() && deleted == 0) {
                AppResult.Failure(ErrorReason.IO_ERROR, "Could not delete selected item(s)")
            } else {
                AppResult.Success(deleted)
            }
        } catch (e: Exception) {
            AppLogger.e("LocalFileDataSource", "Delete failed", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    fun findConflicts(sourcePaths: List<String>, destDirPath: String): Pair<List<String>, Boolean> {
        val destDir = File(destDirPath)
        if (!destDir.exists() || !destDir.isDirectory) return emptyList<String>() to false
        val conflicts = mutableListOf<String>()
        var hasFolder = false
        sourcePaths.forEach { srcPath ->
            val src = File(srcPath)
            if (src.exists()) {
                val target = File(destDir, src.name)
                if (target.exists() && target.canonicalPath != src.canonicalPath) {
                    conflicts.add(src.name)
                    if (src.isDirectory && target.isDirectory) hasFolder = true
                }
            }
        }
        return conflicts to hasFolder
    }

    suspend fun copyOrMovePaths(
        sourcePaths: List<String>,
        destDirPath: String,
        move: Boolean,
        conflictResolution: ConflictResolution = ConflictResolution.KEEP_BOTH,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        val destDir = File(destDirPath)
        if (!destDir.exists() || !destDir.isDirectory) {
            return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, destDirPath)
        }
        var count = 0
        val total = sourcePaths.size
        try {
            sourcePaths.forEachIndexed { index, srcPath ->
                coroutineContext.ensureActive()
                val src = File(srcPath)
                if (!src.exists()) return@forEachIndexed
                onProgress(FileOperationProgress(src.name, index + 1, total))
                val srcCanon = runCatching { src.canonicalPath }.getOrNull()
                val destDirCanon = runCatching { destDir.canonicalPath }.getOrNull()
                if (src.isDirectory && srcCanon != null && destDirCanon != null &&
                    (destDirCanon == srcCanon || destDirCanon.startsWith(srcCanon + File.separator))
                ) {
                    return@forEachIndexed
                }
                val directTarget = File(destDir, src.name)
                val sameLocation = runCatching { directTarget.canonicalPath == src.canonicalPath }.getOrDefault(false)

                if (!directTarget.exists()) {
                    if (move && src.renameTo(directTarget)) {
                        count++
                    } else if (copyRecursiveVerified(src, directTarget)) {
                        if (move) src.deleteRecursively()
                        count++
                    }
                } else {
                    when (conflictResolution) {
                        ConflictResolution.SKIP -> Unit
                        ConflictResolution.KEEP_BOTH -> {
                            val unique = resolveUniqueTarget(destDir, src.name)
                            if (move && src.renameTo(unique)) {
                                count++
                            } else if (copyRecursiveVerified(src, unique)) {
                                if (move) src.deleteRecursively()
                                count++
                            }
                        }
                        ConflictResolution.REPLACE -> {
                            if (!sameLocation) {
                                if (copyRecursiveVerified(src, directTarget)) {
                                    if (move) src.deleteRecursively()
                                    count++
                                }
                            }
                        }
                        ConflictResolution.MERGE -> {
                            if (sameLocation) return@forEachIndexed
                            if (src.isDirectory && directTarget.isDirectory) {
                                if (mergeFolders(src, directTarget, move)) {
                                    count++
                                }
                            } else {
                                if (copyRecursiveVerified(src, directTarget)) {
                                    if (move) src.deleteRecursively()
                                    count++
                                }
                            }
                        }
                    }
                }
            }
            if (count > 0) {
                val toScan = sourcePaths + listOf(destDir.absolutePath)
                notifyMediaScanner(toScan)
            }
            AppResult.Success(count)
        } catch (e: Exception) {
            AppLogger.e("LocalFileDataSource", "Copy/Move failed", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    private fun mergeFolders(srcDir: File, destDir: File, move: Boolean): Boolean {
        var allOk = true
        srcDir.listFiles()?.forEach { child ->
            val target = File(destDir, child.name)
            if (child.isDirectory && target.exists() && target.isDirectory) {
                if (!mergeFolders(child, target, move)) allOk = false
            } else {
                val childOk = if (!target.exists() && move && child.renameTo(target)) {
                    true
                } else if (copyRecursiveVerified(child, target)) {
                    if (move) child.deleteRecursively()
                    true
                } else {
                    false
                }
                if (!childOk) allOk = false
            }
        }
        if (move && allOk) srcDir.deleteRecursively()
        return allOk
    }

    private val textSearchExts = setOf(
        "txt", "md", "log", "json", "xml", "csv", "kt", "java", "py", "js", "ts",
        "html", "css", "yml", "yaml", "toml", "gradle", "properties", "sh", "ini"
    )

    suspend fun searchFiles(
        rootPath: String,
        query: String,
        showHidden: Boolean,
        filter: SearchFilter = SearchFilter(),
        maxResults: Int = 200
    ): AppResult<List<FileItem>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim().lowercase(Locale.getDefault())
        if (trimmed.isEmpty() && !filter.isActive) return@withContext AppResult.Success(emptyList())
        val root = File(rootPath)
        if (!root.exists()) return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, rootPath)

        val now = System.currentTimeMillis()
        val minTime = filter.dateFilter.withinMs?.let { now - it }
        val minSize = filter.sizeFilter.minBytes
        val maxSize = filter.sizeFilter.maxBytes
        val results = mutableListOf<FileItem>()
        val queue = ArrayDeque<File>()
        queue.add(root)

        try {
            while (queue.isNotEmpty() && results.size < maxResults) {
                coroutineContext.ensureActive()
                val current = queue.removeFirst()
                if (current.name == TrashManager.TRASH_DIR_NAME || current.absolutePath.endsWith("/Android/data")) continue
                val children = current.listFiles() ?: continue
                for (child in children) {
                    if (!showHidden && child.isHidden) continue
                    val isDir = child.isDirectory
                    val nameMatches = trimmed.isEmpty() || child.name.lowercase(Locale.getDefault()).contains(trimmed)
                    val dateMatches = minTime == null || child.lastModified() >= minTime
                    val sizeMatches = when {
                        minSize == null && maxSize == null -> true
                        isDir -> false
                        else -> {
                            val len = child.length()
                            (minSize == null || len >= minSize) && (maxSize == null || len < maxSize)
                        }
                    }

                    if (dateMatches && sizeMatches) {
                        val item = if (nameMatches || (filter.searchInContent && !isDir && trimmed.isNotEmpty())) {
                            child.toFileItem(includeChildCount = false)
                        } else null

                        val categoryMatches = item != null && (filter.categories.isEmpty() || (!isDir && item.category in filter.categories))
                        val contentMatches = if (
                            !nameMatches &&
                            item != null &&
                            categoryMatches &&
                            filter.searchInContent &&
                            !isDir &&
                            trimmed.isNotEmpty() &&
                            child.extension.lowercase(Locale.ROOT) in textSearchExts &&
                            child.length() in 1L..(512L * 1024)
                        ) {
                            runCatching {
                                child.readText().lowercase(Locale.getDefault()).contains(trimmed)
                            }.getOrDefault(false)
                        } else false

                        if (item != null && categoryMatches && (nameMatches || contentMatches)) {
                            results.add(item)
                            if (results.size >= maxResults) break
                        }
                    }
                    if (isDir) {
                        queue.addLast(child)
                    }
                }
            }
            AppResult.Success(results.sortedByDescending { it.lastModifiedMs })
        } catch (e: Exception) {
            AppLogger.e("LocalFileDataSource", "Search failed", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    fun analyzeStorageStream(
        rootPath: String,
        maxLargeFiles: Int = 20,
        emitEveryFiles: Int = 350
    ): Flow<AppResult<StorageBreakdown>> = flow {
        try {
            val root = File(rootPath)
            if (!root.exists()) {
                emit(AppResult.Failure(ErrorReason.NOT_FOUND, rootPath))
                return@flow
            }
            val statFs = StatFs(root.absolutePath)
            val totalBytes = statFs.totalBytes
            val freeBytes = statFs.availableBytes
            val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)

            val bytesByCat = mutableMapOf<FileCategory, Long>()
            val countByCat = mutableMapOf<FileCategory, Int>()
            val largeFiles = mutableListOf<FileItem>()
            var scanned = 0
            var lastEmitted = 0

            fun buildSnapshot(): StorageBreakdown {
                val categories = bytesByCat.entries
                    .map { (cat, bytes) -> StorageCategoryStat(cat, bytes, countByCat[cat] ?: 0) }
                    .sortedByDescending { it.bytes }
                val topLarge = largeFiles.sortedByDescending { it.sizeBytes }.take(maxLargeFiles)
                return StorageBreakdown(totalBytes, freeBytes, usedBytes, categories, topLarge)
            }

            val queue = ArrayDeque<File>()
            queue.add(root)
            while (queue.isNotEmpty()) {
                kotlin.coroutines.coroutineContext.ensureActive()
                val dir = queue.removeFirst()
                if (dir.name == TrashManager.TRASH_DIR_NAME) continue
                val children = dir.listFiles() ?: continue
                for (child in children) {
                    if (child.isDirectory) {
                        queue.addLast(child)
                    } else {
                        val size = child.length()
                        val ext = child.extension.lowercase(Locale.ROOT)
                        val cat = detectCategory(ext)
                        bytesByCat[cat] = (bytesByCat[cat] ?: 0L) + size
                        countByCat[cat] = (countByCat[cat] ?: 0) + 1
                        if (size >= 10L * 1024 * 1024) {
                            largeFiles.add(
                                FileItem(
                                    name = child.name,
                                    path = child.absolutePath,
                                    isDirectory = false,
                                    sizeBytes = size,
                                    lastModifiedMs = child.lastModified(),
                                    extension = ext,
                                    isHidden = child.isHidden,
                                    category = cat,
                                    childCount = null,
                                    isLocked = false
                                )
                            )
                        }
                        scanned++
                        if (scanned - lastEmitted >= emitEveryFiles) {
                            lastEmitted = scanned
                            emit(AppResult.Success(buildSnapshot()))
                        }
                    }
                }
            }
            emit(AppResult.Success(buildSnapshot()))
        } catch (e: Exception) {
            AppLogger.e("LocalFileDataSource", "Storage analysis stream failed", e)
            emit(AppResult.Failure(ErrorReason.IO_ERROR, e.message))
        }
    }.flowOn(Dispatchers.IO)

    fun findDuplicatesStream(rootPath: String): Flow<AppResult<List<DuplicateGroup>>> = flow {
        val root = File(rootPath)
        if (!root.exists() || !root.isDirectory) {
            emit(AppResult.Failure(ErrorReason.NOT_FOUND, rootPath))
            return@flow
        }
        try {
            val bySize = HashMap<Long, MutableList<File>>()
            val stack = ArrayDeque<File>()
            stack.add(root)
            var visited = 0
            while (stack.isNotEmpty() && visited < 40_000) {
                kotlin.coroutines.coroutineContext.ensureActive()
                val dir = stack.removeLast()
                val name = dir.name
                if (name == TrashManager.TRASH_DIR_NAME || name == "Android") continue
                val children = dir.listFiles() ?: continue
                for (child in children) {
                    visited++
                    if (child.isDirectory) {
                        if (!child.name.startsWith(".")) stack.add(child)
                    } else {
                        val len = child.length()
                        if (len > 0L) {
                            bySize.getOrPut(len) { mutableListOf() }.add(child)
                        }
                    }
                }
            }

            val candidates = bySize.filterValues { it.size >= 2 }
            val byHash = HashMap<String, MutableList<FileItem>>()
            val buffer = ByteArray(16 * 1024)
            var lastGroupCount = 0

            fun buildGroups(): List<DuplicateGroup> = byHash.entries
                .filter { it.value.size >= 2 }
                .map { (key, items) ->
                    DuplicateGroup(
                        hash = key.substringAfter('_'),
                        sizeBytes = items.first().sizeBytes,
                        files = items.sortedByDescending { it.lastModifiedMs }
                    )
                }
                .sortedByDescending { it.reclaimableBytes }

            for ((size, files) in candidates) {
                for (file in files) {
                    kotlin.coroutines.coroutineContext.ensureActive()
                    val digest = runCatching {
                        val md = MessageDigest.getInstance("SHA-256")
                        FileInputStream(file).use { fis ->
                            var read = fis.read(buffer)
                            while (read > 0) {
                                md.update(buffer, 0, read)
                                read = fis.read(buffer)
                            }
                        }
                        md.digest().joinToString("") { "%02x".format(it) }
                    }.getOrNull() ?: continue
                    val key = "${size}_$digest"
                    val list = byHash.getOrPut(key) { mutableListOf() }
                    list.add(file.toFileItem(includeChildCount = false))
                    if (list.size == 2) {
                        val currentGroupCount = byHash.values.count { it.size >= 2 }
                        if (currentGroupCount > lastGroupCount) {
                            lastGroupCount = currentGroupCount
                            emit(AppResult.Success(buildGroups()))
                        }
                    }
                }
            }
            emit(AppResult.Success(buildGroups()))
        } catch (e: Exception) {
            AppLogger.e("LocalFileDataSource", "Duplicate stream scan failed", e)
            emit(AppResult.Failure(ErrorReason.IO_ERROR, e.message))
        }
    }.flowOn(Dispatchers.IO)

    fun searchFilesStream(
        rootPath: String,
        query: String,
        showHidden: Boolean,
        filter: SearchFilter = SearchFilter()
    ): Flow<AppResult<List<FileItem>>> = flow {
        val hasOnlyNameQuery = query.isNotBlank() && !filter.isActive

        if (hasOnlyNameQuery) {
            var emittedAny = false
            MediaStoreQueryHelper.querySearchStream(
                context = context,
                rootPath = rootPath,
                query = query,
                showHidden = showHidden,
                maxResults = 300,
                batchSize = 25
            ).collect { batch ->
                if (batch.isNotEmpty()) {
                    emittedAny = true
                    emit(AppResult.Success(batch))
                }
            }
            if (emittedAny) return@flow
        }

        emit(searchFiles(rootPath, query, showHidden, filter))
    }.flowOn(Dispatchers.IO)

        suspend fun analyzeStorage(rootPath: String, maxLargeFiles: Int = 20): AppResult<StorageBreakdown> =
        withContext(Dispatchers.IO) {
            try {
                val root = File(rootPath)
                if (!root.exists()) return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, rootPath)

                val statFs = StatFs(root.absolutePath)
                val totalBytes = statFs.totalBytes
                val freeBytes = statFs.availableBytes
                val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)

                val bytesByCat = mutableMapOf<FileCategory, Long>()
                val countByCat = mutableMapOf<FileCategory, Int>()
                val largeFiles = mutableListOf<FileItem>()

                val queue = ArrayDeque<File>()
                queue.add(root)
                while (queue.isNotEmpty()) {
                    coroutineContext.ensureActive()
                    val dir = queue.removeFirst()
                    if (dir.name == TrashManager.TRASH_DIR_NAME) continue
                    val children = dir.listFiles() ?: continue
                    for (child in children) {
                        if (child.isDirectory) {
                            queue.addLast(child)
                        } else {
                            val item = child.toFileItem()
                            bytesByCat[item.category] = (bytesByCat[item.category] ?: 0L) + item.sizeBytes
                            countByCat[item.category] = (countByCat[item.category] ?: 0) + 1
                            if (item.sizeBytes >= 10L * 1024 * 1024) {
                                largeFiles.add(item)
                            }
                        }
                    }
                }

                val categories = bytesByCat.entries
                    .map { (cat, bytes) ->
                        StorageCategoryStat(cat, bytes, countByCat[cat] ?: 0)
                    }
                    .sortedByDescending { it.bytes }

                val topLarge = largeFiles
                    .sortedByDescending { it.sizeBytes }
                    .take(maxLargeFiles)

                AppResult.Success(
                    StorageBreakdown(
                        totalBytes = totalBytes,
                        freeBytes = freeBytes,
                        usedBytes = usedBytes,
                        categories = categories,
                        largeFiles = topLarge
                    )
                )
            } catch (e: Exception) {
                AppLogger.e("LocalFileDataSource", "Storage analysis failed", e)
                AppResult.Failure(ErrorReason.IO_ERROR, e.message)
            }
        }

    private fun copyRecursiveVerified(src: File, dest: File): Boolean {
        return try {
            if (src.isDirectory) {
                if (dest.exists() && !dest.isDirectory) {
                    val backup = File(dest.parentFile, ".vm_bak_${System.nanoTime()}_${dest.name}")
                    if (!dest.renameTo(backup)) return false
                    if (!dest.mkdirs()) {
                        backup.renameTo(dest)
                        return false
                    }
                    var allOk = true
                    src.listFiles()?.forEach { child ->
                        if (!copyRecursiveVerified(child, File(dest, child.name))) allOk = false
                    }
                    if (allOk) backup.deleteRecursively() else {
                        dest.deleteRecursively()
                        backup.renameTo(dest)
                    }
                    allOk
                } else {
                    if (!dest.exists() && !dest.mkdirs()) return false
                    var allOk = true
                    src.listFiles()?.forEach { child ->
                        if (!copyRecursiveVerified(child, File(dest, child.name))) allOk = false
                    }
                    allOk
                }
            } else {
                val parent = dest.parentFile ?: return false
                if (!parent.exists() && !parent.mkdirs()) return false
                val tmp = File(parent, ".vm_tmp_${System.nanoTime()}_${dest.name}")
                FileInputStream(src).use { input ->
                    FileOutputStream(tmp).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                        output.fd.sync()
                    }
                }
                if (!tmp.exists() || tmp.length() != src.length()) {
                    tmp.delete()
                    return false
                }
                if (dest.exists()) {
                    val backup = File(parent, ".vm_bak_${System.nanoTime()}_${dest.name}")
                    if (dest.isDirectory) {
                        if (!dest.renameTo(backup)) {
                            tmp.delete()
                            return false
                        }
                    } else if (!dest.renameTo(backup)) {
                        tmp.delete()
                        return false
                    }
                    if (tmp.renameTo(dest)) {
                        backup.deleteRecursively()
                        true
                    } else {
                        tmp.delete()
                        backup.renameTo(dest)
                        false
                    }
                } else {
                    if (tmp.renameTo(dest)) true else {
                        tmp.delete()
                        false
                    }
                }
            }
        } catch (e: Exception) {
            AppLogger.e("LocalFileDataSource", "Verified copy failed for ${src.name}", e)
            false
        }
    }

    private fun resolveUniqueTarget(destDir: File, originalName: String): File {
        var candidate = File(destDir, originalName)
        if (!candidate.exists()) return candidate
        val dotIndex = originalName.lastIndexOf('.')
        val base = if (dotIndex > 0) originalName.substring(0, dotIndex) else originalName
        val ext = if (dotIndex > 0) originalName.substring(dotIndex) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(destDir, "$base ($counter)$ext")
            counter++
        }
        return candidate
    }

    private fun buildStorageRoot(name: String, dir: File, isRemovable: Boolean): StorageRoot {
        return try {
            val stat = StatFs(dir.absolutePath)
            StorageRoot(
                name = name,
                path = dir.absolutePath,
                totalBytes = stat.totalBytes,
                freeBytes = stat.availableBytes,
                isRemovable = isRemovable
            )
        } catch (_: Exception) {
            StorageRoot(name = name, path = dir.absolutePath, totalBytes = 0L, freeBytes = 0L, isRemovable = isRemovable)
        }
    }

    private fun notifyMediaScanner(paths: List<String>) {
        if (paths.isEmpty()) return
        runCatching {
            MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
        }
    }

    private fun extractVolumeRoot(appDir: File): File? {
        val path = appDir.absolutePath
        val marker = "/Android/data/"
        val idx = path.indexOf(marker)
        return if (idx > 0) File(path.substring(0, idx)) else null
    }


    suspend fun findDuplicates(rootPath: String): AppResult<List<DuplicateGroup>> = withContext(Dispatchers.IO) {
        val root = File(rootPath)
        if (!root.exists() || !root.isDirectory) {
            return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, rootPath)
        }
        try {
            val bySize = HashMap<Long, MutableList<File>>()
            val stack = ArrayDeque<File>()
            stack.add(root)
            var visited = 0
            while (stack.isNotEmpty() && visited < 40_000) {
                coroutineContext.ensureActive()
                val dir = stack.removeLast()
                val name = dir.name
                if (name == TrashManager.TRASH_DIR_NAME || name == "Android") continue
                val children = dir.listFiles() ?: continue
                for (child in children) {
                    visited++
                    if (child.isDirectory) {
                        if (!child.name.startsWith(".")) stack.add(child)
                    } else {
                        val len = child.length()
                        if (len > 0L) {
                            bySize.getOrPut(len) { mutableListOf() }.add(child)
                        }
                    }
                }
            }

            val candidates = bySize.filterValues { it.size >= 2 }
            val byHash = HashMap<String, MutableList<FileItem>>()
            val buffer = ByteArray(16 * 1024)
            for ((size, files) in candidates) {
                for (file in files) {
                    coroutineContext.ensureActive()
                    val digest = runCatching {
                        val md = MessageDigest.getInstance("SHA-256")
                        FileInputStream(file).use { fis ->
                            var read = fis.read(buffer)
                            while (read > 0) {
                                md.update(buffer, 0, read)
                                read = fis.read(buffer)
                            }
                        }
                        md.digest().joinToString("") { "%02x".format(it) }
                    }.getOrNull() ?: continue
                    val key = "${size}_$digest"
                    byHash.getOrPut(key) { mutableListOf() }.add(file.toFileItem())
                }
            }

            val groups = byHash.entries
                .filter { it.value.size >= 2 }
                .map { (key, items) ->
                    val size = items.first().sizeBytes
                    DuplicateGroup(
                        hash = key.substringAfter('_'),
                        sizeBytes = size,
                        files = items.sortedByDescending { it.lastModifiedMs }
                    )
                }
                .sortedByDescending { it.reclaimableBytes }

            AppResult.Success(groups)
        } catch (e: Exception) {
            AppLogger.e("LocalFileDataSource", "Duplicate scan failed", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    private fun buildComparator(field: SortField, order: SortOrder): Comparator<FileItem> {
        return Comparator { a, b ->
            if (a.isDirectory != b.isDirectory) {
                return@Comparator if (a.isDirectory) -1 else 1
            }
            val cmp = when (field) {
                SortField.NAME -> a.name.compareTo(b.name, ignoreCase = true)
                SortField.DATE -> a.lastModifiedMs.compareTo(b.lastModifiedMs)
                SortField.SIZE -> a.sizeBytes.compareTo(b.sizeBytes)
                SortField.TYPE -> a.extension.compareTo(b.extension, ignoreCase = true)
            }
            if (order == SortOrder.ASCENDING) cmp else -cmp
        }
    }

    companion object {
        fun File.toFileItem(includeChildCount: Boolean = true): FileItem {
            val ext = if (isDirectory) "" else extension.lowercase(Locale.ROOT)
            val category = if (isDirectory) FileCategory.FOLDER else detectCategory(ext)
            val locked = isDirectory && PrivacyVaultManager.isFolderLocked(this)
            val children = if (includeChildCount && isDirectory && !locked && canRead()) list()?.size else null
            return FileItem(
                name = name,
                path = absolutePath,
                isDirectory = isDirectory,
                sizeBytes = if (isDirectory) 0L else length(),
                lastModifiedMs = lastModified(),
                extension = ext,
                isHidden = isHidden,
                category = category,
                childCount = children,
                isLocked = locked
            )
        }

        fun detectCategory(ext: String): FileCategory = when (ext.lowercase(Locale.ROOT)) {
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "svg" -> FileCategory.IMAGE
            "mp4", "mkv", "avi", "mov", "webm", "3gp" -> FileCategory.VIDEO
            "mp3", "wav", "ogg", "flac", "aac", "m4a" -> FileCategory.AUDIO
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "rtf" -> FileCategory.DOCUMENT
            "apk", "apks", "xapk" -> FileCategory.APK
            "zip", "rar", "7z", "tar", "gz", "mic" -> FileCategory.ARCHIVE
            "kt", "java", "py", "js", "ts", "json", "xml", "html", "css", "sh", "yml", "yaml", "log" -> FileCategory.CODE
            else -> FileCategory.OTHER
        }
    }
}
