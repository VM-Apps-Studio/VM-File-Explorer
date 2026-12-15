package com.vm.fileexplorer

import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.ErrorReason
import com.vm.fileexplorer.data.filesystem.ZipEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun createAndExtractZipRoundTrip() = runBlocking {
        val engine = ZipEngine()
        val srcDir = tempFolder.newFolder("src")
        val sampleFile = File(srcDir, "hello.txt").apply { writeText("Namaste VM File Explorer") }
        val zipFile = File(tempFolder.root, "archive.zip")
        val extractDir = tempFolder.newFolder("out")

        val createRes = engine.createZip(listOf(sampleFile.absolutePath), zipFile.absolutePath)
        assertTrue(createRes is AppResult.Success)
        assertTrue(zipFile.exists())

        val extractRes = engine.extractZip(zipFile.absolutePath, extractDir.absolutePath)
        assertTrue(extractRes is AppResult.Success)
        assertEquals(1, (extractRes as AppResult.Success).data)
        assertEquals("Namaste VM File Explorer", File(extractDir, "hello.txt").readText())
    }

    @Test
    fun extractZipBlocksZipSlipTraversal() = runBlocking {
        val engine = ZipEngine()
        val maliciousZip = File(tempFolder.root, "evil.zip")
        ZipOutputStream(FileOutputStream(maliciousZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../../evil.txt"))
            zos.write("bad".toByteArray())
            zos.closeEntry()
        }
        val extractDir = tempFolder.newFolder("safe_out")
        val res = engine.extractZip(maliciousZip.absolutePath, extractDir.absolutePath)
        assertTrue(res is AppResult.Failure)
        assertEquals(ErrorReason.INVALID_INPUT, (res as AppResult.Failure).reason)
    }
}
