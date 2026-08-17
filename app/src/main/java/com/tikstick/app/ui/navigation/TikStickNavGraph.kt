package com.tikstick.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.tikstick.app.ui.editor.image.StaticEditorScreen
import com.tikstick.app.ui.editor.video.VideoEditorScreen
import com.tikstick.app.ui.favorites.ConnectTikTokScreen
import com.tikstick.app.ui.favorites.FavoritesGridScreen
import com.tikstick.app.ui.home.HomeScreen
import com.tikstick.app.ui.onboarding.OnboardingScreen
import com.tikstick.app.ui.packdetail.PackDetailScreen
import com.tikstick.app.ui.splash.SplashScreen
import com.tikstick.app.ui.tiktok.TikTokImportScreen
import java.net.URLDecoder

@Composable
fun TikStickNavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    startDestination: String = Screen.Splash.route
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(
                onNavigateToHome = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                },
                onNavigateToOnboarding = {
                    navController.navigate(Screen.Onboarding.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                onFinishOnboarding = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Home.route) {
            HomeScreen(
                onNavigateToPack = { packId ->
                    navController.navigate(Screen.PackDetail.createRoute(packId))
                },
                onNavigateToTikTok = {
                    navController.navigate(Screen.SyncExtraction.createRoute(null, "favorites"))
                },
                onNavigateToSync = { url, mode ->
                    navController.navigate(Screen.SyncExtraction.createRoute(url, mode))
                }
            )
        }

        composable(
            route = Screen.PackDetail.route,
            arguments = listOf(navArgument("packId") { type = NavType.StringType })
        ) { backStackEntry ->
            val packId = backStackEntry.arguments?.getString("packId") ?: return@composable
            PackDetailScreen(
                packId = packId,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToStaticEditor = { id ->
                    navController.navigate(Screen.StaticEditor.createRoute(id))
                },
                onNavigateToVideoEditor = { id ->
                    navController.navigate(Screen.VideoEditor.createRoute(id))
                },
                onNavigateToTikTokImport = { id ->
                    navController.navigate(Screen.TikTokImport.createRoute(id))
                }
            )
        }

        composable(
            route = Screen.StaticEditor.route,
            arguments = listOf(navArgument("packId") { type = NavType.StringType })
        ) { backStackEntry ->
            val packId = backStackEntry.arguments?.getString("packId") ?: return@composable
            StaticEditorScreen(
                packId = packId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.VideoEditor.route,
            arguments = listOf(
                navArgument("packId") { type = NavType.StringType },
                navArgument("videoUri") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val packId = backStackEntry.arguments?.getString("packId") ?: return@composable
            val rawVideoUri = backStackEntry.arguments?.getString("videoUri")
            val decodedVideoUri = rawVideoUri?.let {
                try { URLDecoder.decode(it, "UTF-8") } catch (e: Exception) { it }
            }
            VideoEditorScreen(
                packId = packId,
                initialVideoUri = decodedVideoUri,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.TikTokImport.route,
            arguments = listOf(navArgument("packId") { type = NavType.StringType })
        ) { backStackEntry ->
            val packId = backStackEntry.arguments?.getString("packId") ?: return@composable
            TikTokImportScreen(
                packId = packId,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToVideoEditor = { id, videoUri ->
                    navController.navigate(Screen.VideoEditor.createRoute(id, videoUri))
                }
            )
        }

        // ── TikTok Favorites Flow ─────────────────────────────────────────────

        composable(Screen.ConnectTikTok.route) {
            ConnectTikTokScreen(
                onNavigateBack = { navController.popBackStack() },
                onSessionEstablished = {
                    navController.navigate(Screen.FavoritesGrid.route) {
                        popUpTo(Screen.ConnectTikTok.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.FavoritesGrid.route) {
            FavoritesGridScreen(
                onNavigateBack = { navController.popBackStack() },
                onLogout = {
                    navController.navigate(Screen.ConnectTikTok.route) {
                        popUpTo(Screen.FavoritesGrid.route) { inclusive = true }
                    }
                }
            )
        }

        // ── Hidden Auto-Sync & Dual-Layer Extraction ─────────────────────────

        composable(
            route = Screen.SyncExtraction.route,
            arguments = listOf(
                navArgument("targetUrl") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("mode") {
                    type = NavType.StringType
                    defaultValue = "favorites"
                }
            )
        ) { backStackEntry ->
            val rawTargetUrl = backStackEntry.arguments?.getString("targetUrl")
            val decodedTargetUrl = rawTargetUrl?.let {
                try { URLDecoder.decode(it, "UTF-8") } catch (e: Exception) { it }
            }
            val mode = backStackEntry.arguments?.getString("mode") ?: "favorites"

            com.tikstick.app.ui.tiktok.SyncExtractionScreen(
                targetUrl = decodedTargetUrl,
                mode = mode,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToResults = {
                    navController.navigate(Screen.Results.route)
                }
            )
        }

        composable(Screen.Results.route) {
            com.tikstick.app.ui.tiktok.ResultsScreen(
                onNavigateBack = { navController.popBackStack() },
                onFinishExport = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Home.route) { inclusive = true }
                    }
                }
            )
        }
    }
}
