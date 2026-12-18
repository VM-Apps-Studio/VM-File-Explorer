package com.vm.fileexplorer.feature.tools

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.ErrorReason
import com.vm.fileexplorer.core.common.UiState
import com.vm.fileexplorer.data.local.InstantListCache
import com.vm.fileexplorer.data.repository.FileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class InstalledAppItem(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val apkPath: String,
    val apkSizeBytes: Long,
    val isSystemApp: Boolean,
    val icon: ImageBitmap?
)

data class LeftoverInfo(
    val appName: String,
    val packageName: String,
    val folders: List<File>,
    val totalBytes: Long
)

enum class AppFilterTab { USER, SYSTEM }
enum class AppSortOption { NAME, SIZE_DESC }

data class AppsManagerUiState(
    val appsState: UiState<List<InstalledAppItem>> = UiState.Loading,
    val selectedTab: AppFilterTab = AppFilterTab.USER,
    val sortOption: AppSortOption = AppSortOption.NAME,
    val searchQuery: String = "",
    val isRefreshing: Boolean = false,
    val pendingLeftover: LeftoverInfo? = null
) {
    fun filteredApps(): List<InstalledAppItem> {
        val list = (appsState as? UiState.Success)?.data ?: return emptyList()
        val tabFiltered = list.filter {
            if (selectedTab == AppFilterTab.USER) !it.isSystemApp else it.isSystemApp
        }
        val q = searchQuery.trim()
        val searched = if (q.isEmpty()) {
            tabFiltered
        } else {
            tabFiltered.filter {
                it.appName.contains(q, ignoreCase = true) ||
                    it.packageName.contains(q, ignoreCase = true)
            }
        }
        return when (sortOption) {
            AppSortOption.NAME -> searched.sortedBy { it.appName.lowercase() }
            AppSortOption.SIZE_DESC -> searched.sortedByDescending { it.apkSizeBytes }
        }
    }
}

class AppsManagerViewModel(
    private val context: Context,
    private val fileRepository: FileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppsManagerUiState())
    val uiState: StateFlow<AppsManagerUiState> = _uiState.asStateFlow()

    init {
        loadApps()
    }

    @Suppress("DEPRECATION")
    fun loadApps(pullRefresh: Boolean = false) {
        viewModelScope.launch {
            val cachedApps = InstantListCache.cachedApps
            _uiState.update {
                when {
                    pullRefresh -> it.copy(isRefreshing = true)
                    !cachedApps.isNullOrEmpty() -> it.copy(appsState = UiState.Success(cachedApps))
                    else -> it.copy(appsState = UiState.Loading)
                }
            }
            val result = runCatching {
                val pm = context.packageManager
                val orderedApps = withContext(Dispatchers.IO) {
                    pm.getInstalledApplications(PackageManager.GET_META_DATA)
                        .filter { it.sourceDir != null }
                        .sortedWith(
                            compareBy<ApplicationInfo> { (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0 }
                                .thenBy { it.packageName.lowercase() }
                        )
                }

                if (orderedApps.isEmpty()) {
                    _uiState.update { it.copy(isRefreshing = false, appsState = UiState.Empty) }
                    return@runCatching
                }

                val collected = ArrayList<InstalledAppItem>(orderedApps.size)
                val batchSize = 20
                var lastEmitted = 0

                for (appInfo in orderedApps) {
                    val item = withContext(Dispatchers.IO) {
                        val srcPath = appInfo.sourceDir ?: return@withContext null
                        val pkgInfo = runCatching { pm.getPackageInfo(appInfo.packageName, 0) }.getOrNull()
                        val label = runCatching { appInfo.loadLabel(pm).toString() }.getOrDefault(appInfo.packageName)
                        val iconBmp = runCatching {
                            val d = appInfo.loadIcon(pm)
                            val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bmp)
                            d.setBounds(0, 0, canvas.width, canvas.height)
                            d.draw(canvas)
                            bmp.asImageBitmap()
                        }.getOrNull()
                        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                        InstalledAppItem(
                            appName = label,
                            packageName = appInfo.packageName,
                            versionName = pkgInfo?.versionName ?: "—",
                            apkPath = srcPath,
                            apkSizeBytes = File(srcPath).length(),
                            isSystemApp = isSystem,
                            icon = iconBmp
                        )
                    } ?: continue

                    collected.add(item)
                    if (collected.size - lastEmitted >= batchSize) {
                        lastEmitted = collected.size
                        val snapshot = collected.sortedBy { it.appName.lowercase() }
                        _uiState.update {
                            it.copy(
                                isRefreshing = false,
                                appsState = UiState.Success(snapshot)
                            )
                        }
                    }
                }

                val finalSorted = collected.sortedBy { it.appName.lowercase() }
                InstantListCache.cachedApps = finalSorted
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        appsState = if (finalSorted.isEmpty()) UiState.Empty else UiState.Success(finalSorted)
                    )
                }
            }
            result.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        appsState = UiState.Error(ErrorReason.IO_ERROR, err.message)
                    )
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    fun onUninstallReturned(app: InstalledAppItem, onUninstalled: (String) -> Unit) {
        viewModelScope.launch {
            val stillInstalled = withContext(Dispatchers.IO) {
                runCatching {
                    context.packageManager.getPackageInfo(app.packageName, 0)
                    true
                }.getOrDefault(false)
            }
            if (stillInstalled) return@launch

            // Immediately remove from current list without waiting for a full reload
            _uiState.update { state ->
                val current = (state.appsState as? UiState.Success)?.data.orEmpty()
                val updated = current.filterNot { it.packageName == app.packageName }
                state.copy(
                    appsState = if (updated.isEmpty()) UiState.Empty else UiState.Success(updated)
                )
            }
            onUninstalled(app.appName)

            // Scan for leftover residual app folders (Advanced Uninstaller)
            val leftovers = withContext(Dispatchers.IO) {
                findResidualFolders(app.packageName)
            }
            if (leftovers.first.isNotEmpty()) {
                _uiState.update {
                    it.copy(
                        pendingLeftover = LeftoverInfo(
                            appName = app.appName,
                            packageName = app.packageName,
                            folders = leftovers.first,
                            totalBytes = leftovers.second
                        )
                    )
                }
            }
        }
    }

    fun cleanPendingLeftovers(onCleaned: (Long) -> Unit) {
        val info = _uiState.value.pendingLeftover ?: return
        _uiState.update { it.copy(pendingLeftover = null) }
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) {
                var bytes = 0L
                info.folders.forEach { folder ->
                    val sz = folderSize(folder)
                    if (folder.deleteRecursively()) {
                        bytes += sz
                    }
                }
                bytes
            }
            onCleaned(freed)
        }
    }

    fun dismissLeftoverDialog() {
        _uiState.update { it.copy(pendingLeftover = null) }
    }

    private fun findResidualFolders(packageName: String): Pair<List<File>, Long> {
        val root = File(fileRepository.getPrimaryRootPath())
        val candidates = listOf(
            File(root, "Android/data/$packageName"),
            File(root, "Android/obb/$packageName"),
            File(root, "Android/media/$packageName")
        )
        val existing = candidates.filter { it.exists() && it.canWrite() }
        val total = existing.sumOf { folderSize(it) }
        return existing to total
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        var sum = 0L
        dir.listFiles()?.forEach { child ->
            sum += if (child.isDirectory) folderSize(child) else child.length()
        }
        return sum
    }

    fun selectTab(tab: AppFilterTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectSort(option: AppSortOption) {
        _uiState.update { it.copy(sortOption = option) }
    }

    fun updateSearch(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun backupApk(app: InstalledAppItem, onResult: (AppResult<File>) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val backupDir = File(fileRepository.getPrimaryRootPath(), "Download/VM_APK_Backups")
                    if (!backupDir.exists()) backupDir.mkdirs()
                    val safeName = app.appName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val destFile = File(backupDir, "${safeName}_v${app.versionName}.apk")
                    File(app.apkPath).inputStream().use { input ->
                        destFile.outputStream().use { output -> input.copyTo(output, 16 * 1024) }
                    }
                    destFile
                }.fold(
                    onSuccess = { AppResult.Success(it) },
                    onFailure = { AppResult.Failure(ErrorReason.IO_ERROR, it.message) }
                )
            }
            onResult(res)
        }
    }

    fun copyApkToCacheForShare(app: InstalledAppItem, onReady: (File?) -> Unit) {
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) {
                runCatching {
                    val shareDir = File(context.cacheDir, "shared_apks").apply { mkdirs() }
                    val safeName = app.appName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val dest = File(shareDir, "${safeName}_v${app.versionName}.apk")
                    File(app.apkPath).inputStream().use { input ->
                        dest.outputStream().use { output -> input.copyTo(output, 16 * 1024) }
                    }
                    dest
                }.getOrNull()
            }
            onReady(cached)
        }
    }

    companion object {
        fun factory(context: Context, fileRepository: FileRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AppsManagerViewModel(context.applicationContext, fileRepository) as T
                }
            }
    }
}
