package com.example.xtreamplayer.kodi

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xtreamplayer.data.local.FavoriteItem
import com.example.xtreamplayer.data.local.FavoriteType
import com.example.xtreamplayer.data.local.RecentType
import com.example.xtreamplayer.data.local.RecentlyViewed
import com.example.xtreamplayer.data.local.WatchProgress
import com.example.xtreamplayer.data.local.WatchType
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.PinGraceState
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.dashboard.DashboardViewModel
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.MiniPlayerState
import com.example.xtreamplayer.ui.player.ZapState
import kotlinx.coroutines.launch

enum class KodiSection(val label: String, val icon: ImageVector) {
    LIVE("TV", Icons.Filled.LiveTv),
    GUIDE("Guía", Icons.Filled.CalendarViewWeek),
    MOVIES("Películas", Icons.Filled.Movie),
    SERIES("Series", Icons.Filled.VideoLibrary),
    FAVORITES("Favoritos", Icons.Filled.Star),
    SEARCH("Buscar", Icons.Filled.Search),
    SETTINGS("Ajustes", Icons.Filled.Settings)
}

/** One widget tile on the home screen, whatever it points at. */
private data class HomeTile(
    val key: String,
    val title: String,
    val imageUrl: String?,
    val isChannel: Boolean = false,
    val progress: Float? = null,
    val onClick: () -> Unit
)

private data class HomeWidget(val title: String, val tiles: List<HomeTile>)

/**
 * Estuary's home: the big main menu down the left, and on the right the
 * widgets (rows of artwork) belonging to whichever menu entry is focused.
 */
@Composable
fun KodiHomeScreen(
    repository: XtreamRepository,
    onOpenSection: (KodiSection) -> Unit,
    onPlay: (title: String, url: String) -> Unit,
    onOpenMovie: (movieId: String, title: String, categoryId: String?) -> Unit,
    onOpenSeries: (seriesId: String, title: String, categoryId: String?) -> Unit,
    onLoggedOut: () -> Unit
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    val settingsRepository = rememberSettingsRepository()
    val viewModel: DashboardViewModel = viewModel(factory = ViewModelFactory { DashboardViewModel(repository, settingsRepository) })
    val favorites by viewModel.favorites.collectAsState()
    val continueWatching by viewModel.continueWatching.collectAsState()
    val recentMovies by viewModel.recentMovies.collectAsState()
    val recentSeries by viewModel.recentSeries.collectAsState()
    val recentlyViewed by repository.recentlyViewedFlow().collectAsState(initial = emptyList())
    val gatedPlay = rememberGatedPlay(onPlay)
    val scope = rememberCoroutineScope()
    val activity = LocalContext.current as? Activity

    var current by rememberSaveable { mutableStateOf(KodiSection.LIVE) }
    // Coming back from a section puts the cursor on that section's entry.
    val initialSection = remember { current }
    var fanart by remember { mutableStateOf<String?>(null) }
    var showPowerMenu by remember { mutableStateOf(false) }
    val firstMenuItem = remember { FocusRequester() }

    LaunchedEffect(Unit) { runCatching { firstMenuItem.requestFocus() } }

    if (showPowerMenu) {
        KodiContextMenu(
            title = "Opciones de energía",
            options = listOf(
                KodiMenuOption("Cerrar sesión") {
                    scope.launch {
                        repository.logout()
                        PinGraceState.clear()
                        MiniPlayerState.clear()
                        onLoggedOut()
                    }
                },
                KodiMenuOption("Salir") { activity?.finish() }
            ),
            onDismiss = { showPowerMenu = false }
        )
    }

    fun playLive(id: String, name: String, categoryId: String?, iconPath: String?) {
        scope.launch {
            repository.recordRecentlyViewed(RecentlyViewed(RecentType.LIVE, id, name, iconPath, categoryId = categoryId))
        }
        gatedPlay(categoryId, name, repository.liveStreamUrl(id))
    }

    fun progressTile(p: WatchProgress) = HomeTile(
        key = "cw:${p.type}:${p.id}",
        title = p.title,
        imageUrl = viewModel.iconUrl(p.iconPath),
        progress = if (p.durationMs > 0) p.positionMs.toFloat() / p.durationMs else null,
        onClick = { gatedPlay(p.categoryId, p.title, viewModel.resumeUrl(p)) }
    )

    fun favoriteTile(f: FavoriteItem) = HomeTile(
        key = "fav:${f.type}:${f.id}",
        title = f.name,
        imageUrl = viewModel.iconUrl(f.iconPath),
        isChannel = f.type == FavoriteType.LIVE,
        onClick = {
            when (f.type) {
                FavoriteType.LIVE -> playLive(f.id, f.name, f.categoryId, f.iconPath)
                FavoriteType.VOD -> onOpenMovie(f.id, f.name, f.categoryId)
                FavoriteType.SERIES -> onOpenSeries(f.id, f.name, f.categoryId)
            }
        }
    )

    val widgets: List<HomeWidget> = when (current) {
        KodiSection.LIVE -> listOf(
            HomeWidget("Canales favoritos", favorites.filter { it.type == FavoriteType.LIVE }.map(::favoriteTile)),
            HomeWidget("Vistos recientemente", recentlyViewed.filter { it.type == RecentType.LIVE }.map { r ->
                HomeTile("rv:${r.id}", r.name, viewModel.iconUrl(r.iconPath), isChannel = true) {
                    playLive(r.id, r.name, r.categoryId, r.iconPath)
                }
            })
        )
        KodiSection.MOVIES -> listOf(
            HomeWidget("Continuar viendo", continueWatching.filter { it.type == WatchType.VOD }.map(::progressTile)),
            HomeWidget("Películas añadidas recientemente", (recentMovies as? UiState.Success)?.data.orEmpty().map { m ->
                HomeTile("rm:${m.streamId}", m.name, viewModel.iconUrl(m.streamIcon)) { onOpenMovie(m.streamId, m.name, m.categoryId) }
            }),
            HomeWidget("Películas favoritas", favorites.filter { it.type == FavoriteType.VOD }.map(::favoriteTile))
        )
        KodiSection.SERIES -> listOf(
            HomeWidget("Episodios en curso", continueWatching.filter { it.type == WatchType.EPISODE }.map(::progressTile)),
            HomeWidget("Series añadidas recientemente", (recentSeries as? UiState.Success)?.data.orEmpty().map { s ->
                HomeTile("rs:${s.seriesId}", s.name, viewModel.iconUrl(s.cover)) { onOpenSeries(s.seriesId, s.name, s.categoryId) }
            }),
            HomeWidget("Series favoritas", favorites.filter { it.type == FavoriteType.SERIES }.map(::favoriteTile))
        )
        KodiSection.FAVORITES -> listOf(HomeWidget("Favoritos", favorites.map(::favoriteTile)))
        else -> emptyList()
    }.filter { it.tiles.isNotEmpty() }

    val sectionHint = when (current) {
        KodiSection.LIVE -> "Canales en vivo organizados por grupos."
        KodiSection.GUIDE -> "Guía de programación (EPG) de todos los canales."
        KodiSection.MOVIES -> if (recentMovies is UiState.Loading) "Cargando biblioteca…" else "Tu videoteca de películas."
        KodiSection.SERIES -> if (recentSeries is UiState.Loading) "Cargando biblioteca…" else "Tus series por temporadas y episodios."
        KodiSection.FAVORITES -> "Mantené pulsado cualquier elemento (o tecla MENÚ) para añadirlo a favoritos."
        KodiSection.SEARCH -> "Buscar en canales, películas y series."
        KodiSection.SETTINGS -> "Apariencia, reproducción, control parental, datos."
    }

    val compact = isKodiCompact()
    KodiBackground(fanartUrl = fanart) {
        Row(Modifier.fillMaxSize().systemBarsPadding()) {
            // --- Main menu ---
            Column(
                Modifier
                    .then(if (compact) Modifier.weight(1f) else Modifier.width(300.dp))
                    .fillMaxHeight()
                    .background(KodiColors.Panel)
                    .padding(vertical = 24.dp)
            ) {
                Row(Modifier.padding(horizontal = 28.dp), verticalAlignment = Alignment.Bottom) {
                    Text("NXP", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = KodiColors.Text)
                    Text("  v2", style = MaterialTheme.typography.bodyMedium, color = KodiColors.Accent)
                }
                Spacer(Modifier.height(28.dp))
                LazyColumn(Modifier.weight(1f)) {
                    items(KodiSection.entries) { section ->
                        HomeMenuItem(
                            section = section,
                            isCurrent = section == current,
                            focusRequester = if (section == initialSection) firstMenuItem else null,
                            onFocused = { current = section; fanart = null },
                            onClick = { onOpenSection(section) }
                        )
                    }
                }
                Row(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .kodiFocusable(shape = RoundedCornerShape(3.dp)) { showPowerMenu = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = "Energía", tint = KodiColors.Text, modifier = Modifier.size(26.dp))
                }
            }

            // --- Widgets for the focused menu entry ---
            if (!compact) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 18.dp)) {
                        KodiClock(Modifier.align(Alignment.TopEnd))
                    }
                    if (widgets.isEmpty()) {
                        Column(Modifier.padding(horizontal = 40.dp, vertical = 30.dp)) {
                            Text(current.label, style = MaterialTheme.typography.displaySmall, color = KodiColors.Text)
                            Spacer(Modifier.height(8.dp))
                            Text(sectionHint, style = MaterialTheme.typography.bodyLarge, color = KodiColors.TextMuted)
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                            items(widgets, key = { it.title }) { widget ->
                                WidgetRow(widget, onFocusedArt = { fanart = it })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMenuItem(
    section: KodiSection,
    isCurrent: Boolean,
    focusRequester: FocusRequester?,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .kodiFocusable(onFocused = onFocused, onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Icon(section.icon, contentDescription = null, tint = KodiColors.Text, modifier = Modifier.size(30.dp))
        Text(
            section.label,
            fontSize = 26.sp,
            fontWeight = if (isCurrent) FontWeight.Medium else FontWeight.Light,
            color = KodiColors.Text
        )
    }
}

@Composable
private fun WidgetRow(widget: HomeWidget, onFocusedArt: (String?) -> Unit) {
    Column(Modifier.padding(top = 10.dp)) {
        Text(
            widget.title,
            style = MaterialTheme.typography.titleMedium,
            color = KodiColors.Text,
            modifier = Modifier.padding(start = 40.dp, bottom = 10.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(widget.tiles, key = { it.key }) { tile ->
                KodiPoster(
                    title = tile.title,
                    imageUrl = tile.imageUrl,
                    aspectRatio = if (tile.isChannel) 16f / 10f else 2f / 3f,
                    contentScale = if (tile.isChannel) ContentScale.Fit else ContentScale.Crop,
                    progress = tile.progress,
                    onFocused = { onFocusedArt(tile.imageUrl.takeUnless { tile.isChannel }) },
                    onClick = tile.onClick,
                    modifier = Modifier.width(if (tile.isChannel) 180.dp else 130.dp)
                )
            }
        }
    }
}
