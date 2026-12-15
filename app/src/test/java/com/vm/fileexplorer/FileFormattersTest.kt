package com.vm.fileexplorer

import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.LocalFileDataSource
import org.junit.Assert.assertEquals
import org.junit.Test

class FileFormattersTest {

    @Test
    fun formatIndianCountGroupsLakhsAndCrores() {
        assertEquals("999", FileFormatters.formatIndianCount(999))
        assertEquals("1,000", FileFormatters.formatIndianCount(1000))
        assertEquals("1,00,000", FileFormatters.formatIndianCount(100000))
        assertEquals("12,34,567", FileFormatters.formatIndianCount(1234567))
    }

    @Test
    fun formatBytesScalesUnits() {
        assertEquals("512 B", FileFormatters.formatBytes(512L))
        assertEquals("2.0 KB", FileFormatters.formatBytes(2048L))
    }

    @Test
    fun detectCategoryMapsExtensionsAccurately() {
        assertEquals(FileCategory.ARCHIVE, LocalFileDataSource.detectCategory("mic"))
        assertEquals(FileCategory.ARCHIVE, LocalFileDataSource.detectCategory("zip"))
        assertEquals(FileCategory.APK, LocalFileDataSource.detectCategory("apk"))
        assertEquals(FileCategory.CODE, LocalFileDataSource.detectCategory("kt"))
    }
}
