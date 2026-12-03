package com.example.xtreamplayer.nova

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.xtreamplayer.BuildConfig
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.PinGraceState
import com.example.xtreamplayer.ui.favorites.FavoritesScreen
import com.example.xtreamplayer.ui.live.LiveScreen
import com.example.xtreamplayer.ui.player.MiniPlayerState
import com.example.xtreamplayer.ui.search.SearchScope
import com.example.xtreamplayer.ui.series.SeriesScreen
import com.example.xtreamplayer.ui.vod.VodScreen
import kotlinx.coroutines.launch

/** Reachable only from the utility rail's star icon — not one of the top tabs. */
private const val NOVA_FAVORITES = "favorites"

/**
 * v4 shell: [NovaTopBar] (clock/logo/Live TV-Movies-Series switcher/plan
 * badge) across the top, [NovaUtilityRail] down the left, and whichever
 * section is active filling the rest — each section reuses its existing
 * screen (category folders, search, preview, favorites star) unchanged, so
 * this skin only adds new chrome around proven code, not new browsing logic.
 */
@Composable
fun NovaHomeScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit,
    onOpenSeries: (seriesId: String, title: String, categoryId: String?) -> Unit,
    onOpenMovie: (movieId: String, title: String, categoryId: String?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: (SearchScope) -> Unit,
    onLoggedOut: () -> Unit
) {
    var selection by remember { mutableStateOf<String>(NovaTab.LIVE.name) }
    val scope = rememberCoroutineScope()

    val doLogout: () -> Unit = {
        scope.launch {
            repository.logout()
            PinGraceState.clear()
            MiniPlayerState.clear()
            onLoggedOut()
        }
    }

    Column(Modifier.fillMaxSize().background(NovaColors.BgDeep)) {
        val selectedTab = NovaTab.entries.firstOrNull { it.name == selection }
        NovaTopBar(
            selectedTab = selectedTab ?: NovaTab.LIVE,
            onSelectTab = { selection = it.name },
            isDemo = BuildConfig.IS_DEMO_BUILD
        )
        Row(Modifier.fillMaxSize()) {
            NovaUtilityRail(
                favoritesSelected = selection == NOVA_FAVORITES,
                onFavorites = { selection = NOVA_FAVORITES },
                onSearch = { onOpenSearch(SearchScope.ALL) },
                onSettings = onOpenSettings,
                onLogout = doLogout
            )
            Box(Modifier.weight(1f).fillMaxHeight()) {
                when {
                    selection == NOVA_FAVORITES -> FavoritesScreen(repository, onPlay, onOpenSeries, onOpenMovie)
                    selectedTab == NovaTab.MOVIES -> VodScreen(repository, onPlay, onOpenSearch = { onOpenSearch(SearchScope.VOD) })
                    selectedTab == NovaTab.SERIES -> SeriesScreen(repository, onPlay, onOpenSearch = { onOpenSearch(SearchScope.SERIES) })
                    else -> LiveScreen(repository, onPlay, onOpenSearch = { onOpenSearch(SearchScope.LIVE) })
                }
            }
        }
    }
}
