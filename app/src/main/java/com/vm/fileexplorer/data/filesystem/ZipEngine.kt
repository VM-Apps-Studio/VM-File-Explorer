package com.vm.fileexplorer.data.filesystem

import com.vm.fileexplorer.core.common.AppLogger
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.ErrorReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile as Zip4jFile
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import java.io.BufferedOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext

class ZipEngine {

    companion object {
        const val ZIP_SCHEME = "zip://"
        const val ZIP_SEP = "!/"
        const val PASSWORD_REQUIRED_TOKEN = "PASSWORD_REQUIRED"

        private val SUPPORTED_ARCHIVE_EXTS = setOf("zip", "rar", "tar", "gz", "tgz")

        fun isSupportedArchive(fileName: String): Boolean {
            val lower = fileName.lowercase(Locale.ROOT)
            return SUPPORTED_ARCHIVE_EXTS.any { lower.endsWith(".$it") } || lower.endsWith(".tar.gz")
        }

        fun isVirtualZipPath(path: String): Boolean = path.startsWith(ZIP_SCHEME)

        fun buildVirtualPath(archiveFilePath: String, innerPath: String = ""): String {
            val cleanInner = innerPath.trim('/')
            return "$ZIP_SCHEME$archiveFilePath$ZIP_SEP$cleanInner"
        }

        fun parseVirtualPath(virtualPath: String): Pair<String, String>? {
            if (!isVirtualZipPath(virtualPath)) return null
            val withoutScheme = virtualPath.removePrefix(ZIP_SCHEME)
            val sepIdx = withoutScheme.indexOf(ZIP_SEP)
            if (sepIdx < 0) return withoutScheme to ""
            val archivePath = withoutScheme.substring(0, sepIdx)
            val inner = withoutScheme.substring(sepIdx + ZIP_SEP.length).trim('/')
            return archivePath to inner
        }
    }

    suspend fun listZipEntries(
        virtualPath: String,
        sortField: SortField,
        sortOrder: SortOrder,
        password: String? = null
    ): AppResult<List<FileItem>> = withContext(Dispatchers.IO) {
        val parsed = parseVirtualPath(virtualPath)
            ?: return@withContext AppResult.Failure(ErrorReason.INVALID_INPUT, virtualPath)
        val (archivePath, innerDir) = parsed
        val file = File(archivePath)
        if (!file.exists()) return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, archivePath)

        val lower = file.name.lowercase(Locale.ROOT)
        if (lower.endsWith(".tar") || lower.endsWith(".tar.gz") || lower.endsWith(".tgz")) {
            return@withContext listTarEntries(file, innerDir, sortField, sortOrder)
        }

        try {
            val zf = if (!password.isNullOrEmpty()) Zip4jFile(file, password.toCharArray()) else Zip4jFile(file)
            val headers = zf.fileHeaders
            val prefix = if (innerDir.isEmpty()) "" else "$innerDir/"
            val seenDirs = linkedSetOf<String>()
            val items = mutableListOf<FileItem>()

            for (header in headers) {
                coroutineContext.ensureActive()
                val name = header.fileName.trimStart('/')
                if (!name.startsWith(prefix)) continue
                val rest = name.removePrefix(prefix).trimEnd('/')
                if (rest.isEmpty()) continue

                val slashIdx = rest.indexOf('/')
                if (slashIdx >= 0 || header.isDirectory) {
                    val dirName = if (slashIdx >= 0) rest.substring(0, slashIdx) else rest
                    if (seenDirs.add(dirName)) {
                        val dirInner = if (prefix.isEmpty()) dirName else "$prefix$dirName"
                        items.add(
                            FileItem(
                                name = dirName,
                                path = buildVirtualPath(archivePath, dirInner),
                                isDirectory = true,
                                sizeBytes = 0L,
                                lastModifiedMs = header.lastModifiedTimeEpoch.coerceAtLeast(0L),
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
                            path = buildVirtualPath(archivePath, "$prefix$rest"),
                            isDirectory = false,
                            sizeBytes = header.uncompressedSize.coerceAtLeast(0L),
                            lastModifiedMs = header.lastModifiedTimeEpoch.coerceAtLeast(0L),
                            extension = ext,
                            isHidden = rest.startsWith("."),
                            category = LocalFileDataSource.detectCategory(ext)
                        )
                    )
                }
            }
            AppResult.Success(items.sortedWith(buildComparator(sortField, sortOrder)))
        } catch (ze: ZipException) {
            if (ze.type == ZipException.Type.WRONG_PASSWORD) {
                AppResult.Failure(ErrorReason.PERMISSION_DENIED, PASSWORD_REQUIRED_TOKEN)
            } else {
                AppLogger.e("ZipEngine", "Failed to browse ZIP: $archivePath", ze)
                AppResult.Failure(ErrorReason.IO_ERROR, ze.message)
            }
        } catch (e: Exception) {
            AppLogger.e("ZipEngine", "Failed to browse ZIP: $archivePath", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    private suspend fun listTarEntries(
        file: File,
        innerDir: String,
        sortField: SortField,
        sortOrder: SortOrder
    ): AppResult<List<FileItem>> = withContext(Dispatchers.IO) {
        try {
            val prefix = if (innerDir.isEmpty()) "" else "$innerDir/"
            val seenDirs = linkedSetOf<String>()
            val items = mutableListOf<FileItem>()

            openTarStream(file).use { tis ->
                var entry: TarArchiveEntry? = tis.nextEntry
                while (entry != null) {
                    coroutineContext.ensureActive()
                    val name = entry.name.trimStart('/')
                    if (name.startsWith(prefix)) {
                        val rest = name.removePrefix(prefix).trimEnd('/')
                        if (rest.isNotEmpty()) {
                            val slashIdx = rest.indexOf('/')
                            if (slashIdx >= 0 || entry.isDirectory) {
                                val dirName = if (slashIdx >= 0) rest.substring(0, slashIdx) else rest
                                if (seenDirs.add(dirName)) {
                                    val dirInner = if (prefix.isEmpty()) dirName else "$prefix$dirName"
                                    items.add(
                                        FileItem(
                                            name = dirName,
                                            path = buildVirtualPath(file.absolutePath, dirInner),
                                            isDirectory = true,
                                            sizeBytes = 0L,
                                            lastModifiedMs = entry.lastModifiedDate?.time ?: 0L,
                                            extension = "",
                                            isHidden = dirName.startsWith("."),
                                            category = FileCategory.FOLDER
                                        )
                                    )
                                }
                            } else {
                                val ext = rest.substringAfterLast('.', "").lowercase(Locale.ROOT)
                                items.add(
                                    FileItem(
                                        name = rest,
                                        path = buildVirtualPath(file.absolutePath, "$prefix$rest"),
                                        isDirectory = false,
                                        sizeBytes = entry.size.coerceAtLeast(0L),
                                        lastModifiedMs = entry.lastModifiedDate?.time ?: 0L,
                                        extension = ext,
                                        isHidden = rest.startsWith("."),
                                        category = LocalFileDataSource.detectCategory(ext)
                                    )
                                )
                            }
                        }
                    }
                    entry = tis.nextEntry
                }
            }
            AppResult.Success(items.sortedWith(buildComparator(sortField, sortOrder)))
        } catch (e: Exception) {
            AppLogger.e("ZipEngine", "Failed to browse TAR: ${file.absolutePath}", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun extractSingleEntryToCache(
        virtualPath: String,
        cacheDir: File,
        password: String? = null
    ): AppResult<File> = withContext(Dispatchers.IO) {
        val parsed = parseVirtualPath(virtualPath)
            ?: return@withContext AppResult.Failure(ErrorReason.INVALID_INPUT, virtualPath)
        val (archivePath, innerEntry) = parsed
        val archiveFile = File(archivePath)
        if (!archiveFile.exists()) return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, archivePath)

        val previewRoot = File(cacheDir, "zip_preview").apply { mkdirs() }
        val safeName = File(innerEntry).name
        val outFile = File(previewRoot, safeName)
        if (!outFile.canonicalPath.startsWith(previewRoot.canonicalPath + File.separator)) {
            return@withContext AppResult.Failure(ErrorReason.INVALID_INPUT, "Unsafe entry")
        }

        val lower = archiveFile.name.lowercase(Locale.ROOT)
        if (lower.endsWith(".tar") || lower.endsWith(".tar.gz") || lower.endsWith(".tgz")) {
            return@withContext try {
                openTarStream(archiveFile).use { tis ->
                    var entry = tis.nextEntry
                    while (entry != null) {
                        if (entry.name.trim('/') == innerEntry.trim('/')) {
                            FileOutputStream(outFile).use { fos -> tis.copyTo(fos, 16 * 1024) }
                            return@withContext AppResult.Success(outFile)
                        }
                        entry = tis.nextEntry
                    }
                }
                AppResult.Failure(ErrorReason.NOT_FOUND, innerEntry)
            } catch (e: Exception) {
                AppResult.Failure(ErrorReason.IO_ERROR, e.message)
            }
        }

        try {
            val zf = if (!password.isNullOrEmpty()) Zip4jFile(archiveFile, password.toCharArray()) else Zip4jFile(archiveFile)
            val header = zf.getFileHeader(innerEntry) ?: zf.getFileHeader("/$innerEntry")
                ?: return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, innerEntry)
            if (header.isEncrypted && password.isNullOrEmpty()) {
                return@withContext AppResult.Failure(ErrorReason.PERMISSION_DENIED, PASSWORD_REQUIRED_TOKEN)
            }
            zf.getInputStream(header).use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output, 16 * 1024) }
            }
            AppResult.Success(outFile)
        } catch (ze: ZipException) {
            if (ze.type == ZipException.Type.WRONG_PASSWORD) {
                AppResult.Failure(ErrorReason.PERMISSION_DENIED, PASSWORD_REQUIRED_TOKEN)
            } else {
                AppResult.Failure(ErrorReason.IO_ERROR, ze.message)
            }
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun createZip(
        sourcePaths: List<String>,
        destZipPath: String,
        password: String? = null,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<File> = withContext(Dispatchers.IO) {
        val destFile = File(destZipPath)
        val lower = destFile.name.lowercase(Locale.ROOT)
        if (lower.endsWith(".tar.gz") || lower.endsWith(".tgz")) {
            return@withContext createTarArchive(sourcePaths, destFile, gzip = true, onProgress = onProgress)
        }
        if (lower.endsWith(".tar")) {
            return@withContext createTarArchive(sourcePaths, destFile, gzip = false, onProgress = onProgress)
        }
        try {
            destFile.parentFile?.mkdirs()
            if (destFile.exists()) destFile.delete()

            if (password.isNullOrEmpty()) {
                val entries = mutableListOf<Pair<File, String>>()
                sourcePaths.forEach { path ->
                    val root = File(path)
                    if (!root.exists()) return@forEach
                    if (root.isDirectory) {
                        entries.add(root to "${root.name}/")
                        root.walkTopDown().forEach { child ->
                            if (child != root) {
                                val rel = child.relativeTo(root.parentFile ?: root).path.replace('\\', '/')
                                entries.add(child to if (child.isDirectory) "$rel/" else rel)
                            }
                        }
                    } else {
                        entries.add(root to root.name)
                    }
                }
                val total = entries.size.coerceAtLeast(1)
                val buf = ByteArray(64 * 1024)
                ZipOutputStream(BufferedOutputStream(FileOutputStream(destFile), 64 * 1024)).use { zos ->
                    entries.forEachIndexed { index, (file, entryName) ->
                        coroutineContext.ensureActive()
                        onProgress(FileOperationProgress(file.name, index, total))
                        val ze = ZipEntry(entryName).apply { time = file.lastModified() }
                        zos.putNextEntry(ze)
                        if (file.isFile) {
                            BufferedInputStream(FileInputStream(file), 64 * 1024).use { fis ->
                                while (true) {
                                    val r = fis.read(buf)
                                    if (r <= 0) break
                                    zos.write(buf, 0, r)
                                }
                            }
                        }
                        zos.closeEntry()
                        onProgress(FileOperationProgress(file.name, index + 1, total))
                    }
                }
            } else {
                val zf = Zip4jFile(destFile, password.toCharArray())
                val params = ZipParameters().apply {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                    compressionLevel = CompressionLevel.FAST
                }
                val total = sourcePaths.size.coerceAtLeast(1)
                sourcePaths.forEachIndexed { index, path ->
                    coroutineContext.ensureActive()
                    val f = File(path)
                    if (!f.exists()) return@forEachIndexed
                    onProgress(FileOperationProgress(f.name, index, total))
                    if (f.isDirectory) zf.addFolder(f, params) else zf.addFile(f, params)
                    onProgress(FileOperationProgress(f.name, index + 1, total))
                }
            }
            AppResult.Success(destFile)
        } catch (e: Exception) {
            AppLogger.e("ZipEngine", "ZIP creation failed", e)
            destFile.delete()
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    private suspend fun createTarArchive(
        sourcePaths: List<String>,
        destFile: File,
        gzip: Boolean,
        onProgress: (FileOperationProgress) -> Unit
    ): AppResult<File> = withContext(Dispatchers.IO) {
        try {
            destFile.parentFile?.mkdirs()
            if (destFile.exists()) destFile.delete()
            val rawOut = BufferedOutputStream(FileOutputStream(destFile))
            val outStream = if (gzip) GzipCompressorOutputStream(rawOut) else rawOut
            TarArchiveOutputStream(outStream).use { tos ->
                tos.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                val total = sourcePaths.size.coerceAtLeast(1)
                sourcePaths.forEachIndexed { index, path ->
                    coroutineContext.ensureActive()
                    val f = File(path)
                    if (f.exists()) {
                        onProgress(FileOperationProgress(f.name, index + 1, total))
                        addFileToTar(tos, f, f.name)
                    }
                }
                tos.finish()
            }
            AppResult.Success(destFile)
        } catch (e: Exception) {
            AppLogger.e("ZipEngine", "TAR creation failed", e)
            destFile.delete()
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    private fun addFileToTar(tos: TarArchiveOutputStream, file: File, entryName: String) {
        if (file.isDirectory) {
            val dirEntry = TarArchiveEntry(file, "$entryName/")
            tos.putArchiveEntry(dirEntry)
            tos.closeArchiveEntry()
            file.listFiles()?.forEach { child ->
                addFileToTar(tos, child, "$entryName/${child.name}")
            }
        } else {
            val entry = TarArchiveEntry(file, entryName)
            tos.putArchiveEntry(entry)
            FileInputStream(file).use { fis -> fis.copyTo(tos, 16 * 1024) }
            tos.closeArchiveEntry()
        }
    }

    suspend fun addFilesToZip(
        zipPath: String,
        sourcePaths: List<String>,
        innerPrefix: String,
        password: String? = null
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val zf = if (!password.isNullOrEmpty()) Zip4jFile(zipPath, password.toCharArray()) else Zip4jFile(zipPath)
            val params = ZipParameters().apply {
                if (innerPrefix.isNotEmpty()) {
                    rootFolderNameInZip = innerPrefix.trim('/')
                }
                if (!password.isNullOrEmpty()) {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                }
            }
            sourcePaths.forEach { path ->
                val f = File(path)
                if (f.exists()) {
                    if (f.isDirectory) zf.addFolder(f, params) else zf.addFile(f, params)
                }
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppLogger.e("ZipEngine", "Add to ZIP failed", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun removeEntriesFromZip(
        zipPath: String,
        virtualEntryPaths: List<String>,
        password: String? = null
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        try {
            val zf = if (!password.isNullOrEmpty()) Zip4jFile(zipPath, password.toCharArray()) else Zip4jFile(zipPath)
            val entriesToRemove = virtualEntryPaths.mapNotNull { parseVirtualPath(it)?.second }
            var removed = 0
            entriesToRemove.forEach { inner ->
                val header = zf.getFileHeader(inner) ?: zf.getFileHeader("$inner/")
                if (header != null) {
                    zf.removeFile(header)
                    removed++
                } else {
                    // Remove all nested entries under directory prefix
                    val prefix = "$inner/"
                    val matching = zf.fileHeaders.filter { it.fileName.startsWith(prefix) }
                    if (matching.isNotEmpty()) {
                        zf.removeFiles(matching.map { it.fileName })
                        removed++
                    }
                }
            }
            AppResult.Success(removed)
        } catch (e: Exception) {
            AppLogger.e("ZipEngine", "Remove from ZIP failed", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    suspend fun extractZip(
        archivePath: String,
        destDirPath: String,
        password: String? = null,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        val file = File(archivePath)
        if (!file.exists()) return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, archivePath)

        val destDir = File(destDirPath)
        if (!destDir.exists()) destDir.mkdirs()

        val lower = file.name.lowercase(Locale.ROOT)
        if (lower.endsWith(".tar") || lower.endsWith(".tar.gz") || lower.endsWith(".tgz")) {
            return@withContext extractTar(file, destDir, onProgress)
        }
        if (lower.endsWith(".gz") && !lower.endsWith(".tar.gz")) {
            return@withContext extractSingleGz(file, destDir)
        }

        try {
            val zf = if (!password.isNullOrEmpty()) Zip4jFile(file, password.toCharArray()) else Zip4jFile(file)
            if (zf.isEncrypted && password.isNullOrEmpty()) {
                return@withContext AppResult.Failure(ErrorReason.PERMISSION_DENIED, PASSWORD_REQUIRED_TOKEN)
            }
            val canonicalDest = destDir.canonicalPath + File.separator
            val headers = zf.fileHeaders
            val total = headers.size.coerceAtLeast(1)
            if (!zf.isEncrypted && password.isNullOrEmpty()) {
                val buf = ByteArray(64 * 1024)
                var count = 0
                ZipInputStream(BufferedInputStream(FileInputStream(file), 64 * 1024)).use { zis ->
                    var entry = zis.nextEntry
                    var idx = 0
                    while (entry != null) {
                        coroutineContext.ensureActive()
                        val target = File(destDir, entry.name)
                        val canonicalTarget = target.canonicalPath
                        if (!canonicalTarget.startsWith(canonicalDest) && canonicalTarget != destDir.canonicalPath) {
                            throw SecurityException("Blocked unsafe ZIP entry: ${entry.name}")
                        }
                        onProgress(FileOperationProgress(target.name, idx, total))
                        if (entry.isDirectory) {
                            target.mkdirs()
                        } else {
                            target.parentFile?.mkdirs()
                            BufferedOutputStream(FileOutputStream(target), 64 * 1024).use { fos ->
                                while (true) {
                                    val r = zis.read(buf)
                                    if (r <= 0) break
                                    fos.write(buf, 0, r)
                                }
                            }
                            count++
                        }
                        idx++
                        onProgress(FileOperationProgress(target.name, idx, total))
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                AppResult.Success(count)
            } else {
                headers.forEachIndexed { idx, header ->
                    coroutineContext.ensureActive()
                    val target = File(destDir, header.fileName)
                    val canonicalTarget = target.canonicalPath
                    if (!canonicalTarget.startsWith(canonicalDest) && canonicalTarget != destDir.canonicalPath) {
                        throw SecurityException("Blocked unsafe ZIP entry: ${header.fileName}")
                    }
                    onProgress(FileOperationProgress(File(header.fileName).name, idx + 1, total))
                }
                zf.extractAll(destDir.absolutePath)
                AppResult.Success(headers.count { !it.isDirectory })
            }
        } catch (ze: ZipException) {
            if (ze.type == ZipException.Type.WRONG_PASSWORD) {
                AppResult.Failure(ErrorReason.PERMISSION_DENIED, PASSWORD_REQUIRED_TOKEN)
            } else {
                AppResult.Failure(ErrorReason.IO_ERROR, ze.message)
            }
        } catch (se: SecurityException) {
            AppLogger.e("ZipEngine", "Zip Slip blocked", se)
            AppResult.Failure(ErrorReason.INVALID_INPUT, se.message)
        } catch (e: Exception) {
            AppLogger.e("ZipEngine", "ZIP extraction failed", e)
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    private suspend fun extractTar(
        file: File,
        destDir: File,
        onProgress: (FileOperationProgress) -> Unit
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        val canonicalDest = destDir.canonicalPath + File.separator
        var count = 0
        try {
            openTarStream(file).use { tis ->
                var entry = tis.nextEntry
                while (entry != null) {
                    coroutineContext.ensureActive()
                    val outFile = File(destDir, entry.name)
                    val canonicalOut = outFile.canonicalPath
                    if (!canonicalOut.startsWith(canonicalDest) && canonicalOut != destDir.canonicalPath) {
                        throw SecurityException("Blocked unsafe TAR entry: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos -> tis.copyTo(fos, 16 * 1024) }
                        count++
                        onProgress(FileOperationProgress(outFile.name, count, count))
                    }
                    entry = tis.nextEntry
                }
            }
            AppResult.Success(count)
        } catch (se: SecurityException) {
            AppResult.Failure(ErrorReason.INVALID_INPUT, se.message)
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    private fun extractSingleGz(file: File, destDir: File): AppResult<Int> {
        return try {
            val outName = file.name.removeSuffix(".gz").ifEmpty { "extracted" }
            val outFile = File(destDir, outName)
            GzipCompressorInputStream(BufferedInputStream(FileInputStream(file))).use { gis ->
                FileOutputStream(outFile).use { fos -> gis.copyTo(fos, 16 * 1024) }
            }
            AppResult.Success(1)
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        }
    }

    private fun openTarStream(file: File): TarArchiveInputStream {
        val bis = BufferedInputStream(FileInputStream(file))
        val lower = file.name.lowercase(Locale.ROOT)
        return if (lower.endsWith(".tar.gz") || lower.endsWith(".tgz")) {
            TarArchiveInputStream(GzipCompressorInputStream(bis))
        } else {
            TarArchiveInputStream(bis)
        }
    }

    private fun buildComparator(field: SortField, order: SortOrder): Comparator<FileItem> =
        Comparator { a, b ->
            if (a.isDirectory != b.isDirectory) return@Comparator if (a.isDirectory) -1 else 1
            val cmp = when (field) {
                SortField.NAME -> a.name.compareTo(b.name, ignoreCase = true)
                SortField.DATE -> a.lastModifiedMs.compareTo(b.lastModifiedMs)
                SortField.SIZE -> a.sizeBytes.compareTo(b.sizeBytes)
                SortField.TYPE -> a.extension.compareTo(b.extension, ignoreCase = true)
            }
            if (order == SortOrder.ASCENDING) cmp else -cmp
        }
}
