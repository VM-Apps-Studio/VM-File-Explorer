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

enum class AppFilterTab { USER, SYSTEM }

data class AppsManagerUiState(
    val appsState: UiState<List<InstalledAppItem>> = UiState.Loading,
    val selectedTab: AppFilterTab = AppFilterTab.USER,
    val searchQuery: String = ""
) {
    fun filteredApps(): List<InstalledAppItem> {
        val list = (appsState as? UiState.Success)?.data ?: return emptyList()
        val tabFiltered = list.filter {
            if (selectedTab == AppFilterTab.USER) !it.isSystemApp else it.isSystemApp
        }
        val q = searchQuery.trim()
        if (q.isEmpty()) return tabFiltered
        return tabFiltered.filter {
            it.appName.contains(q, ignoreCase = true) ||
                it.packageName.contains(q, ignoreCase = true)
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
    fun loadApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(appsState = UiState.Loading) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val pm = context.packageManager
                    val packages = pm.getInstalledApplications(PackageManager.GET_META_DATA)
                    packages.mapNotNull { appInfo ->
                        val srcPath = appInfo.sourceDir ?: return@mapNotNull null
                        val pkgInfo = runCatching { pm.getPackageInfo(appInfo.packageName, 0) }.getOrNull()
                        val label = appInfo.loadLabel(pm).toString()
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
                    }.sortedBy { it.appName.lowercase() }
                }
            }
            result.onSuccess { list ->
                _uiState.update {
                    it.copy(appsState = if (list.isEmpty()) UiState.Empty else UiState.Success(list))
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(appsState = UiState.Error(ErrorReason.IO_ERROR, err.message))
                }
            }
        }
    }

    fun selectTab(tab: AppFilterTab) {
        _uiState.update { it.copy(selectedTab = tab) }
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
