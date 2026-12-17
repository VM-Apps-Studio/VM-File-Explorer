package com.vm.fileexplorer.data.repository

import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.data.filesystem.BookmarkItem
import com.vm.fileexplorer.data.filesystem.DuplicateGroup
import com.vm.fileexplorer.data.filesystem.ConflictResolution
import com.vm.fileexplorer.data.filesystem.FileItem
import com.vm.fileexplorer.data.filesystem.FileOperationProgress
import com.vm.fileexplorer.data.filesystem.LocalFileDataSource
import com.vm.fileexplorer.data.filesystem.PrivacyVaultManager
import com.vm.fileexplorer.data.filesystem.VaultItem
import com.vm.fileexplorer.data.filesystem.QuickFilter
import com.vm.fileexplorer.data.filesystem.SearchFilter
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
    private val trashManager: TrashManager,
    private val privacyVaultManager: PrivacyVaultManager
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

    fun listQuickFilterStream(filter: QuickFilter, showHidden: Boolean): Flow<List<FileItem>> =
        localDataSource.listQuickFilterStream(getPrimaryRootPath(), filter, showHidden)

    fun listDirectoryStream(
        path: String,
        showHidden: Boolean,
        sortField: SortField,
        sortOrder: SortOrder
    ): Flow<AppResult<List<FileItem>>> =
        localDataSource.listDirectoryStream(path, showHidden, sortField, sortOrder)

    suspend fun listDirectory(
        path: String,
        showHidden: Boolean,
        sortField: SortField,
        sortOrder: SortOrder,
        archivePassword: String? = null
    ): AppResult<List<FileItem>> {
        val filter = QuickFilter.fromVirtualPath(path)
        return when {
            filter != null -> localDataSource.listQuickFilter(getPrimaryRootPath(), filter, showHidden)
            ZipEngine.isVirtualZipPath(path) -> zipEngine.listZipEntries(path, sortField, sortOrder, archivePassword)
            else -> localDataSource.listDirectory(path, showHidden, sortField, sortOrder)
        }
    }

    suspend fun calculateFolderSize(path: String): Pair<Long, Int> =
        localDataSource.calculateFolderSize(path)

    suspend fun extractSingleZipEntryToCache(
        virtualPath: String,
        cacheDir: File,
        password: String? = null
    ): AppResult<File> = zipEngine.extractSingleEntryToCache(virtualPath, cacheDir, password)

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

    fun findConflicts(sourcePaths: List<String>, destDirPath: String): Pair<List<String>, Boolean> =
        localDataSource.findConflicts(sourcePaths, destDirPath)

    suspend fun copyOrMovePaths(
        sourcePaths: List<String>,
        destDirPath: String,
        move: Boolean,
        conflictResolution: ConflictResolution = ConflictResolution.KEEP_BOTH,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = localDataSource.copyOrMovePaths(sourcePaths, destDirPath, move, conflictResolution, onProgress)

    suspend fun searchFiles(
        rootPath: String,
        query: String,
        showHidden: Boolean,
        filter: SearchFilter = SearchFilter()
    ): AppResult<List<FileItem>> = localDataSource.searchFiles(rootPath, query, showHidden, filter)

    suspend fun createZip(
        sourcePaths: List<String>,
        destZipPath: String,
        password: String? = null,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<File> = zipEngine.createZip(sourcePaths, destZipPath, password, onProgress)

    suspend fun addFilesToZip(
        zipPath: String,
        sourcePaths: List<String>,
        innerPrefix: String,
        password: String? = null
    ): AppResult<Unit> = zipEngine.addFilesToZip(zipPath, sourcePaths, innerPrefix, password)

    suspend fun removeEntriesFromZip(
        zipPath: String,
        virtualEntryPaths: List<String>,
        password: String? = null
    ): AppResult<Int> = zipEngine.removeEntriesFromZip(zipPath, virtualEntryPaths, password)

    suspend fun extractZip(
        zipPath: String,
        destDirPath: String,
        password: String? = null,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = zipEngine.extractZip(zipPath, destDirPath, password, onProgress)

    fun searchFilesStream(
        rootPath: String,
        query: String,
        showHidden: Boolean,
        filter: SearchFilter = SearchFilter()
    ): Flow<AppResult<List<FileItem>>> =
        localDataSource.searchFilesStream(rootPath, query, showHidden, filter)

    fun analyzeStorageStream(rootPath: String): Flow<AppResult<StorageBreakdown>> =
        localDataSource.analyzeStorageStream(rootPath)

    fun findDuplicatesStream(rootPath: String): Flow<AppResult<List<DuplicateGroup>>> =
        localDataSource.findDuplicatesStream(rootPath)

    suspend fun analyzeStorage(rootPath: String): AppResult<StorageBreakdown> =
        localDataSource.analyzeStorage(rootPath)

    suspend fun findDuplicates(rootPath: String): AppResult<List<DuplicateGroup>> =
        localDataSource.findDuplicates(rootPath)

    suspend fun listVaultItems(): AppResult<List<VaultItem>> =
        privacyVaultManager.listVaultItems()

    suspend fun hideItems(
        paths: List<String>,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = privacyVaultManager.hideItems(paths, onProgress)

    suspend fun unhideItems(
        items: List<VaultItem>,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = privacyVaultManager.unhideItems(items, onProgress)

    suspend fun deleteVaultItemsPermanently(items: List<VaultItem>): AppResult<Int> =
        privacyVaultManager.deleteVaultItemsPermanently(items)

    suspend fun exportVaultBackup(
        password: String,
        destDir: File,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<File> = privacyVaultManager.exportEncryptedBackup(password, destDir, onProgress)

    suspend fun importVaultBackupFromUri(
        uri: android.net.Uri,
        password: String,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = privacyVaultManager.importEncryptedBackupFromUri(uri, password, onProgress)

    suspend fun decryptVaultItemForPreview(item: VaultItem, cacheDir: File): AppResult<File> =
        privacyVaultManager.decryptToCacheForPreview(item, cacheDir)

    fun clearVaultPreviewCache(cacheDir: File) =
        privacyVaultManager.clearPreviewCache(cacheDir)

    suspend fun lockFolders(
        folderPaths: List<String>,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = privacyVaultManager.lockFolders(folderPaths, onProgress)

    suspend fun unlockFolder(
        folderPath: String,
        onProgress: (FileOperationProgress) -> Unit = {}
    ): AppResult<Int> = privacyVaultManager.unlockFolder(folderPath, onProgress)
}
