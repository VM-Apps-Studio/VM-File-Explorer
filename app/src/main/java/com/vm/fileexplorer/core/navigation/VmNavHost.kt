package com.vm.fileexplorer.core.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import com.vm.fileexplorer.feature.viewer.ViewerScreen

@Composable
fun VmNavHost(
    container: AppContainer,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = VmRoutes.EXPLORER,
        modifier = modifier
    ) {
        composable(VmRoutes.EXPLORER) {
            val viewModel: ExplorerViewModel = viewModel(
                factory = ExplorerViewModel.factory(
                    fileRepository = container.fileRepository,
                    permissionHelper = container.storagePermissionHelper
                )
            )
            ExplorerScreen(
                viewModel = viewModel,
                permissionHelper = container.storagePermissionHelper,
                onOpenFile = { item ->
                    navController.navigate(VmRoutes.viewerRoute(item.path))
                },
                onOpenAnalyzer = { navController.navigate(VmRoutes.ANALYZER) },
                onOpenAppearance = { navController.navigate(VmRoutes.APPEARANCE) },
                onOpenGallery = if (BuildConfig.DEBUG) {
                    { navController.navigate(VmRoutes.COMPONENT_GALLERY) }
                } else {
                    null
                }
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
        composable(VmRoutes.APPEARANCE) {
            val viewModel: AppearanceViewModel = viewModel(
                factory = AppearanceViewModel.factory(container.preferencesRepository)
            )
            AppearanceScreen(
                viewModel = viewModel,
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
