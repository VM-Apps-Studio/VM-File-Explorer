package com.vm.fileexplorer.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartTitleTextTest {

    @Test
    fun shortName_unchanged() {
        assertEquals("report.pdf", smartMiddleEllipsize("report.pdf", maxChars = 34))
        assertEquals("Downloads", smartMiddleEllipsize("Downloads", maxChars = 34, isDirectory = true))
    }

    @Test
    fun longFileName_preservesStartAndExtension() {
        val original = "Ch08_Digital_Financial_Tools_2026_Final.docx"
        val result = smartMiddleEllipsize(original, maxChars = 28, isDirectory = false)
        assertTrue(result.startsWith("Ch08_"))
        assertTrue(result.endsWith(".docx"))
        assertTrue(result.contains("…"))
        assertTrue(result.length <= 28)
    }

    @Test
    fun longFolderName_preservesStartAndEnd() {
        val original = "VM_Apps_Studio_Release_Backups_December_2026"
        val result = smartMiddleEllipsize(original, maxChars = 28, isDirectory = true)
        assertTrue(result.startsWith("VM_Apps"))
        assertTrue(result.endsWith("2026"))
        assertTrue(result.contains("…"))
        assertTrue(result.length <= 28)
    }

    @Test
    fun dotfile_handledCleanly() {
        val original = ".very_long_hidden_configuration_file_name"
        val result = smartMiddleEllipsize(original, maxChars = 26, isDirectory = false)
        assertTrue(result.startsWith(".very"))
        assertTrue(result.contains("…"))
        assertTrue(result.length <= 26)
    }
}
