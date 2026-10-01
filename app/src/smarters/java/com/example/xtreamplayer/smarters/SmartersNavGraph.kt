package com.example.xtreamplayer.smarters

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
import com.example.xtreamplayer.ui.search.SearchScreen
import com.example.xtreamplayer.ui.settings.SettingsScreen
import java.net.URLDecoder
import java.net.URLEncoder

private object SmartersRoutes {
    const val LOGIN = "login"
    const val INTRO = "intro/{username}"
    const val HOME = "home"
    const val LIVE = "live"
    const val MOVIES = "movies"
    const val SERIES = "series"
    const val GUIDE = "guide"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val CONTINUE = "continue"
    const val PLAYER = "player/{title}/{url}"
    const val MOVIE = "movie/{id}/{title}/{categoryId}"
    const val SHOW = "show/{id}/{title}/{categoryId}"

    private fun enc(value: String?) = URLEncoder.encode(value ?: "", "UTF-8")

    fun intro(username: String) = "intro/${enc(username)}"
    fun player(title: String, url: String) = "player/${enc(title)}/${enc(url)}"
    fun movie(id: String, title: String, categoryId: String?) = "movie/${enc(id)}/${enc(title)}/${enc(categoryId)}"
    fun show(id: String, title: String, categoryId: String?) = "show/${enc(id)}/${enc(title)}/${enc(categoryId)}"
}

private fun NavBackStackEntry.arg(name: String): String = URLDecoder.decode(arguments?.getString(name) ?: "", "UTF-8")

private val idTitleCategoryArgs = listOf(
    navArgument("id") { type = NavType.StringType },
    navArgument("title") { type = NavType.StringType },
    navArgument("categoryId") { type = NavType.StringType }
)

/** v3 navigation: Smarters-style screens over the same repository, player and settings as v1/v2. */
@Composable
fun SmartersNavGraph(repository: XtreamRepository) {
    val navController = rememberNavController()
    var startDestination by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        startDestination = if (repository.restoreSession() != null) SmartersRoutes.HOME else SmartersRoutes.LOGIN
    }
    val destination = startDestination ?: return

    val play: (String, String) -> Unit = { title, url -> navController.navigate(SmartersRoutes.player(title, url)) }
    val openMovie: (String, String, String?) -> Unit = { id, title, cat -> navController.navigate(SmartersRoutes.movie(id, title, cat)) }
    val openSeries: (String, String, String?) -> Unit = { id, title, cat -> navController.navigate(SmartersRoutes.show(id, title, cat)) }
    val back: () -> Unit = { navController.popBackStack() }

    Box(Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = destination) {
            composable(SmartersRoutes.LOGIN) {
                SmartersLoginScreen(repository) { username ->
                    navController.navigate(SmartersRoutes.intro(username)) { popUpTo(SmartersRoutes.LOGIN) { inclusive = true } }
                }
            }
            composable(SmartersRoutes.INTRO, arguments = listOf(navArgument("username") { type = NavType.StringType })) { entry ->
                IntroScreen(username = entry.arg("username")) {
                    navController.navigate(SmartersRoutes.HOME) { popUpTo(SmartersRoutes.INTRO) { inclusive = true } }
                }
            }
            composable(SmartersRoutes.HOME) {
                SmartersHomeScreen(
                    repository = repository,
                    onNavigate = { dest ->
                        navController.navigate(
                            when (dest) {
                                SmartersDestination.LIVE -> SmartersRoutes.LIVE
                                SmartersDestination.MOVIES -> SmartersRoutes.MOVIES
                                SmartersDestination.SERIES -> SmartersRoutes.SERIES
                                SmartersDestination.GUIDE -> SmartersRoutes.GUIDE
                                SmartersDestination.SEARCH -> SmartersRoutes.SEARCH
                                SmartersDestination.SETTINGS -> SmartersRoutes.SETTINGS
                                SmartersDestination.CONTINUE -> SmartersRoutes.CONTINUE
                            }
                        )
                    },
                    onLoggedOut = {
                        navController.navigate(SmartersRoutes.LOGIN) { popUpTo(SmartersRoutes.HOME) { inclusive = true } }
                    }
                )
            }
            composable(SmartersRoutes.LIVE) { SmartersLiveScreen(repository, onPlay = play, onBack = back) }
            composable(SmartersRoutes.MOVIES) { SmartersMoviesScreen(repository, onOpenMovie = openMovie, onBack = back) }
            composable(SmartersRoutes.SERIES) { SmartersSeriesScreen(repository, onOpenSeries = openSeries, onBack = back) }
            composable(SmartersRoutes.CONTINUE) { SmartersContinueScreen(repository, onPlay = play, onBack = back) }
            // Guide, search and settings reuse the shared screens, re-colored by SmartersTheme.
            composable(SmartersRoutes.GUIDE) {
                Box(Modifier.fillMaxSize().systemBarsPadding()) { GuideScreen(repository, onPlay = play) }
            }
            composable(SmartersRoutes.SEARCH) {
                SearchScreen(repository = repository, onPlay = play, onOpenSeries = openSeries, onOpenMovie = openMovie, onBack = back)
            }
            composable(SmartersRoutes.SETTINGS) { SettingsScreen(repository = repository, onBack = back) }
            composable(SmartersRoutes.MOVIE, arguments = idTitleCategoryArgs) { entry ->
                SmartersMovieDetailScreen(
                    repository, entry.arg("id"), entry.arg("title"), entry.arg("categoryId").ifBlank { null }, onPlay = play, onBack = back
                )
            }
            composable(SmartersRoutes.SHOW, arguments = idTitleCategoryArgs) { entry ->
                SmartersSeriesDetailScreen(
                    repository, entry.arg("id"), entry.arg("title"), entry.arg("categoryId").ifBlank { null }, onPlay = play, onBack = back
                )
            }
            composable(
                SmartersRoutes.PLAYER,
                arguments = listOf(navArgument("title") { type = NavType.StringType }, navArgument("url") { type = NavType.StringType })
            ) { entry ->
                PlayerScreen(title = entry.arg("title"), streamUrl = entry.arg("url"), repository = repository, onBack = back)
            }
        }

        MiniPlayerOverlay(
            modifier = Modifier.align(Alignment.BottomEnd),
            onExpand = {
                navController.navigate(SmartersRoutes.player(MiniPlayerState.title, MiniPlayerState.url))
                MiniPlayerState.clear()
            }
        )
    }
}
