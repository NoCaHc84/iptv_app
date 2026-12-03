package com.example.xtreamplayer.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.PinGraceState
import com.example.xtreamplayer.ui.dashboard.DashboardScreen
import com.example.xtreamplayer.ui.favorites.FavoritesScreen
import com.example.xtreamplayer.ui.guide.GuideScreen
import com.example.xtreamplayer.ui.live.LiveScreen
import com.example.xtreamplayer.ui.player.MiniPlayerState
import com.example.xtreamplayer.ui.search.SearchScope
import com.example.xtreamplayer.ui.series.SeriesScreen
import com.example.xtreamplayer.ui.vod.VodScreen
import kotlinx.coroutines.launch

private enum class HomeTab(val label: String) {
    HOME("Inicio"),
    FAVORITES("Favoritos"),
    LIVE("En vivo"),
    GUIDE("Guía"),
    MOVIES("Películas"),
    SERIES("Series")
}

private fun HomeTab.icon() = when (this) {
    HomeTab.HOME -> Icons.Filled.Home
    HomeTab.FAVORITES -> Icons.Filled.Star
    HomeTab.LIVE -> Icons.Filled.Tv
    HomeTab.GUIDE -> Icons.Filled.CalendarViewWeek
    HomeTab.MOVIES -> Icons.Filled.Movie
    HomeTab.SERIES -> Icons.Filled.VideoLibrary
}

/**
 * A single persistent left icon rail drives navigation on both phone and
 * TV — no separate bottom tab bar for phone. Each section (Live/Movies/
 * Series) shows its own category picker as a flyout over the content
 * rather than a full extra screen, so the whole shell reads as one
 * continuous space instead of a stack of distinct screens.
 */
@Composable
fun HomeScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit,
    onOpenSeries: (seriesId: String, title: String, categoryId: String?) -> Unit,
    onOpenMovie: (movieId: String, title: String, categoryId: String?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: (SearchScope) -> Unit,
    onLoggedOut: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    val doLogout: () -> Unit = {
        scope.launch {
            repository.logout()
            PinGraceState.clear()
            MiniPlayerState.clear()
            onLoggedOut()
        }
    }

    Row(Modifier.fillMaxSize()) {
        TvNavRail(
            items = HomeTab.entries.map { TvNavItem(it.label, it.icon()) },
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            footer = {
                IconButton(onClick = { onOpenSearch(SearchScope.ALL) }) {
                    Icon(Icons.Filled.Search, contentDescription = "Buscar")
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Filled.Settings, contentDescription = "Ajustes")
                }
                IconButton(onClick = doLogout) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Cerrar sesión")
                }
            }
        )
        Box(Modifier.weight(1f).fillMaxHeight()) {
            HomeTabContent(HomeTab.entries[selectedTab], repository, onPlay, onOpenSeries, onOpenMovie, onOpenSearch)
        }
    }
}

@Composable
private fun HomeTabContent(
    tab: HomeTab,
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit,
    onOpenSeries: (seriesId: String, title: String, categoryId: String?) -> Unit,
    onOpenMovie: (movieId: String, title: String, categoryId: String?) -> Unit,
    onOpenSearch: (SearchScope) -> Unit
) {
    when (tab) {
        HomeTab.HOME -> DashboardScreen(repository, onPlay, onOpenSeries, onOpenMovie)
        HomeTab.FAVORITES -> FavoritesScreen(repository, onPlay, onOpenSeries, onOpenMovie)
        HomeTab.LIVE -> LiveScreen(repository, onPlay, onOpenSearch = { onOpenSearch(SearchScope.LIVE) })
        HomeTab.GUIDE -> GuideScreen(repository, onPlay)
        HomeTab.MOVIES -> VodScreen(repository, onPlay, onOpenSearch = { onOpenSearch(SearchScope.VOD) })
        HomeTab.SERIES -> SeriesScreen(repository, onPlay, onOpenSearch = { onOpenSearch(SearchScope.SERIES) })
    }
}
