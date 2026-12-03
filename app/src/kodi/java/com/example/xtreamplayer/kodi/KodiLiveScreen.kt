package com.example.xtreamplayer.kodi

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.xtreamplayer.R
import com.example.xtreamplayer.data.local.AppSettingsState
import com.example.xtreamplayer.data.model.Category
import com.example.xtreamplayer.data.model.EpgListing
import com.example.xtreamplayer.data.model.LiveStream
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.PinGraceState
import com.example.xtreamplayer.ui.common.PinPromptDialog
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.decodeEpgText
import com.example.xtreamplayer.ui.common.favoritesCategory
import com.example.xtreamplayer.ui.common.rememberCategoryGate
import com.example.xtreamplayer.ui.common.isAdultStream
import com.example.xtreamplayer.ui.common.isFavoritesCategory
import com.example.xtreamplayer.ui.common.isRecentlyViewedCategory
import com.example.xtreamplayer.ui.common.isSearchCategory
import com.example.xtreamplayer.ui.common.isSyntheticFolder
import com.example.xtreamplayer.ui.common.recentlyViewedCategory
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.common.searchCategory
import com.example.xtreamplayer.ui.live.LiveViewModel
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapChannel
import com.example.xtreamplayer.ui.player.ZapState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

/** Kodi's PVR "Channels" window: groups, then the channel list with now/next on the side. */
@Composable
fun KodiLiveScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit,
    onOpenSearch: () -> Unit = {},
    onBack: () -> Unit
) {
    val settingsRepository = rememberSettingsRepository()
    val viewModel: LiveViewModel = viewModel(factory = ViewModelFactory { LiveViewModel(repository, settingsRepository) })
    val categoriesState by viewModel.categories.collectAsState()
    val streamsState by viewModel.streams.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val epgState by viewModel.epg.collectAsState()
    val settings by settingsRepository.settingsFlow.collectAsState(initial = AppSettingsState())

    val favoritesLabel = stringResource(R.string.nav_favorites)
    val recentLabel = stringResource(R.string.nav_recently_viewed)
    val wrongPin = stringResource(R.string.pin_wrong)
    var groupIndex by rememberSaveable { mutableIntStateOf(0) }
    var channelIndex by rememberSaveable { mutableIntStateOf(0) }
    var menuFor by remember { mutableStateOf<LiveStream?>(null) }
    var pendingChannel by remember { mutableStateOf<LiveStream?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val realCategories = (categoriesState as? UiState.Success)?.data
    val groups = remember(realCategories, favoritesLabel, recentLabel) {
        listOf(searchCategory("Buscar"), favoritesCategory(favoritesLabel), recentlyViewedCategory(recentLabel)) + realCategories.orEmpty()
    }
    val openGroup: (Category) -> Unit = { category ->
        channelIndex = 0
        when {
            category.isFavoritesCategory -> viewModel.selectFavorites(favoritesLabel)
            category.isRecentlyViewedCategory -> viewModel.selectRecentlyViewed(recentLabel)
            else -> viewModel.selectCategory(category)
        }
    }
    val categoryGate = rememberCategoryGate(realCategories, openGroup)
    val gate: (Category) -> Unit = { category ->
        if (category.isSearchCategory) onOpenSearch() else categoryGate(category)
    }
    val channels = (streamsState as? UiState.Success)?.data.orEmpty()

    BackHandler(enabled = selectedCategory != null) { viewModel.clearSelection() }

    val startChannel: (LiveStream) -> Unit = { stream ->
        ZapState.channels = channels.map { ZapChannel(it.name, viewModel.streamUrl(it)) }
        ZapState.currentIndex = channels.indexOfFirst { it.streamId == stream.streamId }
        AutoplayState.clear()
        viewModel.recordRecentlyViewed(stream)
        onPlay(stream.name, viewModel.streamUrl(stream))
    }
    val play: (LiveStream) -> Unit = { stream ->
        val synthetic = selectedCategory?.isSyntheticFolder == true
        if (synthetic && settings.pinEnabled && isAdultStream(stream.categoryId, stream.name) && !PinGraceState.isValid()) {
            pinError = null
            pendingChannel = stream
        } else {
            startChannel(stream)
        }
    }

    pendingChannel?.let { stream ->
        PinPromptDialog(
            title = stream.name,
            error = pinError,
            onSubmit = { pin ->
                scope.launch {
                    if (settingsRepository.verifyPin(pin)) {
                        PinGraceState.markVerified()
                        pendingChannel = null
                        startChannel(stream)
                    } else {
                        pinError = wrongPin
                    }
                }
            },
            onDismiss = { pendingChannel = null }
        )
    }

    menuFor?.let { stream ->
        val isFav = stream.streamId in favoriteIds
        KodiContextMenu(
            title = stream.name,
            options = listOf(
                KodiMenuOption("Ver canal") { play(stream) },
                KodiMenuOption(if (isFav) "Quitar de favoritos" else "Añadir a favoritos") { viewModel.toggleFavorite(stream) }
            ),
            onDismiss = { menuFor = null }
        )
    }

    if (selectedCategory == null) {
        KodiWindow(
            title = "TV",
            path = "Canales / Grupos",
            position = groupIndex,
            total = groups.size,
            hint = null,
            info = { CategoryInfo(groups.getOrNull(groupIndex)?.categoryName) }
        ) {
            KodiStateContent(categoriesState, onRetry = { viewModel.loadCategories(force = true) }) {
                KodiItemList(
                    items = groups,
                    listKey = "groups",
                    initialIndex = groupIndex,
                    onParent = onBack,
                    onFocusedIndex = { groupIndex = it }
                ) { category, _, requester, onFocused ->
                    KodiFolderRow(
                        label = category.categoryName,
                        icon = folderIcon(category),
                        focusRequester = requester,
                        onFocused = onFocused,
                        onClick = { gate(category) }
                    )
                }
            }
        }
        return
    }

    val focused = channels.getOrNull(channelIndex)
    // Debounced: scrolling through a list fires one EPG request per channel
    // otherwise, which some panels flood-block.
    LaunchedEffect(focused?.streamId, settings.showEpgInChannelList) {
        val id = focused?.streamId ?: return@LaunchedEffect
        if (!settings.showEpgInChannelList) return@LaunchedEffect
        delay(450)
        viewModel.loadEpg(id)
    }

    KodiWindow(
        title = "TV",
        path = "Canales / ${selectedCategory?.categoryName.orEmpty()}",
        position = channelIndex,
        total = channels.size,
        info = {
            focused?.let { ChannelInfo(it, viewModel.iconUrl(it.streamIcon), epgState, settings.showEpgInChannelList) }
        }
    ) {
        KodiStateContent(streamsState, onRetry = { selectedCategory?.let(openGroup) }) {
            if (channels.isEmpty()) {
                KodiEmpty("No hay canales en este grupo.")
                return@KodiStateContent
            }
            KodiItemList(
                items = channels,
                listKey = "channels:${selectedCategory?.categoryId}",
                initialIndex = channelIndex,
                onParent = { viewModel.clearSelection() },
                onFocusedIndex = { channelIndex = it }
            ) { stream, index, requester, onFocused ->
                KodiListRow(
                    label = stream.name,
                    number = (stream.num ?: (index + 1)).toString(),
                    imageUrl = viewModel.iconUrl(stream.streamIcon),
                    isFavorite = stream.streamId in favoriteIds,
                    focusRequester = requester,
                    onFocused = onFocused,
                    onContextMenu = { menuFor = stream },
                    onClick = { play(stream) }
                )
            }
        }
    }
}

@Composable
private fun ChannelInfo(stream: LiveStream, logoUrl: String?, epgState: UiState<List<EpgListing>>, showEpg: Boolean) {
    Spacer(Modifier.height(12.dp))
    AsyncImage(model = logoUrl, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(120.dp))
    Spacer(Modifier.height(12.dp))
    Text(stream.name, style = MaterialTheme.typography.headlineMedium, color = KodiColors.Text, maxLines = 2)
    if (!showEpg) return
    Spacer(Modifier.height(18.dp))
    val listings = (epgState as? UiState.Success)?.data.orEmpty()
    val now = listings.getOrNull(0)
    val next = listings.getOrNull(1)
    when {
        now != null -> {
            Text("Ahora", style = MaterialTheme.typography.labelLarge, color = KodiColors.Accent)
            Text(decodeEpgText(now.title), style = MaterialTheme.typography.titleMedium, color = KodiColors.Text, maxLines = 2)
            Text("${epgTime(now.start)} - ${epgTime(now.end)}", style = MaterialTheme.typography.bodySmall, color = KodiColors.TextMuted)
            epgProgress(now.start, now.end)?.let { fraction ->
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(4.dp).background(KodiColors.Divider)) {
                    Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(KodiColors.Accent))
                }
            }
            val description = decodeEpgText(now.description)
            if (description.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(description, style = MaterialTheme.typography.bodyMedium, color = KodiColors.TextMuted, maxLines = 5, overflow = TextOverflow.Ellipsis)
            }
            if (next != null) {
                Spacer(Modifier.height(14.dp))
                Text("A continuación", style = MaterialTheme.typography.labelLarge, color = KodiColors.Accent)
                Text(
                    "${epgTime(next.start)}  ${decodeEpgText(next.title)}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = KodiColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        epgState is UiState.Loading -> Text("Cargando guía…", style = MaterialTheme.typography.bodyMedium, color = KodiColors.TextMuted)
        else -> Text("Sin información de programación", style = MaterialTheme.typography.bodyMedium, color = KodiColors.TextMuted)
    }
}

private fun epgTime(raw: String?): String =
    if (raw.isNullOrBlank()) "--:--" else if (raw.length >= 16) raw.substring(11, 16) else raw

private fun epgProgress(start: String?, end: String?): Float? {
    val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    val s = runCatching { format.parse(start ?: return null)?.time }.getOrNull() ?: return null
    val e = runCatching { format.parse(end ?: return null)?.time }.getOrNull() ?: return null
    if (e <= s) return null
    return ((System.currentTimeMillis() - s).toFloat() / (e - s)).coerceIn(0f, 1f)
}
