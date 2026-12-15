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
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext

class ZipEngine {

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
                    // Zip Slip protection: block entries escaping destDir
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
