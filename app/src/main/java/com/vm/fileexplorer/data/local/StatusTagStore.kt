package com.vm.fileexplorer.data.local

import android.content.Context

data class StatusTag(
    val label: String,
    val colorHex: Long
)

object StatusTagStore {
    private const val PREFS_NAME = "vm_status_tags"
    const val MAX_LABEL_LENGTH = 12
    const val MAX_TAGS_PER_ITEM = 3
    private const val FIELD_DELIMITER = "\u001F"
    private const val TAG_DELIMITER = "\u001E"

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

    fun loadAll(context: Context): Map<String, List<StatusTag>> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val result = HashMap<String, List<StatusTag>>()
        for ((key, raw) in prefs.all) {
            val str = raw as? String ?: continue
            val parsed = decodeList(str)
            if (parsed.isNotEmpty()) {
                result[key] = parsed
            }
        }
        return result
    }

    fun setTags(context: Context, paths: List<String>, tags: List<StatusTag>): Map<String, List<StatusTag>> {
        if (paths.isEmpty()) return loadAll(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        val clean = sanitize(tags)
        for (p in paths) {
            if (clean.isEmpty()) editor.remove(p) else editor.putString(p, encodeList(clean))
        }
        editor.apply()
        return loadAll(context)
    }

    fun renamePath(context: Context, oldPath: String, newPath: String): Map<String, List<StatusTag>> {
        if (oldPath == newPath) return loadAll(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(oldPath, null) ?: return loadAll(context)
        prefs.edit()
            .remove(oldPath)
            .putString(newPath, existing)
            .apply()
        return loadAll(context)
    }

    private fun sanitize(tags: List<StatusTag>): List<StatusTag> {
        val seen = HashSet<String>()
        val out = ArrayList<StatusTag>(MAX_TAGS_PER_ITEM)
        for (tag in tags) {
            val trimmed = tag.label.trim().take(MAX_LABEL_LENGTH)
            if (trimmed.isEmpty()) continue
            val key = trimmed.lowercase()
            if (seen.add(key)) {
                out.add(tag.copy(label = trimmed))
                if (out.size >= MAX_TAGS_PER_ITEM) break
            }
        }
        return out
    }

    private fun encodeList(tags: List<StatusTag>): String =
        tags.joinToString(TAG_DELIMITER) { "${it.label}$FIELD_DELIMITER${it.colorHex}" }

    // Backward-compatible: decodes both single-tag (v2.57.0) and multi-tag (v2.58.0+) records.
    private fun decodeList(raw: String): List<StatusTag> {
        if (raw.isEmpty()) return emptyList()
        val parts = raw.split(TAG_DELIMITER)
        val out = ArrayList<StatusTag>(parts.size.coerceAtMost(MAX_TAGS_PER_ITEM))
        for (part in parts) {
            val idx = part.lastIndexOf(FIELD_DELIMITER)
            if (idx <= 0 || idx >= part.length - 1) continue
            val label = part.substring(0, idx).trim()
            val hex = part.substring(idx + 1).toLongOrNull() ?: continue
            if (label.isNotEmpty()) {
                out.add(StatusTag(label = label, colorHex = hex))
                if (out.size >= MAX_TAGS_PER_ITEM) break
            }
        }
        return out
    }
}
