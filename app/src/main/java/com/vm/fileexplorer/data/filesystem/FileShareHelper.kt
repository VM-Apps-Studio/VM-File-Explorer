package com.vm.fileexplorer.data.filesystem

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.vm.fileexplorer.core.common.AppLogger
import java.io.File
import java.util.Locale

object FileShareHelper {

    private fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun mimeTypeFor(file: File): String {
        val ext = file.extension.lowercase(Locale.ROOT)
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    }

    fun shareFiles(context: Context, paths: List<String>, chooserTitle: String): Boolean {
        val files = paths.map { File(it) }.filter { it.exists() && !it.isDirectory }
        if (files.isEmpty()) return false
        return try {
            val intent = if (files.size == 1) {
                val file = files.first()
                Intent(Intent.ACTION_SEND).apply {
                    type = mimeTypeFor(file)
                    putExtra(Intent.EXTRA_STREAM, uriForFile(context, file))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                val uris = ArrayList<Uri>(files.map { uriForFile(context, it) })
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
            true
        } catch (e: Exception) {
            AppLogger.e("FileShareHelper", "Share failed", e)
            false
        }
    }

    fun openWith(context: Context, path: String, chooserTitle: String): Boolean {
        val file = File(path)
        if (!file.exists() || file.isDirectory) return false
        return try {
            val uri = uriForFile(context, file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeTypeFor(file))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
            true
        } catch (e: Exception) {
            AppLogger.e("FileShareHelper", "Open with failed", e)
            false
        }
    }

    fun installApk(context: Context, path: String): Boolean {
        val file = File(path)
        if (!file.exists() || file.isDirectory) return false
        return try {
            if (!context.packageManager.canRequestPackageInstalls()) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                return true
            }
            val uri = uriForFile(context, file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            AppLogger.e("FileShareHelper", "Install APK failed", e)
            false
        }
    }
}
