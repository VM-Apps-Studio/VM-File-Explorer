package com.vm.fileexplorer.feature.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.zip.CRC32
import kotlin.math.min
import kotlin.math.roundToInt

internal enum class PageSizeSpec(
    val label: String,
    val shortW: Float,
    val shortH: Float,
    val pdfShortPt: Int,
    val pdfLongPt: Int,
    val exportLongPx: Int,
    val isSquare: Boolean = false
) {
    A4("A4", 210f, 297f, 595, 842, 2339),
    A5("A5", 148f, 210f, 420, 595, 1754),
    LETTER("Letter", 8.5f, 11f, 612, 792, 2200),
    LEGAL("Legal", 8.5f, 14f, 612, 1008, 2520),
    PHOTO_4X6("4×6\"", 4f, 6f, 288, 432, 1800),
    PHOTO_5X7("5×7\"", 5f, 7f, 360, 504, 2100),
    PHOTO_8X10("8×10\"", 8f, 10f, 576, 720, 2400),
    SQUARE("1:1", 1f, 1f, 595, 595, 1800, isSquare = true);

    fun dimensions(landscape: Boolean): Pair<Float, Float> =
        if (!isSquare && landscape) shortH to shortW else shortW to shortH

    fun pdfPoints(landscape: Boolean): Pair<Int, Int> =
        if (!isSquare && landscape) pdfLongPt to pdfShortPt else pdfShortPt to pdfLongPt

    fun exportPx(landscape: Boolean): Pair<Int, Int> {
        val (w, h) = dimensions(landscape)
        return if (w >= h) {
            exportLongPx to (exportLongPx * (h / w)).roundToInt().coerceAtLeast(100)
        } else {
            (exportLongPx * (w / h)).roundToInt().coerceAtLeast(100) to exportLongPx
        }
    }
}

internal enum class PassportSizeSpec(
    val label: String,
    val widthMm: Float,
    val heightMm: Float
) {
    INDIA_35X45("35×45", 35f, 45f),
    US_2X2("2×2\"", 50.8f, 50.8f),
    PAN_25X35("25×35", 25f, 35f),
    STAMP_20X25("20×25", 20f, 25f);

    val aspectRatio: Float get() = widthMm / heightMm
}

internal enum class ExportFormat(
    val ext: String,
    val mime: String,
    val label: String,
    val supportsQuality: Boolean
) {
    JPG("jpg", "image/jpeg", "JPG", true),
    PNG("png", "image/png", "PNG", false),
    WEBP("webp", "image/webp", "WEBP", true)
}

/**
 * Pure-Kotlin image compression, DPI metadata writer (JFIF for JPG, pHYs for PNG),
 * A4 passport print sheet renderer, and native Android PdfDocument exporter.
 * Adds 0 MB of external dependencies.
 */
internal object PhotoExportUtils {

    /**
     * Compresses [bitmap] to [format]. If [targetKb] > 0 and format supports lossy quality,
     * uses binary search on quality (and gentle downscaling if needed) to stay <= targetKb * 1024 bytes.
     * Applies [dpi] metadata header for JPG and PNG when [dpi] > 0.
     */
    fun compressWithOptions(
        bitmap: Bitmap,
        format: ExportFormat,
        quality: Int,
        targetKb: Int?,
        dpi: Int
    ): ByteArray {
        val targetBytes = targetKb?.takeIf { it > 0 }?.times(1024)
        var current = bitmap
        var ownsCurrent = false

        val rawBytes: ByteArray = if (targetBytes != null && format.supportsQuality) {
            var bestBytes = encodeBitmap(current, format, 92)
            while (true) {
                if (bestBytes.size <= targetBytes) break
                // Binary search quality between 15 and 92
                var low = 15
                var high = 92
                var fit: ByteArray? = null
                while (low <= high) {
                    val mid = (low + high) / 2
                    val trial = encodeBitmap(current, format, mid)
                    if (trial.size <= targetBytes) {
                        fit = trial
                        low = mid + 1
                    } else {
                        high = mid - 1
                    }
                }
                if (fit != null) {
                    bestBytes = fit
                    break
                }
                // Still above targetBytes even at q=15 -> gently downscale
                val maxSide = maxOf(current.width, current.height)
                if (maxSide <= 180) {
                    bestBytes = encodeBitmap(current, format, 15)
                    break
                }
                val nw = (current.width * 0.85f).roundToInt().coerceAtLeast(100)
                val nh = (current.height * 0.85f).roundToInt().coerceAtLeast(100)
                val scaled = Bitmap.createScaledBitmap(current, nw, nh, true)
                if (ownsCurrent && current !== bitmap) current.recycle()
                current = scaled
                ownsCurrent = true
                bestBytes = encodeBitmap(current, format, 80)
            }
            bestBytes
        } else {
            encodeBitmap(current, format, if (format.supportsQuality) quality.coerceIn(10, 100) else 100)
        }

        if (ownsCurrent && current !== bitmap) current.recycle()

        return if (dpi > 0) {
            when (format) {
                ExportFormat.JPG -> patchJpegDpi(rawBytes, dpi)
                ExportFormat.PNG -> patchPngDpi(rawBytes, dpi)
                ExportFormat.WEBP -> rawBytes
            }
        } else {
            rawBytes
        }
    }

    private fun encodeBitmap(bitmap: Bitmap, format: ExportFormat, quality: Int): ByteArray {
        val baos = ByteArrayOutputStream()
        @Suppress("DEPRECATION")
        val cf = when (format) {
            ExportFormat.JPG -> Bitmap.CompressFormat.JPEG
            ExportFormat.PNG -> Bitmap.CompressFormat.PNG
            ExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
        }
        bitmap.compress(cf, quality.coerceIn(10, 100), baos)
        return baos.toByteArray()
    }

    /**
     * Patches or inserts a JFIF APP0 header setting X/Y density in dots-per-inch (DPI).
     */
    fun patchJpegDpi(jpegBytes: ByteArray, dpi: Int): ByteArray {
        if (jpegBytes.size < 4 || jpegBytes[0] != 0xFF.toByte() || jpegBytes[1] != 0xD8.toByte()) {
            return jpegBytes
        }
        val clamped = dpi.coerceIn(36, 1200)
        val hi = ((clamped shr 8) and 0xFF).toByte()
        val lo = (clamped and 0xFF).toByte()

        // Check if APP0 JFIF marker immediately follows SOI
        if (jpegBytes.size >= 20 &&
            jpegBytes[2] == 0xFF.toByte() &&
            jpegBytes[3] == 0xE0.toByte() &&
            jpegBytes[6] == 'J'.code.toByte() &&
            jpegBytes[7] == 'F'.code.toByte() &&
            jpegBytes[8] == 'I'.code.toByte() &&
            jpegBytes[9] == 'F'.code.toByte() &&
            jpegBytes[10] == 0x00.toByte()
        ) {
            val out = jpegBytes.copyOf()
            out[13] = 1 // Density units: 1 = pixels per inch (DPI)
            out[14] = hi
            out[15] = lo
            out[16] = hi
            out[17] = lo
            return out
        }

        // Insert a minimal 18-byte JFIF APP0 segment right after SOI
        val app0 = byteArrayOf(
            0xFF.toByte(), 0xE0.toByte(),
            0x00, 0x10,
            'J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 0x00,
            0x01, 0x02, // JFIF v1.02
            0x01,       // 1 = DPI
            hi, lo,     // Xdensity
            hi, lo,     // Ydensity
            0x00, 0x00  // No thumbnail
        )
        val out = ByteArray(jpegBytes.size + app0.size)
        out[0] = jpegBytes[0]
        out[1] = jpegBytes[1]
        System.arraycopy(app0, 0, out, 2, app0.size)
        System.arraycopy(jpegBytes, 2, out, 2 + app0.size, jpegBytes.size - 2)
        return out
    }

    /**
     * Inserts or replaces the PNG pHYs chunk setting pixels-per-meter corresponding to [dpi].
     */
    fun patchPngDpi(pngBytes: ByteArray, dpi: Int): ByteArray {
        val sig = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        if (pngBytes.size < 33) return pngBytes
        for (i in sig.indices) {
            if (pngBytes[i] != sig[i]) return pngBytes
        }
        val ppm = (dpi.coerceIn(36, 1200) * 39.3700787).roundToInt()
        val physData = ByteBuffer.allocate(9)
            .putInt(ppm)
            .putInt(ppm)
            .put(1.toByte()) // unit = meter
            .array()

        val physType = byteArrayOf('p'.code.toByte(), 'H'.code.toByte(), 'Y'.code.toByte(), 's'.code.toByte())
        val crc = CRC32().apply {
            update(physType)
            update(physData)
        }.value.toInt()

        val physChunk = ByteBuffer.allocate(4 + 4 + 9 + 4)
            .putInt(9)
            .put(physType)
            .put(physData)
            .putInt(crc)
            .array()

        val out = ByteArrayOutputStream(pngBytes.size + physChunk.size)
        out.write(sig)
        var offset = sig.size
        var inserted = false

        while (offset + 8 <= pngBytes.size) {
            val len = ByteBuffer.wrap(pngBytes, offset, 4).int
            val type = String(pngBytes, offset + 4, 4, Charsets.US_ASCII)
            val totalChunk = 12 + len
            if (offset + totalChunk > pngBytes.size) break

            if (type == "pHYs") {
                // Skip existing pHYs; we insert our updated one right after IHDR
                offset += totalChunk
                continue
            }
            out.write(pngBytes, offset, totalChunk)
            offset += totalChunk

            if (type == "IHDR" && !inserted) {
                out.write(physChunk)
                inserted = true
            }
        }
        return if (inserted) out.toByteArray() else pngBytes
    }

    /**
     * Renders an A4 passport print sheet (portrait 210x297 mm) with [rows] lines and [cols] photos/row.
     */
    fun renderPhotoPrintSheet(
        source: Bitmap,
        pageSpec: PageSizeSpec,
        landscape: Boolean,
        passportSpec: PassportSizeSpec,
        rows: Int,
        cols: Int,
        showCutBorder: Boolean,
        outputLongPx: Int = 2480
    ): Bitmap {
        val safeRows = rows.coerceIn(1, 8)
        val safeCols = cols.coerceIn(1, 8)
        val (rawW, rawH) = pageSpec.dimensions(landscape)
        val pageW: Int
        val pageH: Int
        if (rawW >= rawH) {
            pageW = outputLongPx.coerceIn(480, 2480)
            pageH = (pageW * (rawH / rawW)).roundToInt().coerceAtLeast(300)
        } else {
            pageH = outputLongPx.coerceIn(480, 2480)
            pageW = (pageH * (rawW / rawH)).roundToInt().coerceAtLeast(300)
        }

        val sheet = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.WHITE)

        val marginX = pageW * 0.042f
        val marginY = pageH * 0.032f
        val gap = min(pageW, pageH) * 0.018f

        val availW = pageW - marginX * 2f - gap * (safeCols - 1)
        val availH = pageH - marginY * 2f - gap * (safeRows - 1)
        val ratio = passportSpec.aspectRatio

        val cellWByCols = availW / safeCols
        val cellHByCols = cellWByCols / ratio
        val cellHByRows = availH / maxOf(safeRows, if (safeRows <= 4) 5 else safeRows)
        val cellW: Float
        val cellH: Float
        if (cellHByCols <= availH / safeRows) {
            val cappedH = min(cellHByCols, maxOf(cellHByRows, (availH / safeRows) * 0.96f))
            cellH = cappedH
            cellW = cellH * ratio
        } else {
            cellH = availH / safeRows
            cellW = cellH * ratio
        }

        val gridW = safeCols * cellW + (safeCols - 1) * gap
        val startX = (pageW - gridW) / 2f
        val startY = marginY

        val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 188, 198)
            style = Paint.Style.STROKE
            strokeWidth = (maxOf(pageW, pageH) / 1000f).coerceAtLeast(1f)
        }

        val srcRatio = source.width.toFloat() / source.height.toFloat().coerceAtLeast(1f)
        val srcRect = if (srcRatio > ratio) {
            val cw = (source.height * ratio).roundToInt().coerceIn(1, source.width)
            val left = (source.width - cw) / 2
            Rect(left, 0, left + cw, source.height)
        } else {
            val ch = (source.width / ratio).roundToInt().coerceIn(1, source.height)
            val top = (source.height - ch) / 2
            Rect(0, top, source.width, top + ch)
        }

        for (r in 0 until safeRows) {
            val top = startY + r * (cellH + gap)
            if (top + cellH > pageH - marginY * 0.4f) break
            for (c in 0 until safeCols) {
                val left = startX + c * (cellW + gap)
                val dst = RectF(left, top, left + cellW, top + cellH)
                canvas.drawBitmap(source, srcRect, dst, photoPaint)
                if (showCutBorder) {
                    canvas.drawRect(dst, borderPaint)
                }
            }
        }
        return sheet
    }

    /**
     * Saves [bitmap] as a single-page PDF using Android's native PdfDocument (0 MB library).
     * Default page size is A4 portrait (595 x 842 pt).
     */
    fun saveBitmapAsPdf(
        context: Context,
        bitmap: Bitmap,
        outFile: File,
        pageWidthPt: Int = 595,
        pageHeightPt: Int = 842
    ): File? = runCatching {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPt, pageHeightPt, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val scale = min(
            pageWidthPt.toFloat() / bitmap.width.toFloat(),
            pageHeightPt.toFloat() / bitmap.height.toFloat()
        )
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        val left = (pageWidthPt - drawW) / 2f
        val top = (pageHeightPt - drawH) / 2f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), paint)
        doc.finishPage(page)

        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()

        MediaScannerConnection.scanFile(
            context,
            arrayOf(outFile.absolutePath),
            arrayOf("application/pdf"),
            null
        )
        outFile
    }.getOrNull()

    fun saveBytesAndScan(
        context: Context,
        outFile: File,
        bytes: ByteArray,
        mime: String
    ): File? = runCatching {
        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { fos ->
            fos.write(bytes)
        }
        MediaScannerConnection.scanFile(
            context,
            arrayOf(outFile.absolutePath),
            arrayOf(mime),
            null
        )
        outFile
    }.getOrNull()

    fun getDefaultExportDir(isPdf: Boolean): File {
        val root = if (isPdf) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        } else {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        }
        return File(root, "VMFileExplorer").apply { mkdirs() }
    }
}
