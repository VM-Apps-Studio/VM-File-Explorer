package com.vm.fileexplorer.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vm.fileexplorer.data.filesystem.FileCategory
import java.util.Locale

enum class BadgeStyle {
    DOCUMENT,
    ARCHIVE,
    CODE,
    MEDIA_ICON
}

data class FileIconSpec(
    val label: String,
    val bgColor: Color,
    val foldColor: Color,
    val style: BadgeStyle,
    val icon: ImageVector? = null
)

object FileIconRegistry {

    fun specFor(fileName: String, extension: String, category: FileCategory): FileIconSpec {
        val lowerName = fileName.lowercase(Locale.ROOT)
        val ext = when {
            lowerName.endsWith(".tar.gz") -> "tar.gz"
            lowerName.endsWith(".tar.bz2") -> "tar.bz2"
            lowerName.endsWith(".tar.xz") -> "tar.xz"
            else -> extension.lowercase(Locale.ROOT).ifEmpty {
                fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            }
        }

        return when (ext) {
            // Documents & Office
            "pdf" -> docSpec("PDF", Color(0xFFD32F2F))
            "doc", "docx", "odt", "rtf" -> docSpec("W", Color(0xFF1976D2))
            "xls", "xlsx", "ods" -> docSpec("X", Color(0xFF2E7D32))
            "csv" -> docSpec("CSV", Color(0xFF2E7D32))
            "ppt", "pptx", "odp" -> docSpec("P", Color(0xFFE65100))
            "txt", "log" -> docSpec("TXT", Color(0xFF546E7A))
            "md", "markdown" -> docSpec("MD", Color(0xFF455A64))
            "epub", "mobi", "azw3" -> docSpec("BOOK", Color(0xFF5C6BC0))

            // Archives
            "zip" -> archiveSpec("ZIP", Color(0xFFE09100))
            "rar" -> archiveSpec("RAR", Color(0xFF7B1FA2))
            "7z" -> archiveSpec("7Z", Color(0xFF37474F))
            "tar", "tar.gz", "tgz", "gz", "tar.bz2", "bz2", "tar.xz", "xz" ->
                archiveSpec(if (ext.contains("tar")) "TAR" else ext.uppercase(Locale.ROOT), Color(0xFF00796B))

            // Android & Disc Images
            "apk", "xapk", "aab", "apks" -> FileIconSpec(
                label = ext.uppercase(Locale.ROOT).take(4),
                bgColor = Color(0xFF2EBD6B),
                foldColor = Color(0xFF1E8E4E),
                style = BadgeStyle.MEDIA_ICON,
                icon = Icons.Outlined.Android
            )
            "iso", "img", "bin" -> docSpec(ext.uppercase(Locale.ROOT), Color(0xFF3949AB))

            // Web & Code
            "html", "htm" -> codeSpec("HTML", Color(0xFFE44D26))
            "php" -> codeSpec("PHP", Color(0xFF6E77B8))
            "css", "scss", "sass", "less" -> codeSpec(ext.uppercase(Locale.ROOT).take(4), Color(0xFF264DE4))
            "js", "mjs", "jsx" -> codeSpec(ext.uppercase(Locale.ROOT), Color(0xFFC79600))
            "ts", "tsx" -> codeSpec(ext.uppercase(Locale.ROOT), Color(0xFF3178C6))
            "kt", "kts" -> codeSpec("KT", Color(0xFF7F52FF))
            "java" -> codeSpec("JAVA", Color(0xFFE76F00))
            "py" -> codeSpec("PY", Color(0xFF3776AB))
            "c", "h" -> codeSpec(ext.uppercase(Locale.ROOT), Color(0xFF00599C))
            "cpp", "cc", "hpp" -> codeSpec("C++", Color(0xFF00599C))
            "cs" -> codeSpec("C#", Color(0xFF68217A))
            "dart" -> codeSpec("DART", Color(0xFF0175C2))
            "go" -> codeSpec("GO", Color(0xFF00ADD8))
            "rs" -> codeSpec("RS", Color(0xFFBF4A25))
            "swift" -> codeSpec("SWFT", Color(0xFFFA7343))
            "json" -> codeSpec("JSON", Color(0xFF00838F))
            "xml" -> codeSpec("XML", Color(0xFF00695C))
            "yml", "yaml", "toml", "ini", "conf" -> codeSpec(ext.uppercase(Locale.ROOT).take(4), Color(0xFF5D4037))
            "sql", "db", "sqlite" -> codeSpec("SQL", Color(0xFF455A64))
            "sh", "bash", "zsh", "bat", "ps1" -> codeSpec(ext.uppercase(Locale.ROOT).take(4), Color(0xFF2E7D32))

            // Fonts
            "ttf", "otf", "woff", "woff2" -> docSpec("Aa", Color(0xFF6D4C41))

            // Media fallbacks
            else -> when (category) {
                FileCategory.IMAGE -> FileIconSpec(
                    label = ext.uppercase(Locale.ROOT).take(4).ifEmpty { "IMG" },
                    bgColor = Color(0xFFD81B60),
                    foldColor = Color(0xFFA00037),
                    style = BadgeStyle.MEDIA_ICON,
                    icon = Icons.Outlined.Image
                )
                FileCategory.VIDEO -> FileIconSpec(
                    label = ext.uppercase(Locale.ROOT).take(4).ifEmpty { "VID" },
                    bgColor = Color(0xFF8E24AA),
                    foldColor = Color(0xFF5C007A),
                    style = BadgeStyle.MEDIA_ICON,
                    icon = Icons.Outlined.VideoFile
                )
                FileCategory.AUDIO -> FileIconSpec(
                    label = ext.uppercase(Locale.ROOT).take(4).ifEmpty { "AUD" },
                    bgColor = Color(0xFFF4511E),
                    foldColor = Color(0xFFB91400),
                    style = BadgeStyle.MEDIA_ICON,
                    icon = Icons.Outlined.AudioFile
                )
                FileCategory.ARCHIVE -> archiveSpec(ext.uppercase(Locale.ROOT).take(4).ifEmpty { "ARC" }, Color(0xFFE09100))
                FileCategory.CODE -> codeSpec(ext.uppercase(Locale.ROOT).take(4).ifEmpty { "CODE" }, Color(0xFF00838F))
                FileCategory.DOCUMENT -> docSpec(ext.uppercase(Locale.ROOT).take(4).ifEmpty { "DOC" }, Color(0xFF1976D2))
                FileCategory.APK -> FileIconSpec(
                    label = "APK",
                    bgColor = Color(0xFF2EBD6B),
                    foldColor = Color(0xFF1E8E4E),
                    style = BadgeStyle.MEDIA_ICON,
                    icon = Icons.Outlined.Android
                )
                else -> FileIconSpec(
                    label = ext.uppercase(Locale.ROOT).take(4),
                    bgColor = Color(0xFF607D8B),
                    foldColor = Color(0xFF37474F),
                    style = BadgeStyle.DOCUMENT,
                    icon = if (ext.isEmpty()) Icons.AutoMirrored.Outlined.InsertDriveFile else null
                )
            }
        }
    }

    private fun docSpec(label: String, color: Color) = FileIconSpec(
        label = label,
        bgColor = color,
        foldColor = color.copy(alpha = 0.65f),
        style = BadgeStyle.DOCUMENT
    )

    private fun archiveSpec(label: String, color: Color) = FileIconSpec(
        label = label,
        bgColor = color,
        foldColor = color.copy(alpha = 0.65f),
        style = BadgeStyle.ARCHIVE
    )

    private fun codeSpec(label: String, color: Color) = FileIconSpec(
        label = label,
        bgColor = color,
        foldColor = color.copy(alpha = 0.65f),
        style = BadgeStyle.CODE
    )
}

@Composable
fun FileTypeIconBadge(
    fileName: String,
    extension: String,
    category: FileCategory,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val spec = FileIconRegistry.specFor(fileName, extension, category)
    val labelSize = when {
        size <= 32.dp -> if (spec.label.length >= 4) 6.5.sp else if (spec.label.length == 3) 8.sp else 11.sp
        spec.label.length >= 4 -> 8.sp
        spec.label.length == 3 -> 10.sp
        spec.label.length == 2 -> 12.sp
        else -> 14.sp
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val padX = w * 0.06f
            val padY = h * 0.03f
            val boxW = w - padX * 2
            val boxH = h - padY * 2
            val fold = boxW * 0.26f
            val radius = w * 0.14f

            when (spec.style) {
                BadgeStyle.DOCUMENT -> {
                    val top = padY
                    val bottom = padY + boxH
                    val left = padX
                    val right = padX + boxW
                    val path = Path().apply {
                        moveTo(left + radius, top)
                        lineTo(right - fold, top)
                        lineTo(right, top + fold)
                        lineTo(right, bottom - radius)
                        quadraticTo(right, bottom, right - radius, bottom)
                        lineTo(left + radius, bottom)
                        quadraticTo(left, bottom, left, bottom - radius)
                        lineTo(left, top + radius)
                        quadraticTo(left, top, left + radius, top)
                        close()
                    }
                    drawPath(path = path, color = spec.bgColor)

                    val foldPath = Path().apply {
                        moveTo(right - fold, top)
                        lineTo(right, top + fold)
                        lineTo(right - fold, top + fold)
                        close()
                    }
                    drawPath(path = foldPath, color = Color.White.copy(alpha = 0.35f))
                }
                BadgeStyle.ARCHIVE -> {
                    drawRoundRect(
                        color = spec.bgColor,
                        topLeft = Offset(padX, padY),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(radius, radius)
                    )
                    // Zipper teeth accent at top center
                    val toothW = w * 0.11f
                    val toothH = h * 0.065f
                    val cx = w / 2f
                    for (i in 0..2) {
                        val y = padY + boxH * (0.08f + i * 0.10f)
                        val xOff = if (i % 2 == 0) -toothW * 0.8f else -toothW * 0.2f
                        drawRect(
                            color = Color.White.copy(alpha = 0.55f),
                            topLeft = Offset(cx + xOff, y),
                            size = Size(toothW, toothH)
                        )
                    }
                }
                BadgeStyle.CODE, BadgeStyle.MEDIA_ICON -> {
                    drawRoundRect(
                        color = spec.bgColor,
                        topLeft = Offset(padX, padY),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(radius, radius)
                    )
                }
            }
        }

        if (spec.icon != null && spec.style == BadgeStyle.MEDIA_ICON) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(2.dp)
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.48f)
                )
                if (spec.label.isNotEmpty()) {
                    Text(
                        text = spec.label,
                        color = Color.White,
                        fontSize = if (size <= 32.dp) 6.5.sp else 7.5.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 8.sp,
                        maxLines = 1
                    )
                }
            }
        } else if (spec.icon != null) {
            Icon(
                imageVector = spec.icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.54f)
            )
        } else {
            val bottomPad = if (spec.style == BadgeStyle.ARCHIVE) size * 0.14f else 0.dp
            Text(
                text = spec.label,
                color = Color.White,
                fontSize = labelSize,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .align(if (spec.style == BadgeStyle.ARCHIVE) Alignment.BottomCenter else Alignment.Center)
                    .padding(bottom = bottomPad, top = if (spec.style == BadgeStyle.DOCUMENT) size * 0.12f else 0.dp)
            )
        }
    }
}
