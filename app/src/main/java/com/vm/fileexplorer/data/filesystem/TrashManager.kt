package com.vm.fileexplorer.data.filesystem

import android.content.Context
import android.media.MediaScannerConnection
import com.vm.fileexplorer.core.common.AppLogger
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.ErrorReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class TrashItem(
    val id: String,
    val originalPath: String,
    val originalName: String,
    val trashedPath: String,
    val deletedAtMs: Long,
    val isDirectory: Boolean,
    val sizeBytes: Long
)

class TrashManager(
    private val context: Context,
    private val primaryRootProvider: () -> String
) {

    companion object {
        const val TRASH_VIRTUAL_PATH = "trash://root"
        const val TRASH_DIR_NAME = ".VM_Trash"
        private const val INDEX_FILE_NAME = "trash_index.tsv"
    }

    private fun trashDir(): File = File(primaryRootProvider(), TRASH_DIR_NAME).apply {
        if (!exists()) mkdirs()
    }

    private fun indexFile(): File = File(trashDir(), INDEX_FILE_NAME)

    suspend fun moveToTrash(
        paths: List<String>,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        try {
            val dir = trashDir()
            val dirCanon = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            val existing = readIndex().toMutableList()
            val scanned = mutableListOf<String>()
            var moved = 0
            val total = paths.size

            paths.forEachIndexed { index, path ->
                val src = File(path)
                if (!src.exists()) return@forEachIndexed
                val srcCanon = runCatching { src.canonicalPath }.getOrDefault(src.absolutePath)
                if (srcCanon == dirCanon || srcCanon.startsWith("$dirCanon${File.separator}")) {
                    return@forEachIndexed
                }
                onProgress(FileOperationProgress(src.name, index, total))

                val id = UUID.randomUUID().toString().take(8)
                val dest = File(dir, "${id}_${src.name}")
                val size = if (src.isDirectory) 0L else src.length()
                val isDir = src.isDirectory

                val success = if (src.renameTo(dest)) {
                    true
                } else {
                    val copied = src.copyRecursively(dest, overwrite = true)
                    if (copied && src.deleteRecursively()) {
                        true
                    } else {
                        dest.deleteRecursively()
                        false
                    }
                }
                if (success) {
                    scanned.add(src.absolutePath)
                    existing.add(
                        TrashItem(
                            id = id,
                            originalPath = src.absolutePath,
                            originalName = src.name,
                            trashedPath = dest.absolutePath,
                            deletedAtMs = System.currentTimeMillis(),
                            isDirectory = isDir,
                            sizeBytes = size
                        )
                    )
                    moved++
                }
                onProgress(FileOperationProgress(src.name, index + 1, total))
            }
            if (moved > 0) {
                writeIndex(existing)
                runCatching {
                    MediaScannerConnection.scanFile(context, scanned.toTypedArray(), null, null)
                }
            }
            if (paths.isNotEmpty() && moved == 0) {
                AppResult.Failure(ErrorReason.IO_ERROR, "Could not move selected item(s) to Recycle Bin")
            } else {
                AppResult.Success(moved)
            }
        } catch (e: Exception) {
            AppLogger.e("TrashManager", "Move to trash failed", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun listTrash(): AppResult<List<TrashItem>> = withContext(Dispatchers.IO) {
        try {
            val items = readIndex().filter { File(it.trashedPath).exists() }
                .sortedByDescending { it.deletedAtMs }
            AppResult.Success(items)
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun restoreItem(item: TrashItem): AppResult<File> = withContext(Dispatchers.IO) {
        try {
            val trashed = File(item.trashedPath)
            if (!trashed.exists()) return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, item.originalName)

            val origFile = File(item.originalPath)
            origFile.parentFile?.mkdirs()
            val target = if (origFile.exists()) {
                File(origFile.parentFile, "restored_${item.originalName}")
            } else {
                origFile
            }
            val ok = trashed.renameTo(target) || (trashed.copyRecursively(target, overwrite = true) && trashed.deleteRecursively())
            if (!ok) return@withContext AppResult.Failure(ErrorReason.IO_ERROR, "Restore failed")

            val updated = readIndex().filterNot { it.id == item.id }
            writeIndex(updated)
            runCatching {
                MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), null, null)
            }
            AppResult.Success(target)
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun deletePermanently(item: TrashItem): AppResult<Unit> = withContext(Dispatchers.IO) {
        try {
            File(item.trashedPath).deleteRecursively()
            writeIndex(readIndex().filterNot { it.id == item.id })
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun emptyTrash(): AppResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val dir = trashDir()
            dir.listFiles()?.forEach { it.deleteRecursively() }
            writeIndex(emptyList())
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    private fun readIndex(): List<TrashItem> {
        val f = indexFile()
        if (!f.exists()) return emptyList()
        return f.readLines().mapNotNull { line ->
            val parts = line.split("\t")
            if (parts.size < 7) null else TrashItem(
                id = parts[0],
                originalPath = parts[1],
                originalName = parts[2],
                trashedPath = parts[3],
                deletedAtMs = parts[4].toLongOrNull() ?: 0L,
                isDirectory = parts[5].toBooleanStrictOrNull() ?: false,
                sizeBytes = parts[6].toLongOrNull() ?: 0L
            )
        }
    }

    private fun writeIndex(items: List<TrashItem>) {
        val lines = items.map { item ->
            listOf(
                item.id,
                item.originalPath.replace("\t", " "),
                item.originalName.replace("\t", " "),
                item.trashedPath.replace("\t", " "),
                item.deletedAtMs.toString(),
                item.isDirectory.toString(),
                item.sizeBytes.toString()
            ).joinToString("\t")
        }
        indexFile().writeText(lines.joinToString("\n"))
    }
}
