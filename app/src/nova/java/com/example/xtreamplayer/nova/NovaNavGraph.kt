package com.example.xtreamplayer.nova

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.intro.IntroScreen
import com.example.xtreamplayer.ui.login.LoginScreen
import com.example.xtreamplayer.ui.player.MiniPlayerOverlay
import com.example.xtreamplayer.ui.player.MiniPlayerState
import com.example.xtreamplayer.ui.player.PlayerScreen
import com.example.xtreamplayer.ui.search.SearchScope
import com.example.xtreamplayer.ui.search.SearchScreen
import com.example.xtreamplayer.ui.series.SeriesQuickViewScreen
import com.example.xtreamplayer.ui.settings.SettingsScreen
import com.example.xtreamplayer.ui.vod.VodQuickViewScreen
import java.net.URLDecoder
import java.net.URLEncoder

private object NovaRoutes {
    const val LOGIN = "login"
    const val INTRO = "intro/{username}"
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val SEARCH = "search?scope={scope}"
    const val PLAYER = "player/{title}/{url}"
    const val SERIES_QUICK_VIEW = "seriesQuickView/{seriesId}/{title}/{categoryId}"
    const val VOD_QUICK_VIEW = "vodQuickView/{movieId}/{title}/{categoryId}"

    fun search(scope: SearchScope = SearchScope.ALL): String = "search?scope=${scope.name}"

    fun intro(username: String): String = "intro/${URLEncoder.encode(username, "UTF-8")}"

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

    fun vodQuickView(movieId: String, title: String, categoryId: String?): String {
        val encodedId = URLEncoder.encode(movieId, "UTF-8")
        val encodedTitle = URLEncoder.encode(title, "UTF-8")
        val encodedCategoryId = URLEncoder.encode(categoryId ?: "", "UTF-8")
        return "vodQuickView/$encodedId/$encodedTitle/$encodedCategoryId"
    }
}

/** v4 navigation: same routes/screens as v1, just fronted by [NovaHomeScreen] for HOME. */
@Composable
fun NovaNavGraph(repository: XtreamRepository) {
    val navController = rememberNavController()
    var startDestination by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val session = repository.restoreSession()
        startDestination = if (session != null) NovaRoutes.HOME else NovaRoutes.LOGIN
    }

    val destination = startDestination ?: return

    Box(Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = destination) {
            composable(NovaRoutes.LOGIN) {
                LoginScreen(
                    repository = repository,
                    onLoginSuccess = { username ->
                        navController.navigate(NovaRoutes.intro(username)) {
                            popUpTo(NovaRoutes.LOGIN) { inclusive = true }
                        }
                    }
                )
            }
            composable(
                route = NovaRoutes.INTRO,
                arguments = listOf(navArgument("username") { type = NavType.StringType })
            ) { backStackEntry ->
                val username = URLDecoder.decode(backStackEntry.arguments?.getString("username") ?: "", "UTF-8")
                IntroScreen(
                    username = username,
                    onFinished = {
                        navController.navigate(NovaRoutes.HOME) {
                            popUpTo(NovaRoutes.INTRO) { inclusive = true }
                        }
                    }
                )
            }
            composable(NovaRoutes.HOME) {
                NovaHomeScreen(
                    repository = repository,
                    onPlay = { title, url -> navController.navigate(NovaRoutes.player(title, url)) },
                    onOpenSeries = { seriesId, title, categoryId -> navController.navigate(NovaRoutes.seriesQuickView(seriesId, title, categoryId)) },
                    onOpenMovie = { movieId, title, categoryId -> navController.navigate(NovaRoutes.vodQuickView(movieId, title, categoryId)) },
                    onOpenSettings = { navController.navigate(NovaRoutes.SETTINGS) },
                    onOpenSearch = { scope -> navController.navigate(NovaRoutes.search(scope)) },
                    onLoggedOut = {
                        navController.navigate(NovaRoutes.LOGIN) {
                            popUpTo(NovaRoutes.HOME) { inclusive = true }
                        }
                    }
                )
            }
            composable(NovaRoutes.SETTINGS) {
                SettingsScreen(repository = repository, onBack = { navController.popBackStack() })
            }
            composable(
                route = NovaRoutes.SEARCH,
                arguments = listOf(navArgument("scope") { type = NavType.StringType; defaultValue = SearchScope.ALL.name })
            ) { backStackEntry ->
                val scope = runCatching {
                    SearchScope.valueOf(backStackEntry.arguments?.getString("scope") ?: SearchScope.ALL.name)
                }.getOrDefault(SearchScope.ALL)
                SearchScreen(
                    repository = repository,
                    scope = scope,
                    onPlay = { title, url -> navController.navigate(NovaRoutes.player(title, url)) },
                    onOpenSeries = { seriesId, title, categoryId -> navController.navigate(NovaRoutes.seriesQuickView(seriesId, title, categoryId)) },
                    onOpenMovie = { movieId, title, categoryId -> navController.navigate(NovaRoutes.vodQuickView(movieId, title, categoryId)) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = NovaRoutes.SERIES_QUICK_VIEW,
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
                    onPlay = { episodeTitle, url -> navController.navigate(NovaRoutes.player(episodeTitle, url)) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = NovaRoutes.VOD_QUICK_VIEW,
                arguments = listOf(
                    navArgument("movieId") { type = NavType.StringType },
                    navArgument("title") { type = NavType.StringType },
                    navArgument("categoryId") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val movieId = URLDecoder.decode(backStackEntry.arguments?.getString("movieId") ?: "", "UTF-8")
                val title = URLDecoder.decode(backStackEntry.arguments?.getString("title") ?: "", "UTF-8")
                val categoryId = URLDecoder.decode(backStackEntry.arguments?.getString("categoryId") ?: "", "UTF-8").ifBlank { null }
                VodQuickViewScreen(
                    repository = repository,
                    movieId = movieId,
                    title = title,
                    categoryId = categoryId,
                    onPlay = { movieTitle, url -> navController.navigate(NovaRoutes.player(movieTitle, url)) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = NovaRoutes.PLAYER,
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

        MiniPlayerOverlay(
            modifier = Modifier.align(Alignment.BottomEnd),
            onExpand = {
                navController.navigate(NovaRoutes.player(MiniPlayerState.title, MiniPlayerState.url))
                MiniPlayerState.clear()
            }
        )
    }
}
