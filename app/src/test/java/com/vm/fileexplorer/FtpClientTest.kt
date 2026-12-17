package com.vm.fileexplorer

import com.vm.fileexplorer.data.network.FtpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FtpClientTest {

    @Test
    fun parsesUnixDirectoryAndFileLines() {
        val dir = FtpClient.parseListLine("/pub", "drwxr-xr-x 2 ftp ftp 4096 Dec 16 12:00 My Folder")
        assertNotNull(dir)
        assertEquals("My Folder", dir!!.name)
        assertEquals("/pub/My Folder", dir.path)
        assertTrue(dir.isDirectory)

        val file = FtpClient.parseListLine("/", "-rw-r--r-- 1 ftp ftp 2048 Dec 16 12:00 report.pdf")
        assertNotNull(file)
        assertEquals("report.pdf", file!!.name)
        assertEquals("/report.pdf", file.path)
        assertFalse(file.isDirectory)
        assertEquals(2048L, file.sizeBytes)

        assertNull(FtpClient.parseListLine("/", "total 42"))
        assertNull(FtpClient.parseListLine("/", "drwxr-xr-x 2 ftp ftp 4096 Dec 16 12:00 .."))
    }
}
