package com.vm.fileexplorer.data.local

import android.content.Context
import java.security.MessageDigest

data class SavedListScroll(
    val index: Int = 0,
    val offset: Int = 0
)

/**
 * Lightweight persistent scroll position memory for folders and viewer files.
 * Uses SharedPreferences so exact positions survive process death and app restarts.
 */
object ScrollMemory {
    private const val PREFS_NAME = "vm_scroll_memory"

    private fun keyFor(prefix: String, path: String): String {
        val md = MessageDigest.getInstance("SHA-1")
        val hash = md.digest(path.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(20)
        return "${prefix}_$hash"
    }

    fun getListScroll(context: Context, folderPath: String): SavedListScroll {
        if (folderPath.isBlank()) return SavedListScroll()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(keyFor("list", folderPath), null) ?: return SavedListScroll()
        val parts = raw.split(":")
        val idx = parts.getOrNull(0)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val off = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        return SavedListScroll(idx, off)
    }

    fun saveListScroll(context: Context, folderPath: String, index: Int, offset: Int) {
        if (folderPath.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(keyFor("list", folderPath), "${index.coerceAtLeast(0)}:${offset.coerceAtLeast(0)}")
            .apply()
    }

    fun getFileScroll(context: Context, filePath: String): Int {
        if (filePath.isBlank()) return 0
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(keyFor("file", filePath), 0).coerceAtLeast(0)
    }

    fun saveFileScroll(context: Context, filePath: String, scrollY: Int) {
        if (filePath.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(keyFor("file", filePath), scrollY.coerceAtLeast(0))
            .apply()
    }
}
