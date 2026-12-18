package com.vm.fileexplorer.data.local

import android.content.Context

data class StatusTag(
    val label: String,
    val colorHex: Long
)

object StatusTagStore {
    private const val PREFS_NAME = "vm_status_tags"
    const val MAX_LABEL_LENGTH = 12
    private const val DELIMITER = "\u001F"

    val colorSwatches: List<Long> = listOf(
        0xFF2E7D32L, // Green
        0xFF1565C0L, // Blue
        0xFFEF6C00L, // Orange
        0xFF6A1B9AL, // Purple
        0xFFC62828L, // Red
        0xFF00796BL  // Teal
    )

    val presets: List<StatusTag> = listOf(
        StatusTag("Done", 0xFF2E7D32L),
        StatusTag("Working", 0xFF1565C0L),
        StatusTag("Pending", 0xFFEF6C00L),
        StatusTag("Imp", 0xFF6A1B9AL)
    )

    fun loadAll(context: Context): Map<String, StatusTag> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val result = HashMap<String, StatusTag>()
        for ((key, raw) in prefs.all) {
            val str = raw as? String ?: continue
            val parsed = decode(str) ?: continue
            result[key] = parsed
        }
        return result
    }

    fun setTags(context: Context, paths: List<String>, tag: StatusTag?): Map<String, StatusTag> {
        if (paths.isEmpty()) return loadAll(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        val clean = tag?.let {
            val trimmed = it.label.trim().take(MAX_LABEL_LENGTH)
            if (trimmed.isEmpty()) null else it.copy(label = trimmed)
        }
        for (p in paths) {
            if (clean == null) editor.remove(p) else editor.putString(p, encode(clean))
        }
        editor.apply()
        return loadAll(context)
    }

    fun renamePath(context: Context, oldPath: String, newPath: String): Map<String, StatusTag> {
        if (oldPath == newPath) return loadAll(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(oldPath, null) ?: return loadAll(context)
        prefs.edit()
            .remove(oldPath)
            .putString(newPath, existing)
            .apply()
        return loadAll(context)
    }

    private fun encode(tag: StatusTag): String = "${tag.label}$DELIMITER${tag.colorHex}"

    private fun decode(raw: String): StatusTag? {
        val idx = raw.lastIndexOf(DELIMITER)
        if (idx <= 0 || idx >= raw.length - 1) return null
        val label = raw.substring(0, idx).trim()
        val hex = raw.substring(idx + 1).toLongOrNull() ?: return null
        if (label.isEmpty()) return null
        return StatusTag(label = label, colorHex = hex)
    }
}
