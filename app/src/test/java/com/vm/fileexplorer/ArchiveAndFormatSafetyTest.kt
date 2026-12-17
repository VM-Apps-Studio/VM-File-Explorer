package com.vm.fileexplorer

import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.data.filesystem.ZipEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ArchiveAndFormatSafetyTest {

    @Test
    fun supportedArchivesMatchRealDecoders() {
        assertTrue(ZipEngine.isSupportedArchive("backup.zip"))
        assertTrue(ZipEngine.isSupportedArchive("logs.tar"))
        assertTrue(ZipEngine.isSupportedArchive("bundle.tar.gz"))
        assertTrue(ZipEngine.isSupportedArchive("bundle.tgz"))
        assertTrue(ZipEngine.isSupportedArchive("single.gz"))

        assertFalse(ZipEngine.isSupportedArchive("archive.rar"))
        assertFalse(ZipEngine.isSupportedArchive("archive.7z"))
        assertFalse(ZipEngine.isSupportedArchive("document.txt"))
    }

    @Test
    fun virtualZipPathRoundTrip() {
        val path = ZipEngine.buildVirtualPath("/storage/emulated/0/Download/test.zip", "app/src")
        assertTrue(ZipEngine.isVirtualZipPath(path))
        val parsed = ZipEngine.parseVirtualPath(path)
        assertEquals("/storage/emulated/0/Download/test.zip" to "app/src", parsed)
        assertNull(ZipEngine.parseVirtualPath("/storage/emulated/0/Download/test.zip"))
    }

    @Test
    fun timeFormatRespects12HAnd24HToggle() {
        val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(2026, Calendar.DECEMBER, 16, 21, 26, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val prev = FileFormatters.use24Hour
        try {
            FileFormatters.use24Hour = false
            val formatted12 = FileFormatters.formatDate(cal.timeInMillis)
            assertTrue("Expected AM/PM in 12H format: $formatted12", formatted12.contains("PM"))
            assertTrue("Expected 09:26 in 12H format: $formatted12", formatted12.contains("09:26"))

            FileFormatters.use24Hour = true
            val formatted24 = FileFormatters.formatDate(cal.timeInMillis)
            assertTrue("Expected 21:26 in 24H format: $formatted24", formatted24.contains("21:26"))
        } finally {
            FileFormatters.use24Hour = prev
        }
    }
}
