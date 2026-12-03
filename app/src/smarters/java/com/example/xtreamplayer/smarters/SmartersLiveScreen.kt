package com.example.xtreamplayer.smarters

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.xtreamplayer.R
import com.example.xtreamplayer.data.local.AppSettingsState
import com.example.xtreamplayer.data.model.Category
import com.example.xtreamplayer.data.model.LiveStream
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.PinGraceState
import com.example.xtreamplayer.ui.common.PinPromptDialog
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.favoritesCategory
import com.example.xtreamplayer.ui.common.isAdultCategory
import com.example.xtreamplayer.ui.common.isAdultStream
import com.example.xtreamplayer.ui.common.isFavoritesCategory
import com.example.xtreamplayer.ui.common.isRecentlyViewedCategory
import com.example.xtreamplayer.ui.common.isSyntheticFolder
import com.example.xtreamplayer.ui.common.recentlyViewedCategory
import com.example.xtreamplayer.ui.common.rememberCategoryGate
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.live.LiveChannelPreview
import com.example.xtreamplayer.ui.live.LiveViewModel
import com.example.xtreamplayer.ui.live.NowPlayingPanel
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapChannel
import com.example.xtreamplayer.ui.player.ZapState
import kotlinx.coroutines.launch

/**
 * Smarters-style live TV: categories | channels | preview + EPG. On TV,
 * the first OK on a channel loads it in the preview, a second OK (or OK on
 * the preview) goes full screen — the same two-step the classic skin uses.
 * On narrow screens the preview column is dropped and OK plays directly.
 */
@Composable
fun SmartersLiveScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit,
    onBack: () -> Unit
) {
    val settingsRepository = rememberSettingsRepository()
    val viewModel: LiveViewModel = viewModel(factory = ViewModelFactory { LiveViewModel(repository, settingsRepository) })
    val categoriesState by viewModel.categories.collectAsState()
    val streamsState by viewModel.streams.collectAsState()
    val allChannels by viewModel.allChannels.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val epgState by viewModel.epg.collectAsState()
    val settings by settingsRepository.settingsFlow.collectAsState(initial = AppSettingsState())
    val favoritesLabel = stringResource(R.string.nav_favorites)
    val recentLabel = stringResource(R.string.nav_recently_viewed)
    val wrongPin = stringResource(R.string.pin_wrong)
    val compact = isSmartersCompact()
    val scope = rememberCoroutineScope()

    var filter by rememberSaveable { mutableStateOf("") }
    var previewId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingChannel by remember { mutableStateOf<Pair<LiveStream, Boolean>?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    // Narrow screens: categories first, then the channel list on its own.
    var compactShowChannels by rememberSaveable { mutableStateOf(false) }

    val real = (categoriesState as? UiState.Success)?.data
    val folders = remember(real, favoritesLabel, recentLabel) {
        listOf(favoritesCategory(favoritesLabel), recentlyViewedCategory(recentLabel)) + real.orEmpty()
    }
    val open: (Category) -> Unit = { category ->
        previewId = null
        compactShowChannels = true
        when {
            category.isFavoritesCategory -> viewModel.selectFavorites(favoritesLabel)
            category.isRecentlyViewedCategory -> viewModel.selectRecentlyViewed(recentLabel)
            else -> viewModel.selectCategory(category)
        }
    }
    val gate = rememberCategoryGate(real, open)
    LaunchedEffect(real) {
        if (selectedCategory == null && !compact) real?.firstOrNull { !isAdultCategory(it.categoryName) }?.let(open)
    }
    BackHandler(enabled = compact && compactShowChannels) { compactShowChannels = false }

    val channels = (streamsState as? UiState.Success)?.data.orEmpty()
    // A non-blank filter searches every channel in every category, not just whichever
    // folder happens to be open — loaded once, lazily, the first time it's needed.
    LaunchedEffect(filter.isNotBlank()) { if (filter.isNotBlank()) viewModel.loadAllChannelsIfNeeded() }
    val searching = filter.isNotBlank()
    val shown = remember(channels, allChannels, filter) {
        if (filter.isBlank()) channels else allChannels.filter { it.name.contains(filter.trim(), ignoreCase = true) }
    }
    val preview = channels.firstOrNull { it.streamId == previewId } ?: allChannels.firstOrNull { it.streamId == previewId }
    LaunchedEffect(previewId) { previewId?.let { viewModel.loadEpg(it) } }

    val goFullScreen: (LiveStream) -> Unit = { stream ->
        val zapSource = if (searching) allChannels else channels
        ZapState.channels = zapSource.map { ZapChannel(it.name, viewModel.streamUrl(it)) }
        ZapState.currentIndex = zapSource.indexOfFirst { it.streamId == stream.streamId }
        AutoplayState.clear()
        viewModel.recordRecentlyViewed(stream)
        onPlay(stream.name, viewModel.streamUrl(stream))
    }
    // fullScreen=false just loads the preview.
    val proceed: (LiveStream, Boolean) -> Unit = { stream, fullScreen ->
        if (fullScreen) goFullScreen(stream) else previewId = stream.streamId
    }
    val select: (LiveStream) -> Unit = { stream ->
        val fullScreen = compact || stream.streamId == previewId
        // Searching mixes channels from every category (including adult ones), same as the
        // synthetic Favorites/Recently-viewed folders — gate per item rather than relying on
        // whatever real category happens to still be "selected" underneath.
        val needsPin = (searching || selectedCategory?.isSyntheticFolder == true) && settings.pinEnabled &&
            isAdultStream(stream.categoryId, stream.name) && !PinGraceState.isValid()
        if (needsPin) {
            pinError = null
            pendingChannel = stream to fullScreen
        } else {
            proceed(stream, fullScreen)
        }
    }

    pendingChannel?.let { (stream, fullScreen) ->
        PinPromptDialog(
            title = stream.name,
            error = pinError,
            onSubmit = { pin ->
                scope.launch {
                    if (settingsRepository.verifyPin(pin)) {
                        PinGraceState.markVerified()
                        pendingChannel = null
                        proceed(stream, fullScreen)
                    } else {
                        pinError = wrongPin
                    }
                }
            },
            onDismiss = { pendingChannel = null }
        )
    }

    SmartersBackground {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            SmartersTopBar(
                "TV en vivo",
                onBack = if (compact && compactShowChannels) ({ compactShowChannels = false }) else onBack,
                filter = filter,
                onFilterChange = { filter = it }
            )
            SmartersStateContent(categoriesState, onRetry = { viewModel.loadCategories(force = true) }) {
                Row(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!compact || !compactShowChannels) {
                        CategoryColumn(
                            folders = folders,
                            selectedId = selectedCategory?.categoryId,
                            onSelect = gate,
                            modifier = if (compact) Modifier.fillMaxSize() else Modifier.width(250.dp).fillMaxHeight()
                        )
                    }
                    if (!compact || compactShowChannels) {
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(SmartersColors.Panel, RoundedCornerShape(12.dp))
                        ) {
                            SmartersStateContent(streamsState, onRetry = { selectedCategory?.let(open) }) {
                                if (shown.isEmpty()) {
                                    SmartersEmpty(if (filter.isBlank()) "No hay canales en esta categoría." else "Sin resultados para \"$filter\".")
                                } else {
                                    ChannelColumn(
                                        channels = shown,
                                        iconUrl = viewModel::iconUrl,
                                        previewId = previewId,
                                        favoriteIds = favoriteIds,
                                        onSelect = select,
                                        onToggleFavorite = viewModel::toggleFavorite
                                    )
                                }
                            }
                        }
                    }
                    if (!compact) {
                        Column(Modifier.weight(1.15f).fillMaxHeight()) {
                            LiveChannelPreview(
                                streamUrl = preview?.let { viewModel.streamUrl(it) },
                                channelName = preview?.name,
                                iconUrl = viewModel.iconUrl(preview?.streamIcon),
                                onExpand = { preview?.let(goFullScreen) },
                                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                            )
                            Spacer(Modifier.height(10.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .background(SmartersColors.Panel, RoundedCornerShape(12.dp))
                                    .padding(6.dp)
                            ) {
                                if (preview == null) {
                                    Text(
                                        "Seleccioná un canal para verlo aquí. Pulsalo otra vez para pantalla completa.",
                                        color = SmartersColors.TextMuted,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                } else if (settings.showEpgInChannelList) {
                                    NowPlayingPanel(channelName = preview.name, epgState = epgState, modifier = Modifier.fillMaxWidth())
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
private fun CategoryColumn(folders: List<Category>, selectedId: String?, onSelect: (Category) -> Unit, modifier: Modifier) {
    val requester = remember { FocusRequester() }
    val target = folders.indexOfFirst { it.categoryId == selectedId }.coerceAtLeast(0)
    LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }
    LazyColumn(
        modifier.background(SmartersColors.Panel, RoundedCornerShape(12.dp)),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        itemsIndexed(folders) { index, category ->
            SmartersCategoryRow(
                label = category.categoryName,
                selected = category.categoryId == selectedId,
                icon = categoryIcon(category),
                focusRequester = if (index == target) requester else null,
                onClick = { onSelect(category) }
            )
        }
    }
}

@Composable
private fun ChannelColumn(
    channels: List<LiveStream>,
    iconUrl: (String?) -> String?,
    previewId: String?,
    favoriteIds: Set<String>,
    onSelect: (LiveStream) -> Unit,
    onToggleFavorite: (LiveStream) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
        itemsIndexed(channels) { index, stream ->
            val isPreview = stream.streamId == previewId
            val shape = RoundedCornerShape(8.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .smartersFocusable(
                        shape = shape,
                        zoom = 1.02f,
                        focusedFill = Color.White.copy(alpha = 0.10f),
                        onLongClick = { onToggleFavorite(stream) },
                        onClick = { onSelect(stream) }
                    )
                    .then(if (isPreview) Modifier.background(SmartersColors.Accent.copy(alpha = 0.22f), shape) else Modifier)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "${stream.num ?: index + 1}",
                    color = SmartersColors.TextFaint,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.width(34.dp)
                )
                Box(
                    Modifier.size(width = 54.dp, height = 36.dp).background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(model = iconUrl(stream.streamIcon), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(46.dp, 30.dp))
                }
                Text(
                    stream.name,
                    color = if (isPreview) SmartersColors.Accent else SmartersColors.Text,
                    fontWeight = if (isPreview) FontWeight.Bold else FontWeight.Normal,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (stream.streamId in favoriteIds) {
                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = SmartersColors.Heart, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
