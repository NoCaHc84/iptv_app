@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.xtreamplayer.ui.vod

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
import com.example.xtreamplayer.data.model.VodStream
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.StateContent
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState

/**
 * Standalone movie detail reached directly by id (from the Dashboard,
 * Search, or the standalone Favorites screen), without going through the
 * category -> movie-grid navigation that [VodScreen] uses. Mirrors
 * [com.example.xtreamplayer.ui.series.SeriesQuickViewScreen] for series:
 * every "play a movie" entry point in the app routes through here first, so
 * there's always a poster+info preview in the back stack — meaning a back
 * press out of full-screen playback lands on this preview instead of
 * whichever list happened to start playback (or nothing at all).
 */
@Composable
fun VodQuickViewScreen(
    repository: XtreamRepository,
    movieId: String,
    title: String,
    categoryId: String?,
    onPlay: (title: String, url: String) -> Unit,
    onBack: () -> Unit
) {
    val settingsRepository = rememberSettingsRepository()
    val viewModel: VodViewModel = viewModel(
        factory = ViewModelFactory { VodViewModel(repository, settingsRepository) }
    )
    val movieInfo by viewModel.movieInfo.collectAsState()
    val gatedPlay = rememberGatedPlay(onPlay)
    val placeholder = VodStream(name = title, streamId = movieId, categoryId = categoryId)

    LaunchedEffect(movieId) {
        ZapState.clear()
        AutoplayState.clear()
        viewModel.selectMovie(placeholder)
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
            StateContent(movieInfo, onRetry = { viewModel.selectMovie(placeholder) }) { info ->
                // get_vod_info's own movie_data carries the container
                // extension needed to build a correct playback URL — more
                // reliable than whatever the calling list happened to know.
                val resolvedMovie = info.movieData ?: placeholder
                MovieDetail(
                    movie = resolvedMovie,
                    info = info,
                    posterUrl = viewModel.iconUrl(resolvedMovie.streamIcon ?: info.info?.coverBig),
                    onPlay = {
                        viewModel.ensureWatchEntry(resolvedMovie)
                        viewModel.recordRecentlyViewed(resolvedMovie)
                        gatedPlay(categoryId, title, viewModel.playbackUrl(resolvedMovie))
                    }
                )
            }
        }
    }
}
