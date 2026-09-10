@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.xtreamplayer.ui.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.xtreamplayer.R
import com.example.xtreamplayer.data.local.AppSettingsState
import com.example.xtreamplayer.data.model.EpgListing
import com.example.xtreamplayer.data.model.LiveStream
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.GatedCategoryFlyout
import com.example.xtreamplayer.ui.common.StateContent
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.decodeEpgText
import com.example.xtreamplayer.ui.common.favoritesCategory
import com.example.xtreamplayer.ui.common.isFavoritesCategory
import com.example.xtreamplayer.ui.common.isRecentlyViewedCategory
import com.example.xtreamplayer.ui.common.isSyntheticFolder
import com.example.xtreamplayer.ui.common.recentlyViewedCategory
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.common.tvFocusableClickable
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapChannel
import com.example.xtreamplayer.ui.player.ZapState

@Composable
fun LiveScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit
) {
    val settingsRepository = rememberSettingsRepository()
    val viewModel: LiveViewModel = viewModel(factory = ViewModelFactory { LiveViewModel(repository, settingsRepository) })
    val categoriesState by viewModel.categories.collectAsState()
    val streamsState by viewModel.streams.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val epgState by viewModel.epg.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val settings by settingsRepository.settingsFlow.collectAsState(initial = AppSettingsState())
    var flyoutVisible by remember { mutableStateOf(selectedCategory == null) }
    val gatedPlay = rememberGatedPlay(onPlay)
    val favoritesLabel = stringResource(R.string.nav_favorites)
    val recentlyViewedLabel = stringResource(R.string.nav_recently_viewed)
    val categoriesWithFavorites = remember(categoriesState, favoritesLabel, recentlyViewedLabel) {
        (categoriesState as? UiState.Success)?.let {
            UiState.Success(listOf(favoritesCategory(favoritesLabel), recentlyViewedCategory(recentlyViewedLabel)) + it.data)
        } ?: categoriesState
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selectedCategory?.categoryName ?: "TV en vivo") },
                navigationIcon = {
                    IconButton(onClick = { flyoutVisible = true }) {
                        Icon(Icons.Filled.Folder, contentDescription = "Carpetas")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh(); flyoutVisible = true }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Actualizar")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (selectedCategory != null) {
                val needsPerItemGate = selectedCategory!!.isSyntheticFolder
                StateContent(
                    streamsState,
                    onRetry = {
                        when {
                            selectedCategory!!.isFavoritesCategory -> viewModel.selectFavorites(favoritesLabel)
                            selectedCategory!!.isRecentlyViewedCategory -> viewModel.selectRecentlyViewed(recentlyViewedLabel)
                            else -> viewModel.selectCategory(selectedCategory!!)
                        }
                    }
                ) { streams ->
                    ChannelList(
                        streams = streams,
                        iconUrl = viewModel::iconUrl,
                        epgFor = { stream -> viewModel.loadEpg(stream.streamId) },
                        epgState = epgState,
                        showEpg = settings.showEpgInChannelList,
                        favoriteIds = favoriteIds,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onPlay = { stream ->
                            ZapState.channels = streams.map { ZapChannel(it.name, viewModel.streamUrl(it)) }
                            ZapState.currentIndex = streams.indexOf(stream)
                            AutoplayState.clear()
                            viewModel.recordRecentlyViewed(stream)
                            // The Favorites/Recently-viewed folders mix channels from any category
                            // (including adult ones) without themselves being adult-flagged, so gate
                            // per item here — a real category was already vetted once at folder-open
                            // time, so it plays directly.
                            if (needsPerItemGate) {
                                gatedPlay(stream.categoryId, stream.name, viewModel.streamUrl(stream))
                            } else {
                                onPlay(stream.name, viewModel.streamUrl(stream))
                            }
                        }
                    )
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Elige una carpeta para ver los canales",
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
private fun ChannelList(
    streams: List<LiveStream>,
    iconUrl: (String?) -> String?,
    epgFor: (LiveStream) -> Unit,
    epgState: com.example.xtreamplayer.ui.common.UiState<List<EpgListing>>,
    showEpg: Boolean,
    favoriteIds: Set<String>,
    onToggleFavorite: (LiveStream) -> Unit,
    onPlay: (LiveStream) -> Unit
) {
    var expanded by remember { mutableStateOf<String?>(null) }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(streams, key = { it.streamId }) { stream ->
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusableClickable { onPlay(stream) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    stream.num?.let { num ->
                        Text(
                            text = num.toString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                            modifier = Modifier.width(32.dp)
                        )
                    }
                    AsyncImage(
                        model = iconUrl(stream.streamIcon),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = stream.name,
                        modifier = Modifier
                            .padding(start = 16.dp)
                            .weight(1f)
                    )
                    IconButton(onClick = { onToggleFavorite(stream) }) {
                        val isFavorite = favoriteIds.contains(stream.streamId)
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = if (isFavorite) "Quitar de favoritos" else "Agregar a favoritos",
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else LocalContentColor.current
                        )
                    }
                    if (showEpg) {
                        IconButton(onClick = {
                            val isExpanding = expanded != stream.streamId
                            expanded = if (isExpanding) stream.streamId else null
                            if (isExpanding) epgFor(stream)
                        }) {
                            Text("EPG", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (showEpg && expanded == stream.streamId) {
                    EpgPreview(epgState)
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun EpgPreview(state: com.example.xtreamplayer.ui.common.UiState<List<EpgListing>>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(0.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StateContent(state) { listings ->
                if (listings.isEmpty()) {
                    Text("Sin información de programación", style = MaterialTheme.typography.bodySmall)
                } else {
                    listings.take(3).forEach { listing ->
                        Text(
                            decodeEpgText(listing.title),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}
