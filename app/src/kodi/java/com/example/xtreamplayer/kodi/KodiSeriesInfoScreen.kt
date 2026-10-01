package com.example.xtreamplayer.kodi

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.xtreamplayer.data.local.WatchType
import com.example.xtreamplayer.data.model.Series
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.player.AutoplayEpisode
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState
import com.example.xtreamplayer.ui.series.SeriesViewModel

/** A series as Kodi shows a TV show: its seasons as folders, then the episode list. */
@Composable
fun KodiSeriesInfoScreen(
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
    val progress by repository.watchProgressFlow().collectAsState(initial = emptyList())
    val gatedPlay = rememberGatedPlay(onPlay)

    var season by rememberSaveable { mutableStateOf<String?>(null) }
    var seasonIndex by rememberSaveable { mutableIntStateOf(0) }
    var episodeIndex by rememberSaveable { mutableIntStateOf(0) }
    var showMenu by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(seriesId) {
        ZapState.clear()
        AutoplayState.clear()
        viewModel.selectSeries(Series(name = title, seriesId = seriesId, categoryId = categoryId))
    }
    BackHandler(enabled = season != null) { season = null }

    val info = (seriesInfo as? UiState.Success)?.data
    val cover = viewModel.iconUrl(info?.info?.cover)
    val seasons = info?.episodes.orEmpty()
    val seasonKeys = seasons.keys.toList()
    val showName = info?.info?.name ?: title
    val series = Series(name = showName, seriesId = seriesId, cover = info?.info?.cover, categoryId = categoryId)
    val isFav = seriesId in favoriteIds

    if (showMenu) {
        KodiContextMenu(
            title = showName,
            options = listOf(
                KodiMenuOption(if (isFav) "Quitar de favoritos" else "Añadir a favoritos") { viewModel.toggleFavorite(series) }
            ),
            onDismiss = { showMenu = false }
        )
    }

    val playEpisode: (episodeId: String, ext: String?, episodeTitle: String) -> Unit = { episodeId, ext, episodeTitle ->
        // Whole series in season order, so autoplay-next keeps going across seasons.
        val flat = seasons.values.flatten()
        AutoplayState.episodes = flat.map {
            AutoplayEpisode(it.title ?: "$showName - ${it.episodeNum}", viewModel.episodeUrl(it.id, it.containerExtension))
        }
        AutoplayState.currentIndex = flat.indexOfFirst { it.id == episodeId }
        viewModel.ensureWatchEntry(episodeId, episodeTitle, ext, categoryId, info?.info?.cover)
        viewModel.recordRecentlyViewed(seriesId, showName, categoryId, info?.info?.cover)
        gatedPlay(categoryId, episodeTitle, viewModel.episodeUrl(episodeId, ext))
    }

    val episodes = season?.let { seasons[it] }.orEmpty()
    KodiWindow(
        title = "Series",
        path = listOfNotNull("Series", showName, season?.let { "Temporada $it" }).joinToString(" / "),
        fanartUrl = cover,
        position = if (season == null) seasonIndex else episodeIndex,
        total = if (season == null) seasonKeys.size else episodes.size,
        info = {
            AsyncImage(
                model = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.width(190.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(4.dp))
            )
            Spacer(Modifier.height(14.dp))
            Text(showName, style = MaterialTheme.typography.titleLarge, color = KodiColors.Text, maxLines = 2)
            InfoField("Género", info?.info?.genre)
            InfoField("Reparto", info?.info?.cast)
            info?.info?.plot?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = KodiColors.TextMuted, maxLines = 7, overflow = TextOverflow.Ellipsis)
            }
        }
    ) {
        KodiStateContent(seriesInfo, onRetry = { viewModel.selectSeries(series) }) {
            if (season == null) {
                if (seasonKeys.isEmpty()) {
                    KodiEmpty("Esta serie no tiene episodios disponibles.")
                    return@KodiStateContent
                }
                KodiItemList(
                    items = seasonKeys,
                    listKey = "seasons",
                    initialIndex = seasonIndex,
                    onParent = onBack,
                    onFocusedIndex = { seasonIndex = it }
                ) { key, _, requester, onFocused ->
                    KodiListRow(
                        label = "Temporada $key",
                        label2 = "${seasons[key]?.size ?: 0} episodios",
                        icon = Icons.Filled.Folder,
                        isFavorite = false,
                        focusRequester = requester,
                        onFocused = onFocused,
                        onContextMenu = { showMenu = true },
                        onClick = { episodeIndex = 0; season = key }
                    )
                }
            } else {
                KodiItemList(
                    items = episodes,
                    listKey = "episodes:$season",
                    initialIndex = episodeIndex,
                    onParent = { season = null },
                    onFocusedIndex = { episodeIndex = it }
                ) { episode, _, requester, onFocused ->
                    val episodeTitle = episode.title ?: "$showName - ${episode.episodeNum}"
                    val watched = progress.firstOrNull { it.type == WatchType.EPISODE && it.id == episode.id }
                    val label2 = watched?.takeIf { it.durationMs > 0 }?.let {
                        if (it.positionMs >= it.durationMs * 0.95) "Visto" else "${(it.positionMs * 100 / it.durationMs)}%"
                    }
                    KodiListRow(
                        label = episodeTitle,
                        number = episode.episodeNum?.toString(),
                        label2 = label2,
                        icon = Icons.Filled.PlayArrow,
                        focusRequester = requester,
                        onFocused = onFocused,
                        onContextMenu = { showMenu = true },
                        onClick = { playEpisode(episode.id, episode.containerExtension, episodeTitle) }
                    )
                }
            }
        }
    }
}
