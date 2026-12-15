package com.vm.fileexplorer.data.repository

import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.data.filesystem.BookmarkItem
import com.vm.fileexplorer.data.filesystem.FileItem
import com.vm.fileexplorer.data.filesystem.FileOperationProgress
import com.vm.fileexplorer.data.filesystem.LocalFileDataSource
import com.vm.fileexplorer.data.filesystem.QuickFilter
import com.vm.fileexplorer.data.filesystem.SortField
import com.vm.fileexplorer.data.filesystem.SortOrder
import com.vm.fileexplorer.data.filesystem.StorageBreakdown
import com.vm.fileexplorer.data.filesystem.StorageRoot
import com.vm.fileexplorer.data.filesystem.TrashItem
import com.vm.fileexplorer.data.filesystem.TrashManager
import com.vm.fileexplorer.data.filesystem.ZipEngine
import com.vm.fileexplorer.data.local.BookmarksDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

class FileRepository(
    private val localDataSource: LocalFileDataSource,
    private val zipEngine: ZipEngine,
    private val bookmarksDataStore: BookmarksDataStore,
    private val trashManager: TrashManager
) {
    fun getPrimaryRootPath(): String = localDataSource.getPrimaryRootPath()

    suspend fun getStorageRoots(): List<StorageRoot> = localDataSource.getStorageRoots()

    fun observeBookmarks(): Flow<List<BookmarkItem>> =
        bookmarksDataStore.customBookmarksFlow.map { custom ->
            bookmarksDataStore.defaultBookmarks() + custom
        }

    suspend fun addBookmark(label: String, path: String) =
        bookmarksDataStore.addBookmark(label, path)

    suspend fun removeBookmark(path: String) =
        bookmarksDataStore.removeBookmark(path)

    suspend fun listDirectory(
        path: String,
        showHidden: Boolean,
        sortField: SortField,
        sortOrder: SortOrder
    ): AppResult<List<FileItem>> {
        val filter = QuickFilter.fromVirtualPath(path)
        return when {
            filter != null -> localDataSource.listQuickFilter(getPrimaryRootPath(), filter, showHidden)
            ZipEngine.isVirtualZipPath(path) -> zipEngine.listZipEntries(path, sortField, sortOrder)
            else -> localDataSource.listDirectory(path, showHidden, sortField, sortOrder)
        }
    }

    suspend fun calculateFolderSize(path: String): Pair<Long, Int> =
        localDataSource.calculateFolderSize(path)

    suspend fun extractSingleZipEntryToCache(virtualPath: String, cacheDir: File): AppResult<File> =
        zipEngine.extractSingleEntryToCache(virtualPath, cacheDir)

    suspend fun createFolder(parentPath: String, name: String): AppResult<FileItem> =
        localDataSource.createFolder(parentPath, name)

    suspend fun createFile(parentPath: String, name: String): AppResult<FileItem> =
        localDataSource.createFile(parentPath, name)

    suspend fun rename(path: String, newName: String): AppResult<FileItem> =
        localDataSource.rename(path, newName)

    suspend fun moveToTrash(
        paths: List<String>,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = trashManager.moveToTrash(paths, onProgress)

    suspend fun listTrash(): AppResult<List<TrashItem>> = trashManager.listTrash()

    suspend fun restoreTrashItem(item: TrashItem): AppResult<File> = trashManager.restoreItem(item)

    suspend fun deleteTrashPermanently(item: TrashItem): AppResult<Unit> = trashManager.deletePermanently(item)

    suspend fun emptyTrash(): AppResult<Unit> = trashManager.emptyTrash()

    suspend fun deletePaths(
        paths: List<String>,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = localDataSource.deletePaths(paths, onProgress)

    suspend fun copyOrMovePaths(
        sourcePaths: List<String>,
        destDirPath: String,
        move: Boolean,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = localDataSource.copyOrMovePaths(sourcePaths, destDirPath, move, onProgress)

    suspend fun searchFiles(
        rootPath: String,
        query: String,
        showHidden: Boolean
    ): AppResult<List<FileItem>> = localDataSource.searchFiles(rootPath, query, showHidden)

    suspend fun createZip(
        sourcePaths: List<String>,
        destZipPath: String,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<File> = zipEngine.createZip(sourcePaths, destZipPath, onProgress)

    suspend fun extractZip(
        zipPath: String,
        destDirPath: String,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = zipEngine.extractZip(zipPath, destDirPath, onProgress)

    suspend fun analyzeStorage(rootPath: String): AppResult<StorageBreakdown> =
        localDataSource.analyzeStorage(rootPath)
}
