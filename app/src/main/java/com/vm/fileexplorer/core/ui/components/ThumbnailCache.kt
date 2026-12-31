package com.vm.fileexplorer.core.ui.components

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

object ThumbnailCache {
    private const val MAX_MEMORY_KB = 16 * 1024 // 16 MB RAM budget
    private const val MAX_DISK_BYTES = 64L * 1024L * 1024L // 64 MB disk cap
    private const val DISK_CACHE_DIR = "thumbnails"
    @Volatile private var diskPrunedThisSession = false

    private val cache = object : LruCache<String, ImageBitmap>(MAX_MEMORY_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            // Estimate RGB_565 footprint (2 bytes/px) in KB, minimum 1 KB
            val bytes = value.width.toLong() * value.height.toLong() * 2L
            return (bytes / 1024L).toInt().coerceAtLeast(1)
        }
    }
    internal val decodeSemaphore = Semaphore(3)
    internal val pdfMutex = Mutex()

    internal fun pruneDiskCacheIfNeeded(context: Context) {
        if (diskPrunedThisSession) return
        diskPrunedThisSession = true
        runCatching {
            val dir = File(context.cacheDir, DISK_CACHE_DIR)
            if (!dir.exists()) return
            val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
            var total = files.sumOf { it.length() }
            if (total <= MAX_DISK_BYTES) return
            val target = (MAX_DISK_BYTES * 3L) / 4L
            files.sortedBy { it.lastModified() }.forEach { f ->
                if (total <= target) return@forEach
                val len = f.length()
                if (f.delete()) total -= len
            }
        }
    }

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }

    fun clear() {
        cache.evictAll()
    }

    internal fun diskFileFor(context: Context, key: String): File {
        val dir = File(context.cacheDir, DISK_CACHE_DIR)
        if (!dir.exists()) runCatching { dir.mkdirs() }
        val hash = sha1Hex(key)
        return File(dir, "$hash.jpg")
    }

    private fun sha1Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append("0123456789abcdef"[v ushr 4])
            sb.append("0123456789abcdef"[v and 0x0F])
        }
        return sb.toString()
    }
}

@Composable
fun rememberFileThumbnail(
    item: FileItem,
    context: Context,
    targetPx: Int = 144
): State<ImageBitmap?> {
    val bucketPx = when {
        targetPx <= 160 -> 144
        targetPx <= 260 -> 224
        targetPx <= 420 -> 384
        else -> 480
    }
    val isPdf = !item.isDirectory && item.extension.equals("pdf", ignoreCase = true)
    val supported = !item.isDirectory &&
        !item.path.startsWith("zip://") &&
        !item.path.startsWith("trash://") &&
        !item.path.startsWith("filter://") &&
        (
            item.category == FileCategory.IMAGE ||
                item.category == FileCategory.VIDEO ||
                item.category == FileCategory.AUDIO ||
                item.category == FileCategory.APK ||
                isPdf
            )

    val cacheKey = "${item.path}:${item.lastModifiedMs}:${item.sizeBytes}:$bucketPx"
    return produceState<ImageBitmap?>(
        initialValue = if (supported) ThumbnailCache.get(cacheKey) else null,
        key1 = cacheKey
    ) {
        if (!supported || value != null) return@produceState

        val loaded = withContext(Dispatchers.IO) {
            // L1 RAM check
            ThumbnailCache.get(cacheKey)?.let { return@withContext it }

            // L2 Disk cache check (0ms across app restarts)
            ThumbnailCache.pruneDiskCacheIfNeeded(context)
            val diskFile = ThumbnailCache.diskFileFor(context, cacheKey)
            if (diskFile.exists() && diskFile.length() > 0L) {
                val diskBmp = runCatching {
                    BitmapFactory.decodeFile(
                        diskFile.absolutePath,
                        BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                    )
                }.getOrNull()
                if (diskBmp != null) {
                    val img = diskBmp.asImageBitmap()
                    ThumbnailCache.put(cacheKey, img)
                    return@withContext img
                }
            }

            // Controlled decode (max 3 concurrent)
            ThumbnailCache.decodeSemaphore.withPermit {
                ThumbnailCache.get(cacheKey)?.let { return@withPermit it }

                val targetPx = bucketPx
                val rawBmp: Bitmap? = when {
                    item.category == FileCategory.IMAGE -> decodeSampledImage(item.path, targetPx)
                    item.category == FileCategory.VIDEO -> decodeVideoThumbnail(item.path, targetPx)
                    item.category == FileCategory.AUDIO -> decodeAudioAlbumArt(item.path, targetPx)
                    item.category == FileCategory.APK -> decodeApkIcon(context, item.path, targetPx)
                    isPdf -> ThumbnailCache.pdfMutex.withLock { decodePdfPageOne(item.path, targetPx) }
                    else -> null
                }

                if (rawBmp != null) {
                    // Persist compressed JPEG to L2 disk cache (skip APK icons to preserve transparency)
                    if (item.category != FileCategory.APK) {
                        runCatching {
                            FileOutputStream(diskFile).use { fos ->
                                rawBmp.compress(Bitmap.CompressFormat.JPEG, 80, fos)
                            }
                        }
                    }
                    rawBmp.asImageBitmap().also { ThumbnailCache.put(cacheKey, it) }
                } else {
                    null
                }
            }
        }
        value = loaded
    }
}

private fun decodeSampledImage(path: String, targetPx: Int): Bitmap? = runCatching {
    val file = File(path)
    if (!file.exists() || !file.canRead()) return@runCatching null

    val boundsOpts = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
    }
    BitmapFactory.decodeFile(path, boundsOpts)
    if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@runCatching null

    val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, targetPx, targetPx)
    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    BitmapFactory.decodeFile(path, decodeOpts)
}.getOrNull()

private fun decodeVideoThumbnail(path: String, targetPx: Int): Bitmap? = runCatching {
    val file = File(path)
    if (!file.exists() || !file.canRead()) return@runCatching null

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching {
            ThumbnailUtils.createVideoThumbnail(file, Size(targetPx, targetPx), null)
        }.getOrNull()?.let { return@runCatching it }
    }

    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(path)
        retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.frameAtTime
    } finally {
        runCatching { retriever.release() }
    }
}.getOrNull()

private fun decodeAudioAlbumArt(path: String, targetPx: Int): Bitmap? = runCatching {
    val file = File(path)
    if (!file.exists() || !file.canRead()) return@runCatching null

    val retriever = MediaMetadataRetriever()
    val artBytes = try {
        retriever.setDataSource(path)
        retriever.embeddedPicture
    } finally {
        runCatching { retriever.release() }
    } ?: return@runCatching null

    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(artBytes, 0, artBytes.size, boundsOpts)
    if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@runCatching null

    val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, targetPx, targetPx)
    BitmapFactory.decodeByteArray(
        artBytes,
        0,
        artBytes.size,
        BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
    )
}.getOrNull()

private fun decodePdfPageOne(path: String, targetPx: Int): Bitmap? = runCatching {
    val file = File(path)
    if (!file.exists() || !file.canRead()) return@runCatching null

    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
        PdfRenderer(pfd).use { renderer ->
            if (renderer.pageCount <= 0) return@runCatching null
            renderer.openPage(0).use { page ->
                val maxDim = maxOf(page.width, page.height).coerceAtLeast(1)
                val scale = targetPx.toFloat() / maxDim.toFloat()
                val outW = (page.width * scale).toInt().coerceAtLeast(1)
                val outH = (page.height * scale).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        }
    }
}.getOrNull()

private fun decodeApkIcon(context: Context, apkPath: String, targetPx: Int): Bitmap? = runCatching {
    val file = File(apkPath)
    if (!file.exists() || !file.canRead()) return@runCatching null

    val pm = context.packageManager
    val pkgInfo = pm.getPackageArchiveInfo(apkPath, PackageManager.GET_META_DATA) ?: return@runCatching null
    val appInfo = pkgInfo.applicationInfo ?: return@runCatching null
    appInfo.sourceDir = apkPath
    appInfo.publicSourceDir = apkPath

    val drawable = appInfo.loadIcon(pm) ?: return@runCatching null
    val bitmap = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    bitmap
}.getOrNull()

private fun calculateInSampleSize(
    rawWidth: Int,
    rawHeight: Int,
    reqWidth: Int,
    reqHeight: Int
): Int {
    var inSampleSize = 1
    if (rawHeight > reqHeight || rawWidth > reqWidth) {
        val halfHeight = rawHeight / 2
        val halfWidth = rawWidth / 2
        while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
            inSampleSize *= 2
        }
    }
    return inSampleSize.coerceAtLeast(1)
}
