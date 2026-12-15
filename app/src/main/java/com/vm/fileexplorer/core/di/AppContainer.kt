package com.vm.fileexplorer.core.di

import android.content.Context
import com.vm.fileexplorer.data.filesystem.LocalFileDataSource
import com.vm.fileexplorer.data.filesystem.PrivacyVaultManager
import com.vm.fileexplorer.data.filesystem.StoragePermissionHelper
import com.vm.fileexplorer.data.filesystem.TrashManager
import com.vm.fileexplorer.data.filesystem.ZipEngine
import com.vm.fileexplorer.data.local.BookmarksDataStore
import com.vm.fileexplorer.data.local.ThemePreferencesDataStore
import com.vm.fileexplorer.data.repository.FileRepository
import com.vm.fileexplorer.data.repository.PreferencesRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val themeDataStore = ThemePreferencesDataStore(appContext)
    val preferencesRepository = PreferencesRepository(themeDataStore)

    val storagePermissionHelper = StoragePermissionHelper(appContext)

    private val localFileDataSource = LocalFileDataSource(appContext)
    private val zipEngine = ZipEngine()
    private val bookmarksDataStore = BookmarksDataStore(appContext)
    private val trashManager = TrashManager(appContext) { localFileDataSource.getPrimaryRootPath() }
    private val privacyVaultManager = PrivacyVaultManager(appContext)
    val fileRepository = FileRepository(localFileDataSource, zipEngine, bookmarksDataStore, trashManager, privacyVaultManager)
}
