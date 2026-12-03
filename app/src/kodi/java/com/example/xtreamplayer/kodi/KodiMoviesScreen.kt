package com.example.xtreamplayer.kodi

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.xtreamplayer.R
import com.example.xtreamplayer.data.model.Category
import com.example.xtreamplayer.data.model.VodStream
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.favoritesCategory
import com.example.xtreamplayer.ui.common.rememberCategoryGate
import com.example.xtreamplayer.ui.common.isFavoritesCategory
import com.example.xtreamplayer.ui.common.isRecentlyViewedCategory
import com.example.xtreamplayer.ui.common.isSearchCategory
import com.example.xtreamplayer.ui.common.recentlyViewedCategory
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.common.searchCategory
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState
import com.example.xtreamplayer.ui.vod.VodViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun KodiMoviesScreen(
    repository: XtreamRepository,
    onOpenMovie: (movieId: String, title: String, categoryId: String?) -> Unit,
    onOpenSearch: () -> Unit = {},
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    val settingsRepository = rememberSettingsRepository()
    val viewModel: VodViewModel = viewModel(factory = ViewModelFactory { VodViewModel(repository, settingsRepository) })
    val categoriesState by viewModel.categories.collectAsState()
    val streamsState by viewModel.streams.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()

    val favoritesLabel = stringResource(R.string.nav_favorites)
    val recentLabel = stringResource(R.string.nav_recently_viewed)
    var viewMode by rememberSaveable { mutableStateOf(KodiViewMode.LIST) }
    var categoryIndex by rememberSaveable { mutableIntStateOf(0) }
    var movieIndex by rememberSaveable { mutableIntStateOf(0) }
    var menuFor by remember { mutableStateOf<VodStream?>(null) }

    val realCategories = (categoriesState as? UiState.Success)?.data
    val folders = remember(realCategories, favoritesLabel, recentLabel) {
        listOf(searchCategory("Buscar"), favoritesCategory(favoritesLabel), recentlyViewedCategory(recentLabel)) + realCategories.orEmpty()
    }
    val openCategory: (Category) -> Unit = { category ->
        movieIndex = 0
        when {
            category.isFavoritesCategory -> viewModel.selectFavorites(favoritesLabel)
            category.isRecentlyViewedCategory -> viewModel.selectRecentlyViewed(recentLabel)
            else -> viewModel.selectCategory(category)
        }
    }
    val categoryGate = rememberCategoryGate(realCategories, openCategory)
    val gate: (Category) -> Unit = { category ->
        if (category.isSearchCategory) onOpenSearch() else categoryGate(category)
    }

    BackHandler(enabled = selectedCategory != null) { viewModel.clearCategorySelection() }

    menuFor?.let { movie ->
        val isFav = movie.streamId in favoriteIds
        KodiContextMenu(
            title = movie.name,
            options = listOf(
                KodiMenuOption("Información") { onOpenMovie(movie.streamId, movie.name, movie.categoryId) },
                KodiMenuOption(if (isFav) "Quitar de favoritos" else "Añadir a favoritos") { viewModel.toggleFavorite(movie) },
                KodiMenuOption("Vista: ${if (viewMode == KodiViewMode.LIST) KodiViewMode.WALL.label else KodiViewMode.LIST.label}") {
                    viewMode = if (viewMode == KodiViewMode.LIST) KodiViewMode.WALL else KodiViewMode.LIST
                }
            ),
            onDismiss = { menuFor = null }
        )
    }

    if (selectedCategory == null) {
        KodiWindow(
            title = "Películas",
            path = "Películas / Géneros",
            position = categoryIndex,
            total = folders.size,
            hint = null,
            info = { CategoryInfo(folders.getOrNull(categoryIndex)?.categoryName) }
        ) {
            KodiStateContent(categoriesState, onRetry = { viewModel.loadCategories(force = true) }) {
                KodiItemList(
                    items = folders,
                    listKey = "cats",
                    initialIndex = categoryIndex,
                    onParent = onBack,
                    onFocusedIndex = { categoryIndex = it }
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

    val movies = (streamsState as? UiState.Success)?.data.orEmpty()
    val focused = movies.getOrNull(movieIndex)
    KodiWindow(
        title = "Películas",
        path = "Películas / ${selectedCategory?.categoryName.orEmpty()}",
        fanartUrl = focused?.let { viewModel.iconUrl(it.streamIcon) },
        position = movieIndex,
        total = movies.size,
        info = if (viewMode == KodiViewMode.LIST) {
            { focused?.let { MovieListInfo(it, viewModel.iconUrl(it.streamIcon)) } }
        } else null
    ) {
        KodiStateContent(streamsState, onRetry = { selectedCategory?.let(openCategory) }) {
            if (movies.isEmpty()) {
                KodiEmpty("Esta carpeta está vacía.")
                return@KodiStateContent
            }
            val open: (VodStream) -> Unit = { onOpenMovie(it.streamId, it.name, it.categoryId) }
            if (viewMode == KodiViewMode.LIST) {
                KodiItemList(
                    items = movies,
                    listKey = "movies:${selectedCategory?.categoryId}:list",
                    initialIndex = movieIndex,
                    onParent = { viewModel.clearCategorySelection() },
                    onFocusedIndex = { movieIndex = it }
                ) { movie, _, requester, onFocused ->
                    KodiListRow(
                        label = movie.name,
                        label2 = movie.rating?.toDoubleOrNull()?.takeIf { it > 0 }?.let { "%.1f".format(it) },
                        isFavorite = movie.streamId in favoriteIds,
                        focusRequester = requester,
                        onFocused = onFocused,
                        onContextMenu = { menuFor = movie },
                        onClick = { open(movie) }
                    )
                }
            } else {
                KodiItemGrid(
                    items = movies,
                    listKey = "movies:${selectedCategory?.categoryId}:wall",
                    initialIndex = movieIndex,
                    onParent = { viewModel.clearCategorySelection() },
                    onFocusedIndex = { movieIndex = it }
                ) { movie, _, requester, onFocused ->
                    KodiPoster(
                        title = movie.name,
                        imageUrl = viewModel.iconUrl(movie.streamIcon),
                        isFavorite = movie.streamId in favoriteIds,
                        focusRequester = requester,
                        onFocused = onFocused,
                        onContextMenu = { menuFor = movie },
                        onClick = { open(movie) }
                    )
                }
            }
        }
    }
}

internal fun folderIcon(category: Category) = when {
    category.isSearchCategory -> Icons.Filled.Search
    category.isFavoritesCategory -> Icons.Filled.Star
    category.isRecentlyViewedCategory -> Icons.Filled.History
    else -> Icons.Filled.Folder
}

@Composable
internal fun CategoryInfo(name: String?) {
    if (name == null) return
    Spacer(Modifier.height(40.dp))
    Text(name, style = MaterialTheme.typography.displaySmall, color = KodiColors.Text)
    Spacer(Modifier.height(8.dp))
    Text("Carpeta", style = MaterialTheme.typography.bodyLarge, color = KodiColors.TextMuted)
}

@Composable
private fun MovieListInfo(movie: VodStream, posterUrl: String?) {
    AsyncImage(
        model = posterUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .width(200.dp)
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(4.dp))
    )
    Spacer(Modifier.height(16.dp))
    Text(movie.name, style = MaterialTheme.typography.titleLarge, color = KodiColors.Text, maxLines = 2)
    movie.rating?.toDoubleOrNull()?.takeIf { it > 0 }?.let {
        Text("Valoración: %.1f".format(it), style = MaterialTheme.typography.bodyMedium, color = KodiColors.Accent)
    }
    movie.added?.toLongOrNull()?.let {
        Text(
            "Añadida: " + SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(it * 1000)),
            style = MaterialTheme.typography.bodyMedium,
            color = KodiColors.TextMuted
        )
    }
    Spacer(Modifier.fillMaxWidth())
}
