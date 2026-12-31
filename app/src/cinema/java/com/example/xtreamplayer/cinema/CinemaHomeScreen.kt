package com.example.xtreamplayer.cinema

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.PinGraceState
import com.example.xtreamplayer.ui.dashboard.DashboardScreen
import com.example.xtreamplayer.ui.favorites.FavoritesScreen
import com.example.xtreamplayer.ui.live.LiveScreen
import com.example.xtreamplayer.ui.player.MiniPlayerState
import com.example.xtreamplayer.ui.search.SearchScope
import com.example.xtreamplayer.ui.series.SeriesScreen
import com.example.xtreamplayer.ui.vod.VodScreen
import kotlinx.coroutines.launch

/** Reachable only from the top bar's star icon — not one of the top tabs. */
private const val CINEMA_FAVORITES = "favorites"

/**
 * v5 shell: [CinemaTopBar] across the top, whichever section is active
 * filling the rest. Unlike v4, "Inicio" is a real tab here and shows the
 * shared [DashboardScreen] (continue watching/favorites/recent rows) —
 * this skin's whole visual pitch is that row-of-posters home screen, so
 * it gets its own tab instead of being skipped in favor of Live TV.
 */
@Composable
fun CinemaHomeScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit,
    onOpenSeries: (seriesId: String, title: String, categoryId: String?) -> Unit,
    onOpenMovie: (movieId: String, title: String, categoryId: String?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: (SearchScope) -> Unit,
    onLoggedOut: () -> Unit
) {
    var selection by remember { mutableStateOf(CinemaTab.HOME.name) }
    val scope = rememberCoroutineScope()

    val doLogout: () -> Unit = {
        scope.launch {
            repository.logout()
            PinGraceState.clear()
            MiniPlayerState.clear()
            onLoggedOut()
        }
    }

    Column(Modifier.fillMaxSize().background(CinemaColors.BgDeep)) {
        val selectedTab = CinemaTab.entries.firstOrNull { it.name == selection }
        CinemaTopBar(
            selectedTab = selectedTab ?: CinemaTab.HOME,
            onSelectTab = { selection = it.name },
            favoritesSelected = selection == CINEMA_FAVORITES,
            onFavorites = { selection = CINEMA_FAVORITES },
            onSearch = { onOpenSearch(SearchScope.ALL) },
            onSettings = onOpenSettings,
            onLogout = doLogout
        )
        Box(Modifier.weight(1f).fillMaxSize()) {
            when {
                selection == CINEMA_FAVORITES -> FavoritesScreen(repository, onPlay, onOpenSeries, onOpenMovie)
                selectedTab == CinemaTab.MOVIES -> VodScreen(repository, onPlay, onOpenSearch = { onOpenSearch(SearchScope.VOD) })
                selectedTab == CinemaTab.SERIES -> SeriesScreen(repository, onPlay, onOpenSearch = { onOpenSearch(SearchScope.SERIES) })
                selectedTab == CinemaTab.LIVE -> LiveScreen(repository, onPlay, onOpenSearch = { onOpenSearch(SearchScope.LIVE) })
                else -> DashboardScreen(repository, onPlay, onOpenSeries, onOpenMovie)
            }
        }
    }
}
