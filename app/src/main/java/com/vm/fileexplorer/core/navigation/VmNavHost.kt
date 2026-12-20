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
                        navController.navigate(VmRoutes.viewerRoute(item.path))
                    }
                },
                onOpenAnalyzer = { navController.navigate(VmRoutes.ANALYZER) },
                onOpenDuplicates = { navController.navigate(VmRoutes.DUPLICATES) },
                onOpenApps = { navController.navigate(VmRoutes.APPS_MANAGER) },
                onOpenWifiShare = { navController.navigate(VmRoutes.WIFI_SHARE) },
                onOpenFtpClient = { navController.navigate(VmRoutes.FTP_CLIENT) },
                onOpenAppearance = { navController.navigate(VmRoutes.APPEARANCE) },
                onOpenUserGuide = { navController.navigate(VmRoutes.USER_GUIDE) },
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
                onBack = { navController.popBackStack() }
            )
        }
        composable(VmRoutes.ANALYZER) {
            val viewModel: AnalyzerViewModel = viewModel(
                factory = AnalyzerViewModel.factory(container.fileRepository)
            )
            AnalyzerScreen(
                viewModel = viewModel,
                onOpenFile = { item ->
                    navController.navigate(VmRoutes.viewerRoute(item.path))
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(VmRoutes.DUPLICATES) {
            val viewModel: DuplicatesViewModel = viewModel(
                factory = DuplicatesViewModel.factory(container.fileRepository)
            )
            DuplicatesScreen(
                viewModel = viewModel,
                onOpenFile = { item ->
                    navController.navigate(VmRoutes.viewerRoute(item.path))
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(VmRoutes.APPS_MANAGER) {
            val context = LocalContext.current
            val viewModel: AppsManagerViewModel = viewModel(
                factory = AppsManagerViewModel.factory(context, container.fileRepository)
            )
            AppsManagerScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(VmRoutes.WIFI_SHARE) {
            WifiShareScreen(
                rootPath = container.fileRepository.getPrimaryRootPath(),
                onBack = { navController.popBackStack() }
            )
        }
        composable(VmRoutes.FTP_CLIENT) {
            FtpClientScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(VmRoutes.APPEARANCE) {
            val viewModel: AppearanceViewModel = viewModel(
                factory = AppearanceViewModel.factory(container.preferencesRepository)
            )
            AppearanceScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(VmRoutes.USER_GUIDE) {
            UserGuideScreen(
                onBack = { navController.popBackStack() }
            )
        }
        if (BuildConfig.DEBUG) {
            composable(VmRoutes.COMPONENT_GALLERY) {
                ComponentGalleryScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
