package com.vm.fileexplorer.data.filesystem

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.webkit.MimeTypeMap
import com.vm.fileexplorer.R
import java.io.File
import java.io.FileNotFoundException
import java.util.Locale

class VmDocumentsProvider : DocumentsProvider() {

    companion object {
        private const val ROOT_DOWNLOADS = "vm_downloads"
        private const val ROOT_ID = "vm_primary_storage"

        private val DEFAULT_ROOT_PROJECTION = arrayOf(
            Root.COLUMN_ROOT_ID,
            Root.COLUMN_MIME_TYPES,
            Root.COLUMN_FLAGS,
            Root.COLUMN_ICON,
            Root.COLUMN_TITLE,
            Root.COLUMN_SUMMARY,
            Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_AVAILABLE_BYTES
        )

        private val DEFAULT_DOCUMENT_PROJECTION = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_FLAGS,
            Document.COLUMN_SIZE
        )
    }

    override fun onCreate(): Boolean = true

    private fun downloadsDir(): File {
        val pub = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return if (pub.exists()) pub else File(Environment.getExternalStorageDirectory(), "Download")
    }

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_ROOT_PROJECTION)
        val rootDir = Environment.getExternalStorageDirectory()
        val dlDir = downloadsDir()

        val dlTitle = context?.getString(R.string.documents_provider_downloads_title) ?: "Downloads (VM)"
        val dlSummary = context?.getString(R.string.documents_provider_downloads_summary) ?: "Direct Download Folder • Newest First"
        result.newRow().apply {
            add(Root.COLUMN_ROOT_ID, ROOT_DOWNLOADS)
            add(Root.COLUMN_DOCUMENT_ID, dlDir.absolutePath)
            add(Root.COLUMN_TITLE, dlTitle)
            add(Root.COLUMN_SUMMARY, dlSummary)
            // Keep Downloads (VM) as a direct shortcut without duplicating ROOT_ID's Recents/Search results
            add(Root.COLUMN_FLAGS, Root.FLAG_LOCAL_ONLY)
            add(Root.COLUMN_MIME_TYPES, "*/*")
            add(Root.COLUMN_AVAILABLE_BYTES, dlDir.freeSpace)
            add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
        }

        val appName = context?.getString(R.string.app_name) ?: "VM File Explorer"
        val summary = context?.getString(R.string.documents_provider_summary) ?: "Internal Storage"
        result.newRow().apply {
            add(Root.COLUMN_ROOT_ID, ROOT_ID)
            add(Root.COLUMN_DOCUMENT_ID, rootDir.absolutePath)
            add(Root.COLUMN_TITLE, appName)
            add(Root.COLUMN_SUMMARY, summary)
            add(Root.COLUMN_FLAGS, Root.FLAG_LOCAL_ONLY or Root.FLAG_SUPPORTS_RECENTS or Root.FLAG_SUPPORTS_SEARCH)
            add(Root.COLUMN_MIME_TYPES, "*/*")
            add(Root.COLUMN_AVAILABLE_BYTES, rootDir.freeSpace)
            add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
        }
        return result
    }

    override fun queryDocument(documentId: String?, projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val file = documentId?.let { File(it) } ?: throw FileNotFoundException("Missing documentId")
        if (!file.exists()) throw FileNotFoundException("File not found: $documentId")
        includeFile(result, file)
        return result
    }

    override fun queryChildDocuments(
        parentDocumentId: String?,
        projection: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val parent = parentDocumentId?.let { File(it) } ?: Environment.getExternalStorageDirectory()
        val children = parent.listFiles()
            ?.filter { !it.name.startsWith(".") }
            ?.sortedWith(
                compareByDescending<File> { it.isDirectory }
                    .thenByDescending { it.lastModified() }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
            .orEmpty()
        children.forEach { includeFile(result, it) }
        return result
    }

    override fun queryRecentDocuments(rootId: String?, projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val root = Environment.getExternalStorageDirectory()
        val candidates = if (rootId == ROOT_DOWNLOADS) {
            listOf(downloadsDir())
        } else {
            listOf(
                downloadsDir(),
                File(root, "Documents"),
                File(root, "Pictures"),
                root
            )
        }.filter { it.exists() && it.isDirectory }

        val recentFiles = candidates
            .flatMap { dir -> dir.listFiles()?.toList().orEmpty() }
            .filter { it.isFile && !it.name.startsWith(".") }
            .distinctBy { it.absolutePath }
            .sortedByDescending { it.lastModified() }
            .take(30)

        recentFiles.forEach { includeFile(result, it) }
        return result
    }

    override fun querySearchDocuments(
        rootId: String?,
        query: String?,
        projection: Array<out String>?
    ): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val q = query?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (q.isEmpty()) return result

        val startDir = if (rootId == ROOT_DOWNLOADS) downloadsDir() else Environment.getExternalStorageDirectory()
        val matches = mutableListOf<File>()
        fun walk(dir: File, depth: Int) {
            if (depth > 4 || matches.size >= 50) return
            val children = dir.listFiles() ?: return
            for (child in children) {
                if (child.name.startsWith(".")) continue
                if (child.name.lowercase(Locale.ROOT).contains(q)) {
                    matches.add(child)
                    if (matches.size >= 50) return
                }
                if (child.isDirectory) {
                    walk(child, depth + 1)
                }
            }
        }
        walk(startDir, 0)
        matches.sortedByDescending { it.lastModified() }.forEach { includeFile(result, it) }
        return result
    }

    override fun openDocument(
        documentId: String?,
        mode: String?,
        signal: CancellationSignal?
    ): ParcelFileDescriptor {
        val file = documentId?.let { File(it) } ?: throw FileNotFoundException("Missing documentId")
        if (!file.exists()) throw FileNotFoundException("File not found: $documentId")
        val accessMode = ParcelFileDescriptor.parseMode(mode ?: "r")
        return ParcelFileDescriptor.open(file, accessMode)
    }

    private fun includeFile(result: MatrixCursor, file: File) {
        val mimeType = getMimeType(file)
        val flags = if (file.isDirectory) 0 else Document.FLAG_SUPPORTS_THUMBNAIL
        result.newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, file.absolutePath)
            add(Document.COLUMN_DISPLAY_NAME, file.name)
            add(Document.COLUMN_SIZE, if (file.isDirectory) 0L else file.length())
            add(Document.COLUMN_MIME_TYPE, mimeType)
            add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
            add(Document.COLUMN_FLAGS, flags)
        }
    }

    private fun getMimeType(file: File): String {
        if (file.isDirectory) return Document.MIME_TYPE_DIR
        val ext = file.extension.lowercase(Locale.ROOT)
        if (ext.isNotEmpty()) {
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            if (mime != null) return mime
        }
        return "application/octet-stream"
    }
}
