package com.vm.fileexplorer.data.filesystem

enum class SortField {
    NAME, DATE, SIZE, TYPE
}

enum class SortOrder {
    ASCENDING, DESCENDING
}

enum class ViewMode {
    COMPACT, LIST, DETAILS, GRID_SMALL, GRID_LARGE, GALLERY
}

enum class FileCategory {
    FOLDER, IMAGE, VIDEO, AUDIO, DOCUMENT, APK, ARCHIVE, CODE, OTHER
}

data class FileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val extension: String,
    val isHidden: Boolean,
    val category: FileCategory,
    val childCount: Int? = null,
    val isLocked: Boolean = false
)

data class StorageRoot(
    val name: String,
    val path: String,
    val totalBytes: Long,
    val freeBytes: Long,
    val isRemovable: Boolean
)

data class BookmarkItem(
    val label: String,
    val path: String,
    val isDefault: Boolean = false
)

data class StorageCategoryStat(
    val category: FileCategory,
    val bytes: Long,
    val fileCount: Int
)

data class StorageBreakdown(
    val totalBytes: Long,
    val freeBytes: Long,
    val usedBytes: Long,
    val categories: List<StorageCategoryStat>,
    val largeFiles: List<FileItem>
)

data class FileOperationProgress(
    val currentFileName: String,
    val completedCount: Int,
    val totalCount: Int
) {
    val fraction: Float
        get() = if (totalCount <= 0) 0f else (completedCount.toFloat() / totalCount).coerceIn(0f, 1f)
}

data class DuplicateGroup(
    val hash: String,
    val sizeBytes: Long,
    val files: List<FileItem>
) {
    val reclaimableBytes: Long
        get() = sizeBytes * (files.size - 1).coerceAtLeast(0)
}

enum class FolderColorOption(val id: String, val hex: Long) {
    BLUE("blue", 0xFF1E88E5),
    GREEN("green", 0xFF2E7D32),
    ORANGE("orange", 0xFFE65100),
    RED("red", 0xFFD32F2F),
    PURPLE("purple", 0xFF7B1FA2),
    TEAL("teal", 0xFF00838F),
    PINK("pink", 0xFFD81B60);

    companion object {
        fun fromId(id: String?): FolderColorOption? = entries.firstOrNull { it.id == id }

        fun parseHex(id: String?): Long? {
            if (id.isNullOrBlank()) return null
            fromId(id)?.let { return it.hex }
            if (id.startsWith("#")) {
                return id.removePrefix("#").toLongOrNull(16)
            }
            return null
        }
    }
}
