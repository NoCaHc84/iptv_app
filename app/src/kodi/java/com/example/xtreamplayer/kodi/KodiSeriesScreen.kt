package com.example.xtreamplayer.kodi

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.xtreamplayer.R
import com.example.xtreamplayer.data.model.Category
import com.example.xtreamplayer.data.model.Series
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
import com.example.xtreamplayer.ui.series.SeriesViewModel

@Composable
fun KodiSeriesScreen(
    repository: XtreamRepository,
    onOpenSeries: (seriesId: String, title: String, categoryId: String?) -> Unit,
    onOpenSearch: () -> Unit = {},
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    val settingsRepository = rememberSettingsRepository()
    val viewModel: SeriesViewModel = viewModel(factory = ViewModelFactory { SeriesViewModel(repository, settingsRepository) })
    val categoriesState by viewModel.categories.collectAsState()
    val seriesState by viewModel.seriesList.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()

    val favoritesLabel = stringResource(R.string.nav_favorites)
    val recentLabel = stringResource(R.string.nav_recently_viewed)
    var viewMode by rememberSaveable { mutableStateOf(KodiViewMode.LIST) }
    var categoryIndex by rememberSaveable { mutableIntStateOf(0) }
    var seriesIndex by rememberSaveable { mutableIntStateOf(0) }
    var menuFor by remember { mutableStateOf<Series?>(null) }

    val realCategories = (categoriesState as? UiState.Success)?.data
    val folders = remember(realCategories, favoritesLabel, recentLabel) {
        listOf(searchCategory("Buscar"), favoritesCategory(favoritesLabel), recentlyViewedCategory(recentLabel)) + realCategories.orEmpty()
    }
    val openCategory: (Category) -> Unit = { category ->
        seriesIndex = 0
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

    menuFor?.let { series ->
        val isFav = series.seriesId in favoriteIds
        KodiContextMenu(
            title = series.name,
            options = listOf(
                KodiMenuOption("Temporadas") { onOpenSeries(series.seriesId, series.name, series.categoryId) },
                KodiMenuOption(if (isFav) "Quitar de favoritos" else "Añadir a favoritos") { viewModel.toggleFavorite(series) },
                KodiMenuOption("Vista: ${if (viewMode == KodiViewMode.LIST) KodiViewMode.WALL.label else KodiViewMode.LIST.label}") {
                    viewMode = if (viewMode == KodiViewMode.LIST) KodiViewMode.WALL else KodiViewMode.LIST
                }
            ),
            onDismiss = { menuFor = null }
        )
    }

    if (selectedCategory == null) {
        KodiWindow(
            title = "Series",
            path = "Series / Géneros",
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

    val seriesList = (seriesState as? UiState.Success)?.data.orEmpty()
    val focused = seriesList.getOrNull(seriesIndex)
    KodiWindow(
        title = "Series",
        path = "Series / ${selectedCategory?.categoryName.orEmpty()}",
        fanartUrl = focused?.let { viewModel.iconUrl(it.cover) },
        position = seriesIndex,
        total = seriesList.size,
        info = if (viewMode == KodiViewMode.LIST) {
            { focused?.let { SeriesListInfo(it, viewModel.iconUrl(it.cover)) } }
        } else null
    ) {
        KodiStateContent(seriesState, onRetry = { selectedCategory?.let(openCategory) }) {
            if (seriesList.isEmpty()) {
                KodiEmpty("Esta carpeta está vacía.")
                return@KodiStateContent
            }
            val open: (Series) -> Unit = { onOpenSeries(it.seriesId, it.name, it.categoryId) }
            if (viewMode == KodiViewMode.LIST) {
                KodiItemList(
                    items = seriesList,
                    listKey = "series:${selectedCategory?.categoryId}:list",
                    initialIndex = seriesIndex,
                    onParent = { viewModel.clearCategorySelection() },
                    onFocusedIndex = { seriesIndex = it }
                ) { series, _, requester, onFocused ->
                    KodiListRow(
                        label = series.name,
                        label2 = series.releaseDate?.take(4),
                        isFavorite = series.seriesId in favoriteIds,
                        focusRequester = requester,
                        onFocused = onFocused,
                        onContextMenu = { menuFor = series },
                        onClick = { open(series) }
                    )
                }
            } else {
                KodiItemGrid(
                    items = seriesList,
                    listKey = "series:${selectedCategory?.categoryId}:wall",
                    initialIndex = seriesIndex,
                    onParent = { viewModel.clearCategorySelection() },
                    onFocusedIndex = { seriesIndex = it }
                ) { series, _, requester, onFocused ->
                    KodiPoster(
                        title = series.name,
                        imageUrl = viewModel.iconUrl(series.cover),
                        isFavorite = series.seriesId in favoriteIds,
                        focusRequester = requester,
                        onFocused = onFocused,
                        onContextMenu = { menuFor = series },
                        onClick = { open(series) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SeriesListInfo(series: Series, posterUrl: String?) {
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
    Text(series.name, style = MaterialTheme.typography.titleLarge, color = KodiColors.Text, maxLines = 2)
    series.rating?.toDoubleOrNull()?.takeIf { it > 0 }?.let {
        Text("Valoración: %.1f".format(it), style = MaterialTheme.typography.bodyMedium, color = KodiColors.Accent)
    }
    if (!series.plot.isNullOrBlank()) {
        Spacer(Modifier.height(10.dp))
        Text(
            series.plot,
            style = MaterialTheme.typography.bodyMedium,
            color = KodiColors.TextMuted,
            maxLines = 8,
            overflow = TextOverflow.Ellipsis
        )
    }
}
