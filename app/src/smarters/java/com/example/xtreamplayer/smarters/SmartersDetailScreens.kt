package com.example.xtreamplayer.smarters

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.automirrored.filled.StarHalf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.xtreamplayer.data.local.WatchProgress
import com.example.xtreamplayer.data.local.WatchType
import com.example.xtreamplayer.data.model.Series
import com.example.xtreamplayer.data.model.VodStream
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.player.AutoplayEpisode
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState
import com.example.xtreamplayer.ui.series.SeriesViewModel
import com.example.xtreamplayer.ui.vod.VodViewModel

/** 0–10 panel rating shown as five stars, as Smarters does. */
@Composable
private fun RatingStars(rating: Double) {
    val stars = (rating / 2).coerceIn(0.0, 5.0)
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..5) {
            val icon = when {
                stars >= i -> Icons.Filled.Star
                stars >= i - 0.5 -> Icons.AutoMirrored.Filled.StarHalf
                else -> Icons.Filled.StarBorder
            }
            Icon(icon, contentDescription = null, tint = SmartersColors.Star, modifier = Modifier.size(20.dp))
        }
        Text("  %.1f".format(rating), color = SmartersColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DetailField(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row(Modifier.padding(vertical = 3.dp)) {
        Text("$label:  ", color = SmartersColors.TextMuted, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        Text(value, color = SmartersColors.Text, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

internal fun formatPosition(ms: Long): String {
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

internal fun WatchProgress?.isResumable() =
    this != null && durationMs > 0 && positionMs > 15_000 && positionMs < durationMs * 0.95

@Composable
fun SmartersMovieDetailScreen(
    repository: XtreamRepository,
    movieId: String,
    title: String,
    categoryId: String?,
    onPlay: (title: String, url: String) -> Unit,
    onBack: () -> Unit
) {
    val settingsRepository = rememberSettingsRepository()
    val viewModel: VodViewModel = viewModel(factory = ViewModelFactory { VodViewModel(repository, settingsRepository) })
    val movieInfo by viewModel.movieInfo.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val gatedPlay = rememberGatedPlay(onPlay)
    val placeholder = remember(movieId) { VodStream(name = title, streamId = movieId, categoryId = categoryId) }
    val progress by produceState<WatchProgress?>(null, movieId) { value = repository.getWatchProgress(WatchType.VOD, movieId) }

    LaunchedEffect(movieId) {
        ZapState.clear()
        AutoplayState.clear()
        viewModel.selectMovie(placeholder)
    }

    val loaded = (movieInfo as? UiState.Success)?.data
    val resolved = loaded?.movieData?.copy(categoryId = loaded.movieData.categoryId ?: categoryId) ?: placeholder
    val info = loaded?.info
    val poster = viewModel.iconUrl(resolved.streamIcon ?: info?.coverBig)
    val compact = isSmartersCompact()

    SmartersBackground(backdropUrl = poster) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            SmartersTopBar(info?.name ?: title, onBack = onBack)
            SmartersStateContent(movieInfo, onRetry = { viewModel.selectMovie(placeholder) }) {
                val playRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { playRequester.requestFocus() } }
                val isFav = resolved.streamId in favoriteIds
                val play: () -> Unit = {
                    viewModel.ensureWatchEntry(resolved)
                    viewModel.recordRecentlyViewed(resolved)
                    gatedPlay(resolved.categoryId, info?.name ?: title, viewModel.playbackUrl(resolved))
                }
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp)
                ) {
                    if (!compact) {
                        AsyncImage(
                            model = poster,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(250.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp))
                        )
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        Text(info?.name ?: title, style = MaterialTheme.typography.displaySmall, color = SmartersColors.Text)
                        Spacer(Modifier.height(8.dp))
                        info?.rating?.toDoubleOrNull()?.takeIf { it > 0 }?.let { RatingStars(it) }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            listOfNotNull(info?.releaseDate?.take(4)?.takeIf { it.isNotBlank() }, info?.duration?.takeIf { it.isNotBlank() }, info?.genre?.takeIf { it.isNotBlank() })
                                .joinToString("   |   "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SmartersColors.Accent
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            SmartersButton(
                                if (progress.isResumable()) "Continuar ${formatPosition(progress!!.positionMs)}" else "Reproducir",
                                icon = Icons.Filled.PlayArrow,
                                focusRequester = playRequester,
                                onClick = play
                            )
                            SmartersGhostButton(
                                if (isFav) "Favorito" else "Añadir a favoritos",
                                icon = if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                iconTint = SmartersColors.Heart
                            ) { viewModel.toggleFavorite(resolved) }
                        }
                        Spacer(Modifier.height(22.dp))
                        DetailField("Director", info?.director)
                        DetailField("Reparto", info?.cast)
                        if (!info?.plot.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text("SINOPSIS", style = MaterialTheme.typography.labelLarge, color = SmartersColors.TextMuted)
                            Spacer(Modifier.height(4.dp))
                            Text(info?.plot.orEmpty(), style = MaterialTheme.typography.bodyLarge, color = SmartersColors.Text)
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun SmartersSeriesDetailScreen(
    repository: XtreamRepository,
    seriesId: String,
    title: String,
    categoryId: String?,
    onPlay: (title: String, url: String) -> Unit,
    onBack: () -> Unit
) {
    val settingsRepository = rememberSettingsRepository()
    val viewModel: SeriesViewModel = viewModel(factory = ViewModelFactory { SeriesViewModel(repository, settingsRepository) })
    val seriesInfo by viewModel.seriesInfo.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val progressList by repository.watchProgressFlow().collectAsState(initial = emptyList())
    val gatedPlay = rememberGatedPlay(onPlay)
    var season by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(seriesId) {
        ZapState.clear()
        AutoplayState.clear()
        viewModel.selectSeries(Series(name = title, seriesId = seriesId, categoryId = categoryId))
    }

    val info = (seriesInfo as? UiState.Success)?.data
    val cover = viewModel.iconUrl(info?.info?.cover)
    val seasons = info?.episodes.orEmpty()
    val showName = info?.info?.name ?: title
    val currentSeason = season ?: seasons.keys.firstOrNull()
    val isFav = seriesId in favoriteIds
    val compact = isSmartersCompact()

    val playEpisode: (String, String?, String) -> Unit = { episodeId, ext, episodeTitle ->
        val flat = seasons.values.flatten()
        AutoplayState.episodes = flat.map {
            AutoplayEpisode(it.title ?: "$showName - ${it.episodeNum}", viewModel.episodeUrl(it.id, it.containerExtension))
        }
        AutoplayState.currentIndex = flat.indexOfFirst { it.id == episodeId }
        viewModel.ensureWatchEntry(episodeId, episodeTitle, ext, categoryId, info?.info?.cover)
        viewModel.recordRecentlyViewed(seriesId, showName, categoryId, info?.info?.cover)
        gatedPlay(categoryId, episodeTitle, viewModel.episodeUrl(episodeId, ext))
    }

    SmartersBackground(backdropUrl = cover) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            SmartersTopBar(showName, onBack = onBack)
            SmartersStateContent(seriesInfo, onRetry = { viewModel.selectSeries(Series(name = title, seriesId = seriesId)) }) {
                val firstRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { firstRequester.requestFocus() } }
                val firstEpisode = seasons[currentSeason]?.firstOrNull()
                Row(Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    if (!compact) {
                        Column(Modifier.width(300.dp).verticalScroll(rememberScrollState())) {
                            AsyncImage(
                                model = cover,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.width(210.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp))
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(showName, style = MaterialTheme.typography.titleLarge, color = SmartersColors.Text)
                            DetailField("Género", info?.info?.genre)
                            DetailField("Reparto", info?.info?.cast)
                            info?.info?.plot?.takeIf { it.isNotBlank() }?.let {
                                Spacer(Modifier.height(6.dp))
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = SmartersColors.TextMuted, maxLines = 8, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (firstEpisode != null) {
                                SmartersButton("Reproducir", icon = Icons.Filled.PlayArrow, focusRequester = firstRequester) {
                                    playEpisode(firstEpisode.id, firstEpisode.containerExtension, firstEpisode.title ?: "$showName - ${firstEpisode.episodeNum}")
                                }
                            }
                            SmartersGhostButton(
                                if (isFav) "Favorito" else "Añadir a favoritos",
                                icon = if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                iconTint = SmartersColors.Heart
                            ) { viewModel.toggleFavorite(Series(name = showName, seriesId = seriesId, cover = info?.info?.cover, categoryId = categoryId)) }
                        }
                        Spacer(Modifier.height(14.dp))
                        if (seasons.isEmpty()) {
                            SmartersEmpty("Esta serie no tiene episodios disponibles.")
                            return@SmartersStateContent
                        }
                        // Season tabs
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                            items(seasons.keys.toList()) { key ->
                                val selected = key == currentSeason
                                val shape = RoundedCornerShape(20.dp)
                                Box(
                                    Modifier
                                        .smartersFocusable(shape = shape, zoom = 1.06f) { season = key }
                                        .background(
                                            if (selected) Brush.horizontalGradient(SmartersColors.SeriesGradient)
                                            else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.08f))),
                                            shape
                                        )
                                        .padding(horizontal = 18.dp, vertical = 9.dp)
                                ) {
                                    Text("TEMPORADA $key", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                            items(seasons[currentSeason].orEmpty()) { episode ->
                                val episodeTitle = episode.title ?: "$showName - ${episode.episodeNum}"
                                val p = progressList.firstOrNull { it.type == WatchType.EPISODE && it.id == episode.id }
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .smartersFocusable(shape = RoundedCornerShape(10.dp), zoom = 1.02f) {
                                            playEpisode(episode.id, episode.containerExtension, episodeTitle)
                                        }
                                        .background(SmartersColors.Panel, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        Modifier.size(40.dp).background(Brush.linearGradient(SmartersColors.SeriesGradient), RoundedCornerShape(20.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("${episode.episodeNum ?: ""}", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(episodeTitle, color = SmartersColors.Text, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (p != null && p.durationMs > 0) {
                                            Spacer(Modifier.height(6.dp))
                                            Box(Modifier.fillMaxWidth().height(3.dp).background(SmartersColors.Divider)) {
                                                Box(
                                                    Modifier
                                                        .fillMaxWidth((p.positionMs.toFloat() / p.durationMs).coerceIn(0f, 1f))
                                                        .height(3.dp)
                                                        .background(SmartersColors.Accent)
                                                )
                                            }
                                        }
                                    }
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = SmartersColors.Accent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
