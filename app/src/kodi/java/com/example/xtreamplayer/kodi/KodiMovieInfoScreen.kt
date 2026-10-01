package com.example.xtreamplayer.kodi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.xtreamplayer.data.model.VodInfo
import com.example.xtreamplayer.data.model.VodStream
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState
import com.example.xtreamplayer.ui.vod.VodViewModel

/** Kodi's "Video information" window for a movie. */
@Composable
fun KodiMovieInfoScreen(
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

    LaunchedEffect(movieId) {
        ZapState.clear()
        AutoplayState.clear()
        viewModel.selectMovie(placeholder)
    }

    val loaded = (movieInfo as? UiState.Success)?.data
    val resolved = loaded?.movieData?.copy(categoryId = loaded.movieData.categoryId ?: categoryId) ?: placeholder
    val info = loaded?.info
    val poster = viewModel.iconUrl(resolved.streamIcon ?: info?.coverBig)

    KodiBackground(fanartUrl = poster) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            KodiHeader("Información", "Películas / ${info?.name ?: title}")
            KodiStateContent(movieInfo, onRetry = { viewModel.selectMovie(placeholder) }) {
                val compact = isKodiCompact()
                val playRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { playRequester.requestFocus() } }
                val isFav = resolved.streamId in favoriteIds
                val play: () -> Unit = {
                    viewModel.ensureWatchEntry(resolved)
                    viewModel.recordRecentlyViewed(resolved)
                    gatedPlay(resolved.categoryId, info?.name ?: title, viewModel.playbackUrl(resolved))
                }
                Row(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 40.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(36.dp)
                ) {
                    if (!compact) {
                        AsyncImage(
                            model = poster,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(260.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        Text(info?.name ?: title, style = MaterialTheme.typography.displaySmall, color = KodiColors.Text)
                        Spacer(Modifier.height(6.dp))
                        Text(movieMetaLine(info), style = MaterialTheme.typography.bodyLarge, color = KodiColors.Accent)
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            KodiButton("Reproducir", icon = Icons.Filled.PlayArrow, focusRequester = playRequester, onClick = play)
                            KodiButton(
                                if (isFav) "Quitar favorito" else "Favorito",
                                icon = if (isFav) Icons.Filled.Star else Icons.Filled.StarBorder,
                                onClick = { viewModel.toggleFavorite(resolved) }
                            )
                            KodiButton("Volver", icon = Icons.AutoMirrored.Filled.ArrowBack, onClick = onBack)
                        }
                        Spacer(Modifier.height(22.dp))
                        InfoField("Género", info?.genre)
                        InfoField("Director", info?.director)
                        InfoField("Reparto", info?.cast)
                        if (!info?.plot.isNullOrBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text(info?.plot.orEmpty(), style = MaterialTheme.typography.bodyLarge, color = KodiColors.Text)
                        }
                        Spacer(Modifier.height(24.dp).fillMaxWidth())
                    }
                }
            }
        }
    }
}

private fun movieMetaLine(info: VodInfo?): String = listOfNotNull(
    info?.releaseDate?.take(4)?.takeIf { it.isNotBlank() },
    info?.duration?.takeIf { it.isNotBlank() },
    info?.rating?.toDoubleOrNull()?.takeIf { it > 0 }?.let { "★ %.1f".format(it) }
).joinToString("  ·  ")

@Composable
internal fun InfoField(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row(Modifier.padding(vertical = 3.dp)) {
        Text("$label: ", style = MaterialTheme.typography.bodyMedium, color = KodiColors.TextMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = KodiColors.Text, maxLines = 3)
    }
}
