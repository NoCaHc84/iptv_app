@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.xtreamplayer.ui.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.xtreamplayer.R
import com.example.xtreamplayer.data.model.VodStream
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.GatedCategoryFlyout
import com.example.xtreamplayer.ui.common.PosterCard
import com.example.xtreamplayer.ui.common.StateContent
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.favoritesCategory
import com.example.xtreamplayer.ui.common.isFavoritesCategory
import com.example.xtreamplayer.ui.common.isRecentlyViewedCategory
import com.example.xtreamplayer.ui.common.isSyntheticFolder
import com.example.xtreamplayer.ui.common.recentlyViewedCategory
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.common.tvFocusableClickable
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState

@Composable
fun VodScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit,
    onOpenSearch: () -> Unit = {}
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    val settingsRepository = rememberSettingsRepository()
    val viewModel: VodViewModel = viewModel(factory = ViewModelFactory { VodViewModel(repository, settingsRepository) })
    val categoriesState by viewModel.categories.collectAsState()
    val streamsState by viewModel.streams.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val selectedMovie by viewModel.selectedMovie.collectAsState()
    val movieInfo by viewModel.movieInfo.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()

    val title = selectedMovie?.name ?: selectedCategory?.categoryName ?: "Películas"
    var flyoutVisible by remember { mutableStateOf(selectedCategory == null) }
    val gatedPlay = rememberGatedPlay(onPlay)
    val favoritesLabel = stringResource(R.string.nav_favorites)
    val recentlyViewedLabel = stringResource(R.string.nav_recently_viewed)
    val categoriesWithFavorites = remember(categoriesState, favoritesLabel, recentlyViewedLabel) {
        (categoriesState as? UiState.Success)?.let {
            UiState.Success(listOf(favoritesCategory(favoritesLabel), recentlyViewedCategory(recentlyViewedLabel)) + it.data)
        } ?: categoriesState
    }
    val needsPerItemGate = selectedCategory?.isSyntheticFolder == true

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    when {
                        selectedMovie != null -> IconButton(onClick = viewModel::clearMovieSelection) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                        // A plain folder glyph reads as "open a folder", not "go
                        // back" — swapping to the same arrow used everywhere else
                        // in the app once there's actually somewhere to go back
                        // to makes it recognizable without a second thought.
                        selectedCategory != null -> IconButton(onClick = { flyoutVisible = true }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver a carpetas")
                        }
                        else -> IconButton(onClick = { flyoutVisible = true }) {
                            Icon(Icons.Filled.Folder, contentDescription = "Carpetas")
                        }
                    }
                },
                actions = {
                    if (selectedMovie == null) {
                        IconButton(onClick = onOpenSearch) {
                            Icon(Icons.Filled.Search, contentDescription = "Buscar películas")
                        }
                        IconButton(onClick = { viewModel.refresh(); flyoutVisible = true }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Actualizar")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when {
                selectedMovie != null -> StateContent(movieInfo, onRetry = { viewModel.selectMovie(selectedMovie!!) }) { info ->
                    MovieDetail(
                        movie = selectedMovie!!,
                        info = info,
                        posterUrl = viewModel.iconUrl(selectedMovie!!.streamIcon),
                        onPlay = {
                            viewModel.ensureWatchEntry(selectedMovie!!)
                            viewModel.recordRecentlyViewed(selectedMovie!!)
                            // The Favorites/Recently-viewed folders mix movies from any category
                            // (including adult ones) without themselves being adult-flagged, so gate
                            // per item here — a real category was already vetted once at folder-open
                            // time, so it plays directly.
                            if (needsPerItemGate) {
                                gatedPlay(selectedMovie!!.categoryId, selectedMovie!!.name, viewModel.playbackUrl(selectedMovie!!))
                            } else {
                                onPlay(selectedMovie!!.name, viewModel.playbackUrl(selectedMovie!!))
                            }
                        }
                    )
                }
                selectedCategory != null -> StateContent(
                    streamsState,
                    onRetry = {
                        when {
                            selectedCategory!!.isFavoritesCategory -> viewModel.selectFavorites(favoritesLabel)
                            selectedCategory!!.isRecentlyViewedCategory -> viewModel.selectRecentlyViewed(recentlyViewedLabel)
                            else -> viewModel.selectCategory(selectedCategory!!)
                        }
                    }
                ) { movies ->
                    MovieGrid(
                        movies = movies,
                        iconUrl = viewModel::iconUrl,
                        favoriteIds = favoriteIds,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onClick = { viewModel.selectMovie(it) }
                    )
                }
                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Elige una carpeta para ver las películas",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            }

            GatedCategoryFlyout(
                visible = flyoutVisible,
                categories = categoriesWithFavorites,
                selectedCategoryId = selectedCategory?.categoryId,
                onSelectCategory = {
                    when {
                        it.isFavoritesCategory -> viewModel.selectFavorites(favoritesLabel)
                        it.isRecentlyViewedCategory -> viewModel.selectRecentlyViewed(recentlyViewedLabel)
                        else -> viewModel.selectCategory(it)
                    }
                    flyoutVisible = false
                },
                onRetry = { viewModel.loadCategories() },
                onDismiss = { flyoutVisible = false }
            )
        }
    }
}

@Composable
private fun MovieGrid(
    movies: List<VodStream>,
    iconUrl: (String?) -> String?,
    favoriteIds: Set<String>,
    onToggleFavorite: (VodStream) -> Unit,
    onClick: (VodStream) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 120.dp),
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(movies, key = { it.streamId }) { movie ->
            PosterCard(
                title = movie.name,
                imageUrl = iconUrl(movie.streamIcon),
                isFavorite = favoriteIds.contains(movie.streamId),
                onToggleFavorite = { onToggleFavorite(movie) },
                onClick = { onClick(movie) }
            )
        }
    }
}

@Composable
internal fun MovieDetail(
    movie: VodStream,
    info: com.example.xtreamplayer.data.model.VodInfoResponse,
    posterUrl: String?,
    onPlay: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // The carátula doubles as the "start watching" preview — tap it
            // (or the button below) to expand to full screen, same gesture as
            // the live-TV preview player.
            Box(
                modifier = Modifier
                    .width(140.dp)
                    .aspectRatio(2f / 3f)
                    .tvFocusableClickable(RoundedCornerShape(10.dp), onClick = onPlay)
            ) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
            Column {
                Text(info.info?.name ?: movie.name, style = MaterialTheme.typography.titleLarge)
                info.info?.genre?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                info.info?.rating?.let { Text("Rating: $it", style = MaterialTheme.typography.bodySmall) }
                info.info?.duration?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
        info.info?.plot?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
        Button(onClick = onPlay) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Text(" Reproducir")
        }
    }
}
