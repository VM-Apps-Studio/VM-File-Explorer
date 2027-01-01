package com.vm.fileexplorer.core.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vm.fileexplorer.BuildConfig
import com.vm.fileexplorer.core.di.AppContainer
import com.vm.fileexplorer.feature.analyzer.AnalyzerScreen
import com.vm.fileexplorer.feature.analyzer.AnalyzerViewModel
import com.vm.fileexplorer.feature.explorer.ExplorerScreen
import com.vm.fileexplorer.feature.explorer.ExplorerViewModel
import com.vm.fileexplorer.feature.gallery.ComponentGalleryScreen
import com.vm.fileexplorer.feature.settings.AppearanceScreen
import com.vm.fileexplorer.feature.settings.AppearanceViewModel
import com.vm.fileexplorer.feature.settings.UserGuideScreen
import com.vm.fileexplorer.feature.tools.AppsManagerScreen
import com.vm.fileexplorer.feature.tools.AppsManagerViewModel
import com.vm.fileexplorer.feature.tools.DuplicatesScreen
import com.vm.fileexplorer.feature.tools.DuplicatesViewModel
import com.vm.fileexplorer.feature.tools.FtpClientScreen
import com.vm.fileexplorer.feature.tools.WifiShareScreen
import com.vm.fileexplorer.feature.viewer.ViewerScreen
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

@Composable
fun VmNavHost(
    container: AppContainer,
    modifier: Modifier = Modifier,
    isPickerMode: Boolean = false,
    onPickFiles: ((List<String>) -> Unit)? = null,
    navController: NavHostController = rememberNavController()
) {
    // Prevent popping EXPLORER startDestination (which leaves NavHost blank) and double-pushing screens.
    fun safePopBack() {
        if (navController.previousBackStackEntry != null) {
            navController.popBackStack()
        }
    }

    fun safeNavigate(route: String) {
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = VmRoutes.EXPLORER,
        modifier = modifier,
        enterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(200)) { it / 16 } },
        exitTransition = { fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { -it / 24 } },
        popEnterTransition = { fadeIn(tween(160)) + slideInHorizontally(tween(180)) { -it / 20 } },
        popExitTransition = { fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { it / 16 } }
    ) {
        composable(VmRoutes.EXPLORER) {
            val context = LocalContext.current
            val viewModel: ExplorerViewModel = viewModel(
                factory = ExplorerViewModel.factory(
                    fileRepository = container.fileRepository,
                    permissionHelper = container.storagePermissionHelper,
                    preferencesRepository = container.preferencesRepository,
                    appContext = context.applicationContext
                )
            )
            ExplorerScreen(
                viewModel = viewModel,
                permissionHelper = container.storagePermissionHelper,
                isPickerMode = isPickerMode,
                onPickFiles = onPickFiles,
                onOpenFile = { item ->
                    if (isPickerMode && !item.isDirectory) {
                        onPickFiles?.invoke(listOf(item.path))
                    } else {
                        safeNavigate(VmRoutes.viewerRoute(item.path))
                    }
                },
                onOpenAnalyzer = { safeNavigate(VmRoutes.ANALYZER) },
                onOpenDuplicates = { safeNavigate(VmRoutes.DUPLICATES) },
                onOpenApps = { safeNavigate(VmRoutes.APPS_MANAGER) },
                onOpenWifiShare = { safeNavigate(VmRoutes.WIFI_SHARE) },
                onOpenFtpClient = { safeNavigate(VmRoutes.FTP_CLIENT) },
                onOpenAppearance = { safeNavigate(VmRoutes.APPEARANCE) },
                onOpenUserGuide = { safeNavigate(VmRoutes.USER_GUIDE) },
                onOpenGallery = null
            )
        }
        composable(
            route = VmRoutes.VIEWER,
            arguments = listOf(navArgument(VmRoutes.VIEWER_ARG_PATH) { type = NavType.StringType })
        ) { backStackEntry ->
            val encodedPath = backStackEntry.arguments?.getString(VmRoutes.VIEWER_ARG_PATH).orEmpty()
            val filePath = Uri.decode(encodedPath)
            ViewerScreen(
                filePath = filePath,
                onBack = { safePopBack() }
            )
        }
        composable(VmRoutes.ANALYZER) {
            val viewModel: AnalyzerViewModel = viewModel(
                factory = AnalyzerViewModel.factory(container.fileRepository)
            )
            AnalyzerScreen(
                viewModel = viewModel,
                onOpenFile = { item ->
                    safeNavigate(VmRoutes.viewerRoute(item.path))
                },
                onBack = { safePopBack() }
            )
        }
        composable(VmRoutes.DUPLICATES) {
            val viewModel: DuplicatesViewModel = viewModel(
                factory = DuplicatesViewModel.factory(container.fileRepository)
            )
            DuplicatesScreen(
                viewModel = viewModel,
                onOpenFile = { item ->
                    safeNavigate(VmRoutes.viewerRoute(item.path))
                },
                onBack = { safePopBack() }
            )
        }
        composable(VmRoutes.APPS_MANAGER) {
            val context = LocalContext.current
            val viewModel: AppsManagerViewModel = viewModel(
                factory = AppsManagerViewModel.factory(context, container.fileRepository)
            )
            AppsManagerScreen(
                viewModel = viewModel,
                onBack = { safePopBack() }
            )
        }
        composable(VmRoutes.WIFI_SHARE) {
            WifiShareScreen(
                rootPath = container.fileRepository.getPrimaryRootPath(),
                onBack = { safePopBack() }
            )
        }
        composable(VmRoutes.FTP_CLIENT) {
            FtpClientScreen(
                onBack = { safePopBack() }
            )
        }
        composable(VmRoutes.APPEARANCE) {
            val viewModel: AppearanceViewModel = viewModel(
                factory = AppearanceViewModel.factory(container.preferencesRepository)
            )
            AppearanceScreen(
                viewModel = viewModel,
                onBack = { safePopBack() }
            )
        }
        composable(VmRoutes.USER_GUIDE) {
            UserGuideScreen(
                onBack = { safePopBack() }
            )
        }
        if (BuildConfig.DEBUG) {
            composable(VmRoutes.COMPONENT_GALLERY) {
                ComponentGalleryScreen(
                    onBack = { safePopBack() }
                )
            }
        }
    }
}
