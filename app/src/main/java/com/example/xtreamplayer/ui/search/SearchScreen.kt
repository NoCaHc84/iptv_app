@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.xtreamplayer.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.xtreamplayer.data.model.LiveStream
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.PosterCard
import com.example.xtreamplayer.ui.common.StateContent
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.common.tvFocusableClickable
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState

/** Which catalog(s) a search screen covers — lets each section (TV/Movies/Series) open search pre-scoped to just itself, while Home still opens it covering everything. */
enum class SearchScope { ALL, LIVE, VOD, SERIES }

@Composable
fun SearchScreen(
    repository: XtreamRepository,
    scope: SearchScope = SearchScope.ALL,
    onPlay: (title: String, url: String) -> Unit,
    onOpenSeries: (seriesId: String, title: String, categoryId: String?) -> Unit,
    onOpenMovie: (movieId: String, title: String, categoryId: String?) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    val viewModel: SearchViewModel = viewModel(factory = ViewModelFactory { SearchViewModel(repository) })
    val query by viewModel.query.collectAsState()
    val results by viewModel.results.collectAsState()
    val loadState by viewModel.loadState.collectAsState()
    val gatedPlay = rememberGatedPlay(onPlay)

    val showLive = scope == SearchScope.ALL || scope == SearchScope.LIVE
    val showMovies = scope == SearchScope.ALL || scope == SearchScope.VOD
    val showSeries = scope == SearchScope.ALL || scope == SearchScope.SERIES
    val scopedEmpty = (!showLive || results.live.isEmpty()) &&
        (!showMovies || results.movies.isEmpty()) &&
        (!showSeries || results.series.isEmpty())
    val placeholder = when (scope) {
        SearchScope.LIVE -> "Buscar canales…"
        SearchScope.VOD -> "Buscar películas…"
        SearchScope.SERIES -> "Buscar series…"
        SearchScope.ALL -> "Buscar canales, películas, series…"
    }
    val emptyQueryHint = when (scope) {
        SearchScope.LIVE -> "Escribí para buscar entre tus canales"
        SearchScope.VOD -> "Escribí para buscar entre tus películas"
        SearchScope.SERIES -> "Escribí para buscar entre tus series"
        SearchScope.ALL -> "Escribí para buscar en tus canales, películas y series"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = viewModel::onQueryChange,
                        placeholder = { Text(placeholder) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                loadState is UiState.Loading || loadState is UiState.Error ->
                    StateContent(loadState, onRetry = viewModel::loadCatalog) {}
                query.isBlank() -> CenteredHint(emptyQueryHint)
                scopedEmpty -> CenteredHint("Sin resultados para \"$query\"")
                else -> LazyColumn {
                    if (showLive && results.live.isNotEmpty()) {
                        if (scope == SearchScope.ALL) item { SectionTitle("En vivo") }
                        items(results.live, key = { "live:${it.streamId}" }) { stream ->
                            LiveResultRow(
                                stream = stream,
                                iconUrl = viewModel.iconUrl(stream.streamIcon),
                                onClick = {
                                    viewModel.recordRecentlyViewed(stream)
                                    gatedPlay(stream.categoryId, stream.name, viewModel.liveStreamUrl(stream.streamId))
                                }
                            )
                        }
                    }
                    if (showMovies && results.movies.isNotEmpty()) {
                        if (scope == SearchScope.ALL) item { SectionTitle("Películas") }
                        item {
                            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                                items(results.movies, key = { "movie:${it.streamId}" }) { movie ->
                                    PosterCard(
                                        title = movie.name,
                                        imageUrl = viewModel.iconUrl(movie.streamIcon),
                                        isFavorite = false,
                                        onToggleFavorite = {},
                                        onClick = { onOpenMovie(movie.streamId, movie.name, movie.categoryId) },
                                        modifier = Modifier.width(110.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (showSeries && results.series.isNotEmpty()) {
                        if (scope == SearchScope.ALL) item { SectionTitle("Series") }
                        item {
                            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                                items(results.series, key = { "series:${it.seriesId}" }) { series ->
                                    PosterCard(
                                        title = series.name,
                                        imageUrl = viewModel.iconUrl(series.cover),
                                        isFavorite = false,
                                        onToggleFavorite = {},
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
private fun CenteredHint(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
            modifier = Modifier.padding(32.dp)
        )
    }
}

@Composable
private fun LiveResultRow(stream: LiveStream, iconUrl: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusableClickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AsyncImage(
            model = iconUrl,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(40.dp)
        )
        Text(stream.name)
    }
}
