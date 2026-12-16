package com.vm.fileexplorer.core.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.ui.graphics.vector.ImageVector
import com.vm.fileexplorer.data.filesystem.FileCategory
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileFormatters {

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    @Volatile
    var use24Hour: Boolean = false

    fun formatDate(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        val pattern = if (use24Hour) "dd MMM yyyy, HH:mm" else "dd MMM yyyy, hh:mm a"
        val sdf = SimpleDateFormat(pattern, Locale.US)
        return sdf.format(Date(epochMs))
    }

    /**
     * Indian numbering system grouping (e.g., 1,00,000) per CORE §9.
     */
    fun formatIndianCount(value: Int): String {
        val negative = value < 0
        val digits = kotlin.math.abs(value).toString()
        if (digits.length <= 3) return if (negative) "-$digits" else digits
        val lastThree = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        val formatted = "$groupedRest,$lastThree"
        return if (negative) "-$formatted" else formatted
    }

    fun formatDecimal(value: Double): String {
        val df = DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))
        return df.format(value)
    }

    fun iconForCategory(category: FileCategory): ImageVector = when (category) {
        FileCategory.FOLDER -> Icons.Outlined.Folder
        FileCategory.IMAGE -> Icons.Outlined.Image
        FileCategory.VIDEO -> Icons.Outlined.VideoFile
        FileCategory.AUDIO -> Icons.Outlined.AudioFile
        FileCategory.DOCUMENT -> Icons.Outlined.Description
        FileCategory.APK -> Icons.Outlined.Android
        FileCategory.ARCHIVE -> Icons.Outlined.FolderZip
        FileCategory.CODE -> Icons.Outlined.Code
        FileCategory.OTHER -> Icons.AutoMirrored.Outlined.InsertDriveFile
    }
}
