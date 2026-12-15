package com.vm.fileexplorer

import com.vm.fileexplorer.data.filesystem.BatchRenameEngine
import com.vm.fileexplorer.data.filesystem.BatchRenameRule
import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.FileItem
import com.vm.fileexplorer.data.filesystem.RenameCaseMode
import org.junit.Assert.assertEquals
import org.junit.Test

class BatchRenameEngineTest {

    private fun sampleItem(name: String, isDir: Boolean = false) = FileItem(
        name = name,
        path = "/storage/emulated/0/$name",
        isDirectory = isDir,
        sizeBytes = 100L,
        lastModifiedMs = 1734240000000L,
        extension = if (isDir) "" else name.substringAfterLast('.', ""),
        isHidden = false,
        category = if (isDir) FileCategory.FOLDER else FileCategory.IMAGE
    )

    @Test
    fun prefixSuffixAndNumberingPreserveExtension() {
        val items = listOf(sampleItem("photo.jpg"), sampleItem("pic.png"))
        val rule = BatchRenameRule(
            prefix = "trip_",
            suffix = "_edit",
            addNumbering = true,
            startNumber = 1
        )
        val result = BatchRenameEngine.previewRenames(items, rule)
        assertEquals("trip_photo_edit_01.jpg", result[0].second)
        assertEquals("trip_pic_edit_02.png", result[1].second)
    }

    @Test
    fun findReplaceAndCaseConversionWorkCleanly() {
        val items = listOf(sampleItem("IMG_2026_ONE.jpg"))
        val rule = BatchRenameRule(
            findText = "IMG_",
            replaceText = "vacation ",
            caseMode = RenameCaseMode.TITLE
        )
        val result = BatchRenameEngine.previewRenames(items, rule)
        assertEquals("Vacation 2026_one.jpg", result[0].second)
    }
}
