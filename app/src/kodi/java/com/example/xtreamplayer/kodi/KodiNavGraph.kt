package com.example.xtreamplayer.kodi

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.guide.GuideScreen
import com.example.xtreamplayer.ui.intro.IntroScreen
import com.example.xtreamplayer.ui.player.MiniPlayerOverlay
import com.example.xtreamplayer.ui.player.MiniPlayerState
import com.example.xtreamplayer.ui.player.PlayerScreen
import com.example.xtreamplayer.ui.search.SearchScope
import com.example.xtreamplayer.ui.search.SearchScreen
import com.example.xtreamplayer.ui.settings.SettingsScreen
import java.net.URLDecoder
import java.net.URLEncoder

private object KodiRoutes {
    const val LOGIN = "login"
    const val INTRO = "intro/{username}"
    const val HOME = "home"
    const val LIVE = "live"
    const val GUIDE = "guide"
    const val MOVIES = "movies"
    const val SERIES = "series"
    const val FAVORITES = "favorites"
    const val SEARCH = "search?scope={scope}"
    const val SETTINGS = "settings"
    const val PLAYER = "player/{title}/{url}"
    const val MOVIE_INFO = "movieInfo/{id}/{title}/{categoryId}"
    const val SERIES_INFO = "seriesInfo/{id}/{title}/{categoryId}"

    private fun enc(value: String?) = URLEncoder.encode(value ?: "", "UTF-8")

    fun search(scope: SearchScope = SearchScope.ALL) = "search?scope=${scope.name}"
    fun intro(username: String) = "intro/${enc(username)}"
    fun player(title: String, url: String) = "player/${enc(title)}/${enc(url)}"
    fun movieInfo(id: String, title: String, categoryId: String?) = "movieInfo/${enc(id)}/${enc(title)}/${enc(categoryId)}"
    fun seriesInfo(id: String, title: String, categoryId: String?) = "seriesInfo/${enc(id)}/${enc(title)}/${enc(categoryId)}"
}

private fun NavBackStackEntry.arg(name: String): String =
    URLDecoder.decode(arguments?.getString(name) ?: "", "UTF-8")

private val idTitleCategoryArgs = listOf(
    navArgument("id") { type = NavType.StringType },
    navArgument("title") { type = NavType.StringType },
    navArgument("categoryId") { type = NavType.StringType }
)

/** v2 navigation: Kodi-style windows over the same repository, player and settings as v1. */
@Composable
fun KodiNavGraph(repository: XtreamRepository) {
    val navController = rememberNavController()
    var startDestination by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        startDestination = if (repository.restoreSession() != null) KodiRoutes.HOME else KodiRoutes.LOGIN
    }
    val destination = startDestination ?: return

    val play: (String, String) -> Unit = { title, url -> navController.navigate(KodiRoutes.player(title, url)) }
    val openMovie: (String, String, String?) -> Unit = { id, title, cat -> navController.navigate(KodiRoutes.movieInfo(id, title, cat)) }
    val openSeries: (String, String, String?) -> Unit = { id, title, cat -> navController.navigate(KodiRoutes.seriesInfo(id, title, cat)) }
    val back: () -> Unit = { navController.popBackStack() }

    Box(Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = destination) {
            composable(KodiRoutes.LOGIN) {
                KodiLoginScreen(repository) { username ->
                    navController.navigate(KodiRoutes.intro(username)) {
                        popUpTo(KodiRoutes.LOGIN) { inclusive = true }
                    }
                }
            }
            composable(KodiRoutes.INTRO, arguments = listOf(navArgument("username") { type = NavType.StringType })) { entry ->
                IntroScreen(username = entry.arg("username")) {
                    navController.navigate(KodiRoutes.HOME) {
                        popUpTo(KodiRoutes.INTRO) { inclusive = true }
                    }
                }
            }
            composable(KodiRoutes.HOME) {
                KodiHomeScreen(
                    repository = repository,
                    onOpenSection = { section ->
                        navController.navigate(
                            when (section) {
                                KodiSection.LIVE -> KodiRoutes.LIVE
                                KodiSection.GUIDE -> KodiRoutes.GUIDE
                                KodiSection.MOVIES -> KodiRoutes.MOVIES
                                KodiSection.SERIES -> KodiRoutes.SERIES
                                KodiSection.FAVORITES -> KodiRoutes.FAVORITES
                                KodiSection.SEARCH -> KodiRoutes.search()
                                KodiSection.SETTINGS -> KodiRoutes.SETTINGS
                            }
                        )
                    },
                    onPlay = play,
                    onOpenMovie = openMovie,
                    onOpenSeries = openSeries,
                    onLoggedOut = {
                        navController.navigate(KodiRoutes.LOGIN) {
                            popUpTo(KodiRoutes.HOME) { inclusive = true }
                        }
                    }
                )
            }
            composable(KodiRoutes.LIVE) {
                KodiLiveScreen(repository, onPlay = play, onOpenSearch = { navController.navigate(KodiRoutes.search(SearchScope.LIVE)) }, onBack = back)
            }
            composable(KodiRoutes.MOVIES) {
                KodiMoviesScreen(repository, onOpenMovie = openMovie, onOpenSearch = { navController.navigate(KodiRoutes.search(SearchScope.VOD)) }, onBack = back)
            }
            composable(KodiRoutes.SERIES) {
                KodiSeriesScreen(repository, onOpenSeries = openSeries, onOpenSearch = { navController.navigate(KodiRoutes.search(SearchScope.SERIES)) }, onBack = back)
            }
            composable(KodiRoutes.FAVORITES) {
                KodiFavoritesScreen(repository, onPlay = play, onOpenMovie = openMovie, onOpenSeries = openSeries, onBack = back)
            }
            // Guide, search and settings reuse the shared screens, re-colored by KodiTheme.
            composable(KodiRoutes.GUIDE) {
                Box(Modifier.fillMaxSize().systemBarsPadding()) { GuideScreen(repository, onPlay = play) }
            }
            composable(
                route = KodiRoutes.SEARCH,
                arguments = listOf(navArgument("scope") { type = NavType.StringType; defaultValue = SearchScope.ALL.name })
            ) { entry ->
                val scope = runCatching { SearchScope.valueOf(entry.arguments?.getString("scope") ?: SearchScope.ALL.name) }
                    .getOrDefault(SearchScope.ALL)
                SearchScreen(
                    repository = repository,
                    scope = scope,
                    onPlay = play,
                    onOpenSeries = openSeries,
                    onOpenMovie = openMovie,
                    onBack = back
                )
            }
            composable(KodiRoutes.SETTINGS) { SettingsScreen(repository = repository, onBack = back) }
            composable(KodiRoutes.MOVIE_INFO, arguments = idTitleCategoryArgs) { entry ->
                KodiMovieInfoScreen(
                    repository = repository,
                    movieId = entry.arg("id"),
                    title = entry.arg("title"),
                    categoryId = entry.arg("categoryId").ifBlank { null },
                    onPlay = play,
                    onBack = back
                )
            }
            composable(KodiRoutes.SERIES_INFO, arguments = idTitleCategoryArgs) { entry ->
                KodiSeriesInfoScreen(
                    repository = repository,
                    seriesId = entry.arg("id"),
                    title = entry.arg("title"),
                    categoryId = entry.arg("categoryId").ifBlank { null },
                    onPlay = play,
                    onBack = back
                )
            }
            composable(
                KodiRoutes.PLAYER,
                arguments = listOf(
                    navArgument("title") { type = NavType.StringType },
                    navArgument("url") { type = NavType.StringType }
                )
            ) { entry ->
                PlayerScreen(title = entry.arg("title"), streamUrl = entry.arg("url"), repository = repository, onBack = back)
            }
        }

        MiniPlayerOverlay(
            modifier = Modifier.align(Alignment.BottomEnd),
            onExpand = {
                navController.navigate(KodiRoutes.player(MiniPlayerState.title, MiniPlayerState.url))
                MiniPlayerState.clear()
            }
        )
    }
}
