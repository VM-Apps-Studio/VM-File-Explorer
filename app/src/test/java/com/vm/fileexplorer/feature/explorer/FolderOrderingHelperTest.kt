package com.vm.fileexplorer.feature.explorer

import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.FileItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderOrderingHelperTest {

    private fun fakeFile(name: String, ext: String, modifiedMs: Long, cat: FileCategory = FileCategory.OTHER) =
        FileItem(
            path = "/storage/emulated/0/Download/$name",
            name = name,
            isDirectory = false,
            sizeBytes = 100L,
            lastModifiedMs = modifiedMs,
            extension = ext,
            isHidden = false,
            category = cat
        )

    @Test
    fun applySmartCustomOrder_putsNewFilesAtTopNewestFirst() {
        val old1 = fakeFile("old1.pdf", "pdf", 1_000L)
        val old2 = fakeFile("old2.pdf", "pdf", 2_000L)
        val brandNew = fakeFile("app-v2.41.apk", "apk", 9_000L)
        val newer = fakeFile("app-v2.42.apk", "apk", 10_000L)

        val result = FolderOrderingHelper.applySmartCustomOrder(
            items = listOf(old1, old2, brandNew, newer),
            customOrderPaths = listOf(old2.path, old1.path)
        )
        assertEquals(listOf(newer.name, brandNew.name, old2.name, old1.name), result.map { it.name })
    }

    @Test
    fun isDownloadFolder_matchesCaseInsensitive() {
        assertTrue(FolderOrderingHelper.isDownloadFolder("/storage/emulated/0/Download"))
        assertTrue(FolderOrderingHelper.isDownloadFolder("/storage/emulated/0/downloads/"))
        assertFalse(FolderOrderingHelper.isDownloadFolder("/storage/emulated/0/Documents"))
    }

    @Test
    fun isRecentNewFile_respectsWindow() {
        val now = 1_000_000L
        assertTrue(FolderOrderingHelper.isRecentNewFile(fakeFile("a.apk", "apk", now - 60_000L), now))
        assertFalse(FolderOrderingHelper.isRecentNewFile(fakeFile("b.apk", "apk", now - 700_000L), now))
    }

    @Test
    fun filterDownloadItems_filtersCorrectly() {
        val apk = fakeFile("app.apk", "apk", 100L, FileCategory.APK)
        val pdf = fakeFile("doc.pdf", "pdf", 200L, FileCategory.DOCUMENT)
        val img = fakeFile("pic.jpg", "jpg", 300L, FileCategory.IMAGE)
        val all = listOf(apk, pdf, img)

        assertEquals(listOf("app.apk"), FolderOrderingHelper.filterDownloadItems(all, DownloadQuickFilter.APK).map { it.name })
        assertEquals(listOf("doc.pdf"), FolderOrderingHelper.filterDownloadItems(all, DownloadQuickFilter.PDF).map { it.name })
        assertEquals(listOf("pic.jpg"), FolderOrderingHelper.filterDownloadItems(all, DownloadQuickFilter.IMAGES).map { it.name })
        assertEquals(3, FolderOrderingHelper.filterDownloadItems(all, DownloadQuickFilter.ALL).size)
    }
}
