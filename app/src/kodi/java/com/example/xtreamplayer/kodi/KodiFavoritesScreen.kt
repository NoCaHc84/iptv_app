package com.example.xtreamplayer.kodi

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.xtreamplayer.data.local.FavoriteItem
import com.example.xtreamplayer.data.local.FavoriteType
import com.example.xtreamplayer.data.local.RecentType
import com.example.xtreamplayer.data.local.RecentlyViewed
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.rememberGatedPlay
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState
import kotlinx.coroutines.launch

internal fun FavoriteType.kodiLabel() = when (this) {
    FavoriteType.LIVE -> "Canal"
    FavoriteType.VOD -> "Película"
    FavoriteType.SERIES -> "Serie"
}

@Composable
fun KodiFavoritesScreen(
    repository: XtreamRepository,
    onPlay: (title: String, url: String) -> Unit,
    onOpenMovie: (movieId: String, title: String, categoryId: String?) -> Unit,
    onOpenSeries: (seriesId: String, title: String, categoryId: String?) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    // Straight from the repository: DashboardViewModel would also pull the
    // whole VOD + series catalogs on init, which this window never shows.
    val favorites by repository.favoritesFlow().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val gatedPlay = rememberGatedPlay(onPlay)
    var index by rememberSaveable { mutableIntStateOf(0) }
    var menuFor by remember { mutableStateOf<FavoriteItem?>(null) }

    val sorted = remember(favorites) { favorites.sortedWith(compareBy({ it.type.ordinal }, { it.name.lowercase() })) }
    val open: (FavoriteItem) -> Unit = { favorite ->
        when (favorite.type) {
            FavoriteType.VOD -> onOpenMovie(favorite.id, favorite.name, favorite.categoryId)
            FavoriteType.SERIES -> onOpenSeries(favorite.id, favorite.name, favorite.categoryId)
            FavoriteType.LIVE -> {
                scope.launch {
                    repository.recordRecentlyViewed(
                        RecentlyViewed(RecentType.LIVE, favorite.id, favorite.name, favorite.iconPath, categoryId = favorite.categoryId)
                    )
                }
                gatedPlay(favorite.categoryId, favorite.name, repository.liveStreamUrl(favorite.id))
            }
        }
    }

    menuFor?.let { favorite ->
        KodiContextMenu(
            title = favorite.name,
            options = listOf(
                KodiMenuOption("Abrir") { open(favorite) },
                KodiMenuOption("Quitar de favoritos") { scope.launch { repository.toggleFavorite(favorite) } }
            ),
            onDismiss = { menuFor = null }
        )
    }

    val focused = sorted.getOrNull(index)
    KodiWindow(
        title = "Favoritos",
        path = "Favoritos",
        fanartUrl = focused?.takeIf { it.type != FavoriteType.LIVE }?.let { repository.streamIconUrl(it.iconPath) },
        position = index,
        total = sorted.size,
        info = {
            focused?.let {
                AsyncImage(
                    model = repository.streamIconUrl(it.iconPath),
                    contentDescription = null,
                    contentScale = if (it.type == FavoriteType.LIVE) ContentScale.Fit else ContentScale.Crop,
                    modifier = Modifier.width(200.dp).aspectRatio(if (it.type == FavoriteType.LIVE) 1f else 2f / 3f).clip(RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.height(14.dp))
                Text(it.name, style = MaterialTheme.typography.titleLarge, color = KodiColors.Text, maxLines = 2)
                Text(it.type.kodiLabel(), style = MaterialTheme.typography.bodyMedium, color = KodiColors.Accent)
            }
        }
    ) {
        if (sorted.isEmpty()) {
            KodiEmpty("Aún no tenés favoritos. Mantené pulsado un canal, película o serie (o tecla MENÚ) para añadirlo.")
        } else {
            KodiItemList(
                items = sorted,
                listKey = "favorites",
                initialIndex = index,
                onParent = onBack,
                onFocusedIndex = { index = it }
            ) { favorite, _, requester, onFocused ->
                KodiListRow(
                    label = favorite.name,
                    label2 = favorite.type.kodiLabel(),
                    imageUrl = repository.streamIconUrl(favorite.iconPath),
                    focusRequester = requester,
                    onFocused = onFocused,
                    onContextMenu = { menuFor = favorite },
                    onClick = { open(favorite) }
                )
            }
        }
    }
}
