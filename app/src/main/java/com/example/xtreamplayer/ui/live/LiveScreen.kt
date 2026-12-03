@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.xtreamplayer.ui.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.xtreamplayer.data.model.LiveStream
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.GatedCategoryFlyout
import com.example.xtreamplayer.ui.common.PinPromptDialog
import com.example.xtreamplayer.ui.common.StateContent
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.favoritesCategory
import com.example.xtreamplayer.ui.common.isAdultStream
import com.example.xtreamplayer.ui.common.isFavoritesCategory
import com.example.xtreamplayer.ui.common.isRecentlyViewedCategory
import com.example.xtreamplayer.ui.common.PinGraceState
import com.example.xtreamplayer.ui.common.isSyntheticFolder
import com.example.xtreamplayer.ui.common.recentlyViewedCategory
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.common.tvFocusableClickable
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapChannel
import com.example.xtreamplayer.ui.player.ZapState
import kotlinx.coroutines.launch

/** Side-by-side preview + guide below this width; stacked (phone-style) under it. */
private val WIDE_LAYOUT_THRESHOLD = 700.dp

@Composable
fun LiveScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit,
    onOpenSearch: () -> Unit = {}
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
    var selectedStream by remember { mutableStateOf<LiveStream?>(null) }
    var pendingSelection by remember { mutableStateOf<LiveStream?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val wrongPinMessage = stringResource(R.string.pin_wrong)
    val favoritesLabel = stringResource(R.string.nav_favorites)
    val recentlyViewedLabel = stringResource(R.string.nav_recently_viewed)
    val categoriesWithFavorites = remember(categoriesState, favoritesLabel, recentlyViewedLabel) {
        (categoriesState as? UiState.Success)?.let {
            UiState.Success(listOf(favoritesCategory(favoritesLabel), recentlyViewedCategory(recentlyViewedLabel)) + it.data)
        } ?: categoriesState
    }

    // Switching category invalidates whatever was selected for preview.
    LaunchedEffect(selectedCategory?.categoryId) { selectedStream = null }

    pendingSelection?.let { stream ->
        PinPromptDialog(
            title = stream.name,
            error = pinError,
            onSubmit = { pin ->
                scope.launch {
                    if (settingsRepository.verifyPin(pin)) {
                        PinGraceState.markVerified()
                        pendingSelection = null
                        selectedStream = stream
                    } else {
                        pinError = wrongPinMessage
                    }
                }
            },
            onDismiss = { pendingSelection = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selectedCategory?.categoryName ?: "TV en vivo") },
                navigationIcon = {
                    if (selectedCategory != null) {
                        // A plain folder glyph reads as "open a folder", not "go
                        // back" — swapping to the same arrow used everywhere else
                        // in the app once there's actually somewhere to go back
                        // to makes it recognizable without a second thought.
                        IconButton(onClick = { flyoutVisible = true }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver a carpetas")
                        }
                    } else {
                        IconButton(onClick = { flyoutVisible = true }) {
                            Icon(Icons.Filled.Folder, contentDescription = "Carpetas")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Filled.Search, contentDescription = "Buscar canales")
                    }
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
                    LaunchedEffect(streams) {
                        if (selectedStream == null || streams.none { it.streamId == selectedStream?.streamId }) {
                            selectedStream = streams.firstOrNull()
                        }
                    }
                    LaunchedEffect(selectedStream?.streamId) {
                        selectedStream?.let { viewModel.loadEpg(it.streamId) }
                    }

                    val onExpand: () -> Unit = {
                        selectedStream?.let { stream ->
                            ZapState.channels = streams.map { ZapChannel(it.name, viewModel.streamUrl(it)) }
                            ZapState.currentIndex = streams.indexOf(stream)
                            AutoplayState.clear()
                            viewModel.recordRecentlyViewed(stream)
                            onPlay(stream.name, viewModel.streamUrl(stream))
                        }
                    }
                    // Tapping the channel that's already the one showing in
                    // the preview above is the same "I want this, full
                    // screen" intent as tapping the preview itself — no need
                    // to make the user reach up to the video box for it.
                    val onSelect: (LiveStream) -> Unit = { stream ->
                        if (stream.streamId == selectedStream?.streamId) {
                            onExpand()
                        } else if (needsPerItemGate && settings.pinEnabled && isAdultStream(stream.categoryId, stream.name) && !PinGraceState.isValid()) {
                            pinError = null
                            pendingSelection = stream
                        } else {
                            selectedStream = stream
                        }
                    }

                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val isWide = maxWidth >= WIDE_LAYOUT_THRESHOLD
                        Column(Modifier.fillMaxSize()) {
                            if (isWide) {
                                Row(Modifier.fillMaxWidth().height(220.dp)) {
                                    LiveChannelPreview(
                                        streamUrl = selectedStream?.let { viewModel.streamUrl(it) },
                                        channelName = selectedStream?.name,
                                        iconUrl = viewModel.iconUrl(selectedStream?.streamIcon),
                                        onExpand = onExpand,
                                        modifier = Modifier.weight(1.6f).fillMaxHeight()
                                    )
                                    if (settings.showEpgInChannelList) {
                                        NowPlayingPanel(
                                            channelName = selectedStream?.name,
                                            epgState = epgState,
                                            modifier = Modifier.weight(1f).fillMaxHeight()
                                        )
                                    }
                                }
                            } else {
                                LiveChannelPreview(
                                    streamUrl = selectedStream?.let { viewModel.streamUrl(it) },
                                    channelName = selectedStream?.name,
                                    iconUrl = viewModel.iconUrl(selectedStream?.streamIcon),
                                    onExpand = onExpand,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                )
                                if (settings.showEpgInChannelList) {
                                    NowPlayingPanel(
                                        channelName = selectedStream?.name,
                                        epgState = epgState,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            HorizontalDivider()
                            ChannelList(
                                streams = streams,
                                iconUrl = viewModel::iconUrl,
                                selectedStreamId = selectedStream?.streamId,
                                favoriteIds = favoriteIds,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onSelect = onSelect,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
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
    selectedStreamId: String?,
    favoriteIds: Set<String>,
    onToggleFavorite: (LiveStream) -> Unit,
    onSelect: (LiveStream) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        items(streams, key = { it.streamId }) { stream ->
            val isSelected = stream.streamId == selectedStreamId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.background)
                    .tvFocusableClickable { onSelect(stream) }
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
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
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
            }
            HorizontalDivider()
        }
    }
}
