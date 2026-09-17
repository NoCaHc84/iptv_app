@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.xtreamplayer.ui.favorites

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xtreamplayer.R
import com.example.xtreamplayer.data.local.FavoriteType
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.FavoriteCard
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.dashboard.DashboardViewModel
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState

/**
 * All favorites (live/VOD/series) together in one screen, independent of the
 * per-section "Favoritos" folder shown inside Live/Movies/Series — reuses
 * [DashboardViewModel] since it already owns the favorites flow and the
 * playback/icon URL helpers, and both stay in sync through the same
 * underlying DataStore-backed flow.
 */
@Composable
fun FavoritesScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit,
    onOpenSeries: (seriesId: String, title: String, categoryId: String?) -> Unit,
    onOpenMovie: (movieId: String, title: String, categoryId: String?) -> Unit
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    val settingsRepository = rememberSettingsRepository()
    val viewModel: DashboardViewModel = viewModel(
        factory = ViewModelFactory { DashboardViewModel(repository, settingsRepository) }
    )
    val favorites by viewModel.favorites.collectAsState()
    val gatedPlay = rememberGatedPlay(onPlay)

    val liveLabel = stringResource(R.string.nav_live)
    val moviesLabel = stringResource(R.string.nav_movies)
    val seriesLabel = stringResource(R.string.nav_series)
    val sections = remember(favorites, liveLabel, moviesLabel, seriesLabel) {
        listOf(
            liveLabel to favorites.filter { it.type == FavoriteType.LIVE },
            moviesLabel to favorites.filter { it.type == FavoriteType.VOD },
            seriesLabel to favorites.filter { it.type == FavoriteType.SERIES }
        ).filter { it.second.isNotEmpty() }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_favorites)) }) }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (favorites.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.favorites_empty),
                        modifier = Modifier.padding(32.dp),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 120.dp),
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    sections.forEach { (label, favoritesInSection) ->
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            FavoritesSectionHeader(label)
                        }
                        items(favoritesInSection, key = { "${it.type}:${it.id}" }) { favorite ->
                            FavoriteCard(
                                favorite = favorite,
                                iconUrl = viewModel.iconUrl(favorite.iconPath),
                                onRemove = { viewModel.toggleFavorite(favorite) },
                                onClick = {
                                    when (favorite.type) {
                                        FavoriteType.SERIES -> onOpenSeries(favorite.id, favorite.name, favorite.categoryId)
                                        FavoriteType.VOD -> onOpenMovie(favorite.id, favorite.name, favorite.categoryId)
                                        else -> {
                                            viewModel.recordRecentlyViewed(favorite)
                                            gatedPlay(favorite.categoryId, favorite.name, viewModel.favoritePlaybackUrl(favorite))
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoritesSectionHeader(title: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 8.dp)
        )
        HorizontalDivider(modifier = Modifier.padding(bottom = 4.dp))
    }
}
