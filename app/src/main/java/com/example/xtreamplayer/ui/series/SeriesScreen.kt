@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.xtreamplayer.ui.series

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import com.example.xtreamplayer.data.model.Series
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
import com.example.xtreamplayer.ui.player.AutoplayEpisode
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState

@Composable
fun SeriesScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit,
    onOpenSearch: () -> Unit = {}
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    val settingsRepository = rememberSettingsRepository()
    val viewModel: SeriesViewModel = viewModel(factory = ViewModelFactory { SeriesViewModel(repository, settingsRepository) })
    val categoriesState by viewModel.categories.collectAsState()
    val seriesListState by viewModel.seriesList.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val selectedSeries by viewModel.selectedSeries.collectAsState()
    val seriesInfo by viewModel.seriesInfo.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()

    val title = selectedSeries?.name ?: selectedCategory?.categoryName ?: "Series"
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
                        selectedSeries != null -> IconButton(onClick = viewModel::clearSeriesSelection) {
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
                    if (selectedSeries == null) {
                        IconButton(onClick = onOpenSearch) {
                            Icon(Icons.Filled.Search, contentDescription = "Buscar series")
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
                selectedSeries != null -> StateContent(seriesInfo, onRetry = { viewModel.selectSeries(selectedSeries!!) }) { info ->
                    SeriesDetail(
                        seriesName = selectedSeries!!.name,
                        info = info,
                        posterUrl = viewModel.iconUrl(info.info?.cover ?: selectedSeries!!.cover),
                        onPlayEpisode = { episodeId, ext, episodeTitle ->
                            val url = viewModel.episodeUrl(episodeId, ext)
                            // Flattened in season order (matching the list on screen) so autoplay can
                            // step through the whole series, not just the one episode tapped.
                            val flatEpisodes = info.episodes.orEmpty().values.flatten()
                            AutoplayState.episodes = flatEpisodes.map {
                                AutoplayEpisode(
                                    it.title ?: "${selectedSeries!!.name} - ${it.episodeNum}",
                                    viewModel.episodeUrl(it.id, it.containerExtension)
                                )
                            }
                            AutoplayState.currentIndex = flatEpisodes.indexOfFirst { it.id == episodeId }
                            viewModel.ensureWatchEntry(episodeId, episodeTitle, ext, selectedSeries!!.categoryId, info.info?.cover)
                            viewModel.recordRecentlyViewed(selectedSeries!!.seriesId, selectedSeries!!.name, selectedSeries!!.categoryId, info.info?.cover)
                            // The Favorites/Recently-viewed folders mix series from any category
                            // (including adult ones) without themselves being adult-flagged, so gate
                            // per item here — a real category was already vetted once at folder-open
                            // time, so it plays directly.
                            if (needsPerItemGate) {
                                gatedPlay(selectedSeries!!.categoryId, episodeTitle, url)
                            } else {
                                onPlay(episodeTitle, url)
                            }
                        }
                    )
                }
                selectedCategory != null -> StateContent(
                    seriesListState,
                    onRetry = {
                        when {
                            selectedCategory!!.isFavoritesCategory -> viewModel.selectFavorites(favoritesLabel)
                            selectedCategory!!.isRecentlyViewedCategory -> viewModel.selectRecentlyViewed(recentlyViewedLabel)
                            else -> viewModel.selectCategory(selectedCategory!!)
                        }
                    }
                ) { seriesList ->
                    SeriesGrid(
                        seriesList = seriesList,
                        iconUrl = viewModel::iconUrl,
                        favoriteIds = favoriteIds,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onClick = { viewModel.selectSeries(it) }
                    )
                }
                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Elige una carpeta para ver las series",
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
private fun SeriesGrid(
    seriesList: List<Series>,
    iconUrl: (String?) -> String?,
    favoriteIds: Set<String>,
    onToggleFavorite: (Series) -> Unit,
    onClick: (Series) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 120.dp),
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(seriesList, key = { it.seriesId }) { series ->
            PosterCard(
                title = series.name,
                imageUrl = iconUrl(series.cover),
                isFavorite = favoriteIds.contains(series.seriesId),
                onToggleFavorite = { onToggleFavorite(series) },
                onClick = { onClick(series) }
            )
        }
    }
}

@Composable
internal fun SeriesDetail(
    seriesName: String,
    info: com.example.xtreamplayer.data.model.SeriesInfoResponse,
    posterUrl: String? = null,
    onPlayEpisode: (episodeId: String, extension: String?, title: String) -> Unit
) {
    val episodesBySeason = info.episodes.orEmpty()
    // Same "tap the carátula to start watching" gesture as movies — for a
    // series that starts the first episode (season order), since there's no
    // single stream a series cover maps to on its own.
    val firstEpisode = episodesBySeason.entries.firstOrNull()?.value?.firstOrNull()
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(140.dp)
                    .aspectRatio(2f / 3f)
                    .then(
                        if (firstEpisode != null) {
                            Modifier.tvFocusableClickable(RoundedCornerShape(10.dp)) {
                                onPlayEpisode(
                                    firstEpisode.id,
                                    firstEpisode.containerExtension,
                                    firstEpisode.title ?: "$seriesName - ${firstEpisode.episodeNum}"
                                )
                            }
                        } else {
                            Modifier.clip(RoundedCornerShape(10.dp))
                        }
                    )
            ) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (firstEpisode != null) {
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
            }
            Column {
                Text(info.info?.name ?: seriesName, style = MaterialTheme.typography.titleLarge)
                info.info?.genre?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                info.info?.cast?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2) }
            }
        }
        info.info?.plot?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            episodesBySeason.forEach { (season, episodes) ->
                item(key = "season_$season") {
                    Text(
                        text = "Temporada $season",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                items(episodes, key = { it.id }) { episode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusableClickable {
                                onPlayEpisode(
                                    episode.id,
                                    episode.containerExtension,
                                    episode.title ?: "$seriesName - ${episode.episodeNum}"
                                )
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(episode.title ?: "Episodio ${episode.episodeNum ?: ""}")
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
