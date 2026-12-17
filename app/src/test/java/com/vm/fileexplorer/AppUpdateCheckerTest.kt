package com.vm.fileexplorer

import com.vm.fileexplorer.data.network.AppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    private val sampleJson = """
        {
          "vm-file-explorer": {
            "versionCode": 81,
            "versionName": "2.33.0",
            "apkUrl": "https://github.com/VM-Apps-Studio/vm-app-releases/releases/download/vm-file-explorer-v2.33.0/vm-file-explorer-v2.33.0.apk",
            "notes": "Bug fixes\nand speed boost"
          },
          "other-app": {
            "versionCode": 5,
            "versionName": "1.0.5",
            "apkUrl": "https://example.com/other.apk",
            "notes": "Other"
          }
        }
    """.trimIndent()

    @Test
    fun parsesMatchingAppEntryAndComparesVersionCode() {
        val info = AppUpdateChecker.parseUpdateInfo(sampleJson, "vm-file-explorer")
        assertNotNull(info)
        assertEquals(81, info!!.versionCode)
        assertEquals("2.33.0", info.versionName)
        assertEquals("Bug fixes\nand speed boost", info.notes)
        assertTrue(AppUpdateChecker.isUpdateAvailable(80, info))
        assertFalse(AppUpdateChecker.isUpdateAvailable(81, info))
        assertFalse(AppUpdateChecker.isUpdateAvailable(90, info))
    }

    @Test
    fun returnsNullForMissingOrBlankJson() {
        assertNull(AppUpdateChecker.parseUpdateInfo(sampleJson, "unknown-app"))
        assertNull(AppUpdateChecker.parseUpdateInfo(""))
    }
}
