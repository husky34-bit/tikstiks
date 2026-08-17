package com.tikstick.app.ui.navigation

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Onboarding : Screen("onboarding")
    object Home : Screen("home")
    object PackDetail : Screen("pack_detail/{packId}") {
        fun createRoute(packId: String) = "pack_detail/$packId"
    }
    object StaticEditor : Screen("static_editor/{packId}") {
        fun createRoute(packId: String) = "static_editor/$packId"
    }
    object VideoEditor : Screen("video_editor/{packId}?videoUri={videoUri}") {
        fun createRoute(packId: String, videoUri: String? = null): String {
            return if (videoUri != null) {
                "video_editor/$packId?videoUri=${java.net.URLEncoder.encode(videoUri, "UTF-8")}"
            } else {
                "video_editor/$packId"
            }
        }
    }
    object TikTokImport : Screen("tiktok_import/{packId}") {
        fun createRoute(packId: String) = "tiktok_import/$packId"
    }
    object ConnectTikTok : Screen("connect_tiktok")
    object FavoritesGrid : Screen("favorites_grid")
    object SyncExtraction : Screen("sync_extraction?targetUrl={targetUrl}&mode={mode}") {
        fun createRoute(targetUrl: String? = null, mode: String = "favorites"): String {
            return if (!targetUrl.isNullOrBlank()) {
                "sync_extraction?targetUrl=${java.net.URLEncoder.encode(targetUrl, "UTF-8")}&mode=$mode"
            } else {
                "sync_extraction?mode=$mode"
            }
        }
    }
    object Results : Screen("sync_results")
}
