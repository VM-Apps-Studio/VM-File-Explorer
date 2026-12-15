package com.vm.fileexplorer.data.filesystem

import com.vm.fileexplorer.core.common.AppLogger
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.ErrorReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext

class ZipEngine {

    companion object {
        const val ZIP_SCHEME = "zip://"
        const val ZIP_SEP = "!/"

        fun isVirtualZipPath(path: String): Boolean = path.startsWith(ZIP_SCHEME)

        fun buildVirtualPath(zipFilePath: String, innerPath: String = ""): String {
            val cleanInner = innerPath.trim('/')
            return "$ZIP_SCHEME$zipFilePath$ZIP_SEP$cleanInner"
        }

        /** Returns (zipFilePath, innerPath) or null if not a virtual ZIP path. */
        fun parseVirtualPath(virtualPath: String): Pair<String, String>? {
            if (!isVirtualZipPath(virtualPath)) return null
            val withoutScheme = virtualPath.removePrefix(ZIP_SCHEME)
            val sepIdx = withoutScheme.indexOf(ZIP_SEP)
            if (sepIdx < 0) return withoutScheme to ""
            val zipPath = withoutScheme.substring(0, sepIdx)
            val inner = withoutScheme.substring(sepIdx + ZIP_SEP.length).trim('/')
            return zipPath to inner
        }
    }

    suspend fun listZipEntries(
        virtualPath: String,
        sortField: SortField,
        sortOrder: SortOrder
    ): AppResult<List<FileItem>> = withContext(Dispatchers.IO) {
        val parsed = parseVirtualPath(virtualPath)
            ?: return@withContext AppResult.Failure(ErrorReason.INVALID_INPUT, virtualPath)
        val (zipPath, innerDir) = parsed
        val file = File(zipPath)
        if (!file.exists()) return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, zipPath)

        try {
            val prefix = if (innerDir.isEmpty()) "" else "$innerDir/"
            val seenDirs = linkedSetOf<String>()
            val items = mutableListOf<FileItem>()

            ZipFile(file).use { zf ->
                val entries = zf.entries()
                while (entries.hasMoreElements()) {
                    coroutineContext.ensureActive()
                    val entry = entries.nextElement()
                    val name = entry.name.trimStart('/')
                    if (!name.startsWith(prefix)) continue
                    val rest = name.removePrefix(prefix).trimEnd('/')
                    if (rest.isEmpty()) continue

                    val slashIdx = rest.indexOf('/')
                    if (slashIdx >= 0 || entry.isDirectory) {
                        val dirName = if (slashIdx >= 0) rest.substring(0, slashIdx) else rest
                        if (seenDirs.add(dirName)) {
                            val dirInner = if (prefix.isEmpty()) dirName else "$prefix$dirName"
                            items.add(
                                FileItem(
                                    name = dirName,
                                    path = buildVirtualPath(zipPath, dirInner),
                                    isDirectory = true,
                                    sizeBytes = 0L,
                                    lastModifiedMs = entry.time.coerceAtLeast(0L),
                                    extension = "",
                                    isHidden = dirName.startsWith("."),
                                    category = FileCategory.FOLDER,
                                    childCount = null
                                )
                            )
                        }
                    } else {
                        val ext = rest.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        items.add(
                            FileItem(
                                name = rest,
                                path = buildVirtualPath(zipPath, "$prefix$rest"),
                                isDirectory = false,
                                sizeBytes = entry.size.coerceAtLeast(0L),
                                lastModifiedMs = entry.time.coerceAtLeast(0L),
                                extension = ext,
                                isHidden = rest.startsWith("."),
                                category = LocalFileDataSource.detectCategory(ext)
                            )
                        )
                    }
                }
            }

            val comparator = Comparator<FileItem> { a, b ->
                if (a.isDirectory != b.isDirectory) return@Comparator if (a.isDirectory) -1 else 1
                val cmp = when (sortField) {
                    SortField.NAME -> a.name.compareTo(b.name, ignoreCase = true)
                    SortField.DATE -> a.lastModifiedMs.compareTo(b.lastModifiedMs)
                    SortField.SIZE -> a.sizeBytes.compareTo(b.sizeBytes)
                    SortField.TYPE -> a.extension.compareTo(b.extension, ignoreCase = true)
                }
                if (sortOrder == SortOrder.ASCENDING) cmp else -cmp
            }
            AppResult.Success(items.sortedWith(comparator))
        } catch (e: Exception) {
            AppLogger.e("ZipEngine", "Failed to browse ZIP: $zipPath", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun extractSingleEntryToCache(
        virtualPath: String,
        cacheDir: File
    ): AppResult<File> = withContext(Dispatchers.IO) {
        val parsed = parseVirtualPath(virtualPath)
            ?: return@withContext AppResult.Failure(ErrorReason.INVALID_INPUT, virtualPath)
        val (zipPath, innerEntry) = parsed
        val zipFile = File(zipPath)
        if (!zipFile.exists()) return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, zipPath)

        try {
            val previewRoot = File(cacheDir, "zip_preview").apply { mkdirs() }
            val safeName = File(innerEntry).name
            val outFile = File(previewRoot, safeName)
            if (!outFile.canonicalPath.startsWith(previewRoot.canonicalPath + File.separator)) {
                return@withContext AppResult.Failure(ErrorReason.INVALID_INPUT, "Unsafe entry")
            }

            ZipFile(zipFile).use { zf ->
                val entry = zf.getEntry(innerEntry) ?: zf.getEntry("/$innerEntry")
                    ?: return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, innerEntry)
                zf.getInputStream(entry).use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
            }
            AppResult.Success(outFile)
        } catch (e: Exception) {
            AppLogger.e("ZipEngine", "Single entry extract failed", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun createZip(
        sourcePaths: List<String>,
        destZipPath: String,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<File> = withContext(Dispatchers.IO) {
        val destFile = File(destZipPath)
        try {
            destFile.parentFile?.mkdirs()
            val filesToZip = collectFiles(sourcePaths)
            val total = filesToZip.size.coerceAtLeast(1)

            ZipOutputStream(BufferedOutputStream(FileOutputStream(destFile))).use { zos ->
                filesToZip.forEachIndexed { index, (file, entryName) ->
                    coroutineContext.ensureActive()
                    onProgress(FileOperationProgress(file.name, index + 1, total))
                    if (file.isDirectory) {
                        zos.putNextEntry(ZipEntry("$entryName/"))
                        zos.closeEntry()
                    } else {
                        zos.putNextEntry(ZipEntry(entryName))
                        FileInputStream(file).use { fis ->
                            fis.copyTo(zos, bufferSize = 16 * 1024)
                        }
                        zos.closeEntry()
                    }
                }
            }
            AppResult.Success(destFile)
        } catch (e: Exception) {
            AppLogger.e("ZipEngine", "ZIP creation failed", e)
            destFile.delete()
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun extractZip(
        zipPath: String,
        destDirPath: String,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        val zipFile = File(zipPath)
        if (!zipFile.exists()) return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, zipPath)

        val destDir = File(destDirPath)
        if (!destDir.exists()) destDir.mkdirs()
        val canonicalDestDir = destDir.canonicalPath + File.separator

        var extractedCount = 0
        try {
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    coroutineContext.ensureActive()
                    val outFile = File(destDir, entry.name)
                    val canonicalOut = outFile.canonicalPath
                    if (!canonicalOut.startsWith(canonicalDestDir) && canonicalOut != destDir.canonicalPath) {
                        throw SecurityException("Blocked unsafe ZIP entry: ${entry.name}")
                    }

                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            zis.copyTo(fos, bufferSize = 16 * 1024)
                        }
                        extractedCount++
                        onProgress(FileOperationProgress(outFile.name, extractedCount, extractedCount))
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            AppResult.Success(extractedCount)
        } catch (se: SecurityException) {
            AppLogger.e("ZipEngine", "Zip Slip blocked", se)
            AppResult.Failure(ErrorReason.INVALID_INPUT, se.message)
        } catch (e: Exception) {
            AppLogger.e("ZipEngine", "ZIP extraction failed", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    private fun collectFiles(sourcePaths: List<String>): List<Pair<File, String>> {
        val list = mutableListOf<Pair<File, String>>()
        sourcePaths.forEach { path ->
            val root = File(path)
            if (root.exists()) {
                val baseParent = root.parentFile?.absolutePath ?: ""
                walk(root, baseParent, list)
            }
        }
        return list
    }

    private fun walk(file: File, baseParent: String, out: MutableList<Pair<File, String>>) {
        val relative = file.absolutePath.removePrefix(baseParent).trimStart(File.separatorChar)
        if (file.isDirectory) {
            val children = file.listFiles()
            if (children.isNullOrEmpty()) {
                out.add(file to relative)
            } else {
                children.forEach { walk(it, baseParent, out) }
            }
        } else {
            out.add(file to relative)
        }
    }
}
