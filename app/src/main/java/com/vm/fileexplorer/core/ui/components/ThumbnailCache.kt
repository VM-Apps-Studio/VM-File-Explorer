package com.vm.fileexplorer.core.ui.components

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object ThumbnailCache {
    private val cache = object : LruCache<String, ImageBitmap>(72) {}

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }

    fun clear() {
        cache.evictAll()
    }
}

@Composable
fun rememberFileThumbnail(
    item: FileItem,
    context: Context
): State<ImageBitmap?> {
    val cacheKey = "${item.path}:${item.lastModifiedMs}:${item.sizeBytes}"
    return produceState<ImageBitmap?>(
        initialValue = ThumbnailCache.get(cacheKey),
        key1 = cacheKey
    ) {
        if (value != null) return@produceState
        if (item.isDirectory) return@produceState
        if (item.path.startsWith("zip://") ||
            item.path.startsWith("trash://") ||
            item.path.startsWith("filter://")
        ) {
            return@produceState
        }
        if (item.category != FileCategory.IMAGE && item.category != FileCategory.APK) {
            return@produceState
        }

        val loaded = withContext(Dispatchers.IO) {
            ThumbnailCache.get(cacheKey) ?: run {
                val bmp = when (item.category) {
                    FileCategory.IMAGE -> decodeSampledImage(item.path, targetPx = 112)
                    FileCategory.APK -> decodeApkIcon(context, item.path, targetPx = 112)
                    else -> null
                }
                bmp?.also { ThumbnailCache.put(cacheKey, it) }
            }
        }
        value = loaded
    }
}

private fun decodeSampledImage(path: String, targetPx: Int): ImageBitmap? = runCatching {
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
    BitmapFactory.decodeFile(path, decodeOpts)?.asImageBitmap()
}.getOrNull()

private fun decodeApkIcon(context: Context, apkPath: String, targetPx: Int): ImageBitmap? = runCatching {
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
    bitmap.asImageBitmap()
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
