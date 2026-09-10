package com.example.xtreamplayer.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.home.HomeScreen
import com.example.xtreamplayer.ui.login.LoginScreen
import com.example.xtreamplayer.ui.player.PlayerScreen
import com.example.xtreamplayer.ui.search.SearchScreen
import com.example.xtreamplayer.ui.series.SeriesQuickViewScreen
import com.example.xtreamplayer.ui.settings.SettingsScreen
import java.net.URLDecoder
import java.net.URLEncoder

private object Routes {
    const val LOGIN = "login"
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val SEARCH = "search"
    const val PLAYER = "player/{title}/{url}"
    const val SERIES_QUICK_VIEW = "seriesQuickView/{seriesId}/{title}/{categoryId}"

    fun player(title: String, url: String): String {
        val encodedTitle = URLEncoder.encode(title, "UTF-8")
        val encodedUrl = URLEncoder.encode(url, "UTF-8")
        return "player/$encodedTitle/$encodedUrl"
    }

    fun seriesQuickView(seriesId: String, title: String, categoryId: String?): String {
        val encodedId = URLEncoder.encode(seriesId, "UTF-8")
        val encodedTitle = URLEncoder.encode(title, "UTF-8")
        val encodedCategoryId = URLEncoder.encode(categoryId ?: "", "UTF-8")
        return "seriesQuickView/$encodedId/$encodedTitle/$encodedCategoryId"
    }
}

@Composable
fun XtreamNavGraph(repository: XtreamRepository) {
    val navController = rememberNavController()
    var startDestination by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val session = repository.restoreSession()
        startDestination = if (session != null) Routes.HOME else Routes.LOGIN
    }

    val destination = startDestination ?: return

    NavHost(navController = navController, startDestination = destination) {
        composable(Routes.LOGIN) {
            LoginScreen(
                repository = repository,
                onLoginSuccess = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.HOME) {
            HomeScreen(
                repository = repository,
                onPlay = { title, url -> navController.navigate(Routes.player(title, url)) },
                onOpenSeries = { seriesId, title, categoryId -> navController.navigate(Routes.seriesQuickView(seriesId, title, categoryId)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onLoggedOut = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                repository = repository,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.SEARCH) {
            SearchScreen(
                repository = repository,
                onPlay = { title, url -> navController.navigate(Routes.player(title, url)) },
                onOpenSeries = { seriesId, title, categoryId -> navController.navigate(Routes.seriesQuickView(seriesId, title, categoryId)) },
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = Routes.SERIES_QUICK_VIEW,
            arguments = listOf(
                navArgument("seriesId") { type = NavType.StringType },
                navArgument("title") { type = NavType.StringType },
                navArgument("categoryId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val seriesId = URLDecoder.decode(backStackEntry.arguments?.getString("seriesId") ?: "", "UTF-8")
            val title = URLDecoder.decode(backStackEntry.arguments?.getString("title") ?: "", "UTF-8")
            val categoryId = URLDecoder.decode(backStackEntry.arguments?.getString("categoryId") ?: "", "UTF-8").ifBlank { null }
            SeriesQuickViewScreen(
                repository = repository,
                seriesId = seriesId,
                title = title,
                categoryId = categoryId,
                onPlay = { episodeTitle, url -> navController.navigate(Routes.player(episodeTitle, url)) },
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = Routes.PLAYER,
            arguments = listOf(
                navArgument("title") { type = NavType.StringType },
                navArgument("url") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val title = URLDecoder.decode(backStackEntry.arguments?.getString("title") ?: "", "UTF-8")
            val url = URLDecoder.decode(backStackEntry.arguments?.getString("url") ?: "", "UTF-8")
            PlayerScreen(
                title = title,
                streamUrl = url,
                repository = repository,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
