@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.xtreamplayer.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.xtreamplayer.data.local.FavoriteItem
import com.example.xtreamplayer.data.local.FavoriteType
import com.example.xtreamplayer.data.local.WatchProgress
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.FavoriteCard
import com.example.xtreamplayer.ui.common.PosterCard
import com.example.xtreamplayer.ui.common.StateContent
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.common.tvFocusableClickable
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState

@Composable
fun DashboardScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit,
    onOpenSeries: (seriesId: String, title: String, categoryId: String?) -> Unit
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    val settingsRepository = rememberSettingsRepository()
    val viewModel: DashboardViewModel = viewModel(
        factory = ViewModelFactory { DashboardViewModel(repository, settingsRepository) }
    )
    val gatedPlay = rememberGatedPlay(onPlay)
    val favorites by viewModel.favorites.collectAsState()
    val recentMovies by viewModel.recentMovies.collectAsState()
    val recentSeries by viewModel.recentSeries.collectAsState()
    val continueWatching by viewModel.continueWatching.collectAsState()

    val heroMovie = (recentMovies as? UiState.Success)?.data?.firstOrNull()

    Scaffold { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (recentMovies is UiState.Loading && recentSeries is UiState.Loading && favorites.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Cargando…", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                }
                return@Column
            }

            LazyColumn {
                if (heroMovie != null) {
                    item {
                        HeroBanner(
                            title = heroMovie.name,
                            subtitle = "Añadida recientemente",
                            backdropUrl = viewModel.iconUrl(heroMovie.streamIcon),
                            onPlay = {
                                viewModel.ensureWatchEntry(heroMovie)
                                viewModel.recordRecentlyViewed(heroMovie)
                                gatedPlay(heroMovie.categoryId, heroMovie.name, viewModel.movieUrl(heroMovie))
                            }
                        )
                    }
                }

                if (continueWatching.isNotEmpty()) {
                    item { SectionTitle("Continuar viendo") }
                    item {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                            items(continueWatching, key = { "${it.type}:${it.id}" }) { progress ->
                                ContinueWatchingCard(
                                    progress = progress,
                                    iconUrl = viewModel.iconUrl(progress.iconPath),
                                    onClick = { gatedPlay(progress.categoryId, progress.title, viewModel.resumeUrl(progress)) },
                                    onDismiss = { viewModel.dismissWatchProgress(progress) }
                                )
                            }
                        }
                    }
                }

                if (favorites.isNotEmpty()) {
                    item { SectionTitle("Favoritos") }
                    item {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                            items(favorites, key = { "${it.type}:${it.id}" }) { favorite ->
                                FavoriteCard(
                                    favorite = favorite,
                                    iconUrl = viewModel.iconUrl(favorite.iconPath),
                                    onRemove = { viewModel.toggleFavorite(favorite) },
                                    onClick = {
                                        if (favorite.type == FavoriteType.SERIES) {
                                            onOpenSeries(favorite.id, favorite.name, favorite.categoryId)
                                        } else {
                                            viewModel.ensureWatchEntry(favorite)
                                            viewModel.recordRecentlyViewed(favorite)
                                            gatedPlay(favorite.categoryId, favorite.name, viewModel.favoritePlaybackUrl(favorite))
                                        }
                                    },
                                    modifier = Modifier.width(110.dp)
                                )
                            }
                        }
                    }
                }

                item { SectionTitle("Películas añadidas recientemente") }
                item {
                    StateContent(recentMovies, onRetry = viewModel::loadRecent) { movies ->
                        if (movies.isEmpty()) {
                            EmptyRowMessage("Sin películas recientes")
                        } else {
                            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                                items(movies, key = { it.streamId }) { movie ->
                                    PosterCard(
                                        title = movie.name,
                                        imageUrl = viewModel.iconUrl(movie.streamIcon),
                                        isFavorite = favorites.any { it.type == FavoriteType.VOD && it.id == movie.streamId },
                                        onToggleFavorite = {
                                            viewModel.toggleFavorite(
                                                FavoriteItem(FavoriteType.VOD, movie.streamId, movie.name, movie.streamIcon, movie.containerExtension, categoryId = movie.categoryId)
                                            )
                                        },
                                        onClick = {
                                            viewModel.ensureWatchEntry(movie)
                                            viewModel.recordRecentlyViewed(movie)
                                            gatedPlay(movie.categoryId, movie.name, viewModel.movieUrl(movie))
                                        },
                                        modifier = Modifier.width(110.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item { SectionTitle("Series añadidas recientemente") }
                item {
                    StateContent(recentSeries, onRetry = viewModel::loadRecent) { seriesList ->
                        if (seriesList.isEmpty()) {
                            EmptyRowMessage("Sin series recientes")
                        } else {
                            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                                items(seriesList, key = { it.seriesId }) { series ->
                                    PosterCard(
                                        title = series.name,
                                        imageUrl = viewModel.iconUrl(series.cover),
                                        isFavorite = favorites.any { it.type == FavoriteType.SERIES && it.id == series.seriesId },
                                        onToggleFavorite = {
                                            viewModel.toggleFavorite(
                                                FavoriteItem(FavoriteType.SERIES, series.seriesId, series.name, series.cover, categoryId = series.categoryId)
                                            )
                                        },
                                        onClick = { onOpenSeries(series.seriesId, series.name, series.categoryId) },
                                        modifier = Modifier.width(110.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
            IconButton(
                onClick = viewModel::refresh,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.35f), CircleShape)
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Actualizar", tint = Color.White)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun EmptyRowMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun ContinueWatchingCard(
    progress: WatchProgress,
    iconUrl: String?,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(110.dp)
            .padding(6.dp)
            .tvFocusableClickable(RoundedCornerShape(10.dp), onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            AsyncImage(
                model = iconUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Icon(
                imageVector = Icons.Filled.PlayCircle,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.Center).size(30.dp)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(24.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Quitar", tint = Color.White, modifier = Modifier.size(14.dp))
            }
            val ratio = (progress.positionMs.toFloat() / progress.durationMs.toFloat()).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(4.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.White.copy(alpha = 0.25f)
            )
        }
        Text(
            text = progress.title,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

