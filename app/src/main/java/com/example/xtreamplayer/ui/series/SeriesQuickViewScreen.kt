@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.xtreamplayer.ui.series

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xtreamplayer.data.model.Series
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.StateContent
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.player.AutoplayEpisode
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState

/**
 * Standalone series detail reached directly by id (from Favorites / Recently
 * Added), without going through the category -> series-grid navigation that
 * [SeriesScreen] uses. Reuses [SeriesViewModel] and the [SeriesDetail]
 * composable so the episode list stays consistent everywhere.
 */
@Composable
fun SeriesQuickViewScreen(
    repository: XtreamRepository,
    seriesId: String,
    title: String,
    categoryId: String?,
    onPlay: (title: String, url: String) -> Unit,
    onBack: () -> Unit
) {
    val settingsRepository = rememberSettingsRepository()
    val viewModel: SeriesViewModel = viewModel(
        factory = ViewModelFactory { SeriesViewModel(repository, settingsRepository) }
    )
    val seriesInfo by viewModel.seriesInfo.collectAsState()
    val gatedPlay = rememberGatedPlay(onPlay)

    LaunchedEffect(seriesId) {
        ZapState.clear()
        AutoplayState.clear()
        viewModel.selectSeries(Series(name = title, seriesId = seriesId))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            StateContent(
                seriesInfo,
                onRetry = { viewModel.selectSeries(Series(name = title, seriesId = seriesId)) }
            ) { info ->
                SeriesDetail(
                    seriesName = title,
                    info = info,
                    posterUrl = viewModel.iconUrl(info.info?.cover),
                    onPlayEpisode = { episodeId, ext, episodeTitle ->
                        val flatEpisodes = info.episodes.orEmpty().values.flatten()
                        AutoplayState.episodes = flatEpisodes.map {
                            AutoplayEpisode(it.title ?: "$title - ${it.episodeNum}", viewModel.episodeUrl(it.id, it.containerExtension))
                        }
                        AutoplayState.currentIndex = flatEpisodes.indexOfFirst { it.id == episodeId }
                        viewModel.ensureWatchEntry(episodeId, episodeTitle, ext, categoryId, info.info?.cover)
                        viewModel.recordRecentlyViewed(seriesId, title, categoryId, info.info?.cover)
                        gatedPlay(categoryId, episodeTitle, viewModel.episodeUrl(episodeId, ext))
                    }
                )
            }
        }
    }
}
