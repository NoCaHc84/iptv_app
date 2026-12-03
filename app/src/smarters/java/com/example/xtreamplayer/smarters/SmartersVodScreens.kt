package com.example.xtreamplayer.smarters

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xtreamplayer.R
import com.example.xtreamplayer.data.model.Category
import com.example.xtreamplayer.data.model.Series
import com.example.xtreamplayer.data.model.VodStream
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.ViewModelFactory
import com.example.xtreamplayer.ui.common.favoritesCategory
import com.example.xtreamplayer.ui.common.isAdultCategory
import com.example.xtreamplayer.ui.common.isFavoritesCategory
import com.example.xtreamplayer.ui.common.isRecentlyViewedCategory
import com.example.xtreamplayer.ui.common.recentlyViewedCategory
import com.example.xtreamplayer.ui.common.rememberCategoryGate
import com.example.xtreamplayer.ui.common.rememberSettingsRepository
import com.example.xtreamplayer.ui.player.AutoplayState
import com.example.xtreamplayer.ui.player.ZapState
import com.example.xtreamplayer.ui.series.SeriesViewModel
import com.example.xtreamplayer.ui.vod.VodViewModel

@Composable
fun SmartersMoviesScreen(
    repository: XtreamRepository,
    onOpenMovie: (movieId: String, title: String, categoryId: String?) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    val settingsRepository = rememberSettingsRepository()
    val viewModel: VodViewModel = viewModel(factory = ViewModelFactory { VodViewModel(repository, settingsRepository) })
    val categoriesState by viewModel.categories.collectAsState()
    val streamsState by viewModel.streams.collectAsState()
    val allMovies by viewModel.allMovies.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val favoritesLabel = stringResource(R.string.nav_favorites)
    val recentLabel = stringResource(R.string.nav_recently_viewed)
    var filter by rememberSaveable { mutableStateOf("") }
    // A non-blank filter searches every movie in every category, not just whichever folder
    // happens to be open — loaded once, lazily, the first time it's needed.
    LaunchedEffect(filter.isNotBlank()) { if (filter.isNotBlank()) viewModel.loadAllMoviesIfNeeded() }

    val real = (categoriesState as? UiState.Success)?.data
    val folders = remember(real, favoritesLabel, recentLabel) {
        listOf(favoritesCategory(favoritesLabel), recentlyViewedCategory(recentLabel)) + real.orEmpty()
    }
    val open: (Category) -> Unit = { category ->
        when {
            category.isFavoritesCategory -> viewModel.selectFavorites(favoritesLabel)
            category.isRecentlyViewedCategory -> viewModel.selectRecentlyViewed(recentLabel)
            else -> viewModel.selectCategory(category)
        }
    }
    val gate = rememberCategoryGate(real, open)
    // Like Smarters, land straight on the first category instead of an empty grid.
    LaunchedEffect(real) {
        if (selectedCategory == null) real?.firstOrNull { !isAdultCategory(it.categoryName) }?.let(open)
    }

    // Movies whose list didn't carry them keep the full VodStream for the detail lookup.
    val movies = (streamsState as? UiState.Success)?.data.orEmpty()
    val searching = filter.isNotBlank()
    // Whichever list is actually on screen right now — the open folder, or every movie while searching.
    val lookupMovies = if (searching) allMovies else movies
    val entries: UiState<List<CatalogEntry>> = if (searching) {
        UiState.Success(allMovies.map {
            CatalogEntry(it.streamId, it.name, viewModel.iconUrl(it.streamIcon), ratingLabel(it.rating), it.streamId in favoriteIds)
        })
    } else when (val s = streamsState) {
        is UiState.Success -> UiState.Success(s.data.map {
            CatalogEntry(it.streamId, it.name, viewModel.iconUrl(it.streamIcon), ratingLabel(it.rating), it.streamId in favoriteIds)
        })
        is UiState.Error -> s
        is UiState.Loading -> UiState.Loading
        UiState.Idle -> UiState.Loading
    }
    SmartersCatalogScreen(
        title = "Películas",
        folders = folders,
        categoriesState = categoriesState,
        selectedCategoryId = selectedCategory?.categoryId,
        onSelectCategory = gate,
        onRetryCategories = { viewModel.loadCategories(force = true) },
        itemsState = entries,
        onRetryItems = { selectedCategory?.let(open) },
        filter = filter,
        onFilterChange = { filter = it },
        onOpen = { entry ->
            val movie: VodStream? = lookupMovies.firstOrNull { it.streamId == entry.id }
            onOpenMovie(entry.id, entry.title, movie?.categoryId)
        },
        onToggleFavorite = { entry -> lookupMovies.firstOrNull { it.streamId == entry.id }?.let(viewModel::toggleFavorite) },
        onBack = onBack
    )
}

@Composable
fun SmartersSeriesScreen(
    repository: XtreamRepository,
    onOpenSeries: (seriesId: String, title: String, categoryId: String?) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { ZapState.clear(); AutoplayState.clear() }
    val settingsRepository = rememberSettingsRepository()
    val viewModel: SeriesViewModel = viewModel(factory = ViewModelFactory { SeriesViewModel(repository, settingsRepository) })
    val categoriesState by viewModel.categories.collectAsState()
    val seriesState by viewModel.seriesList.collectAsState()
    val allSeries by viewModel.allSeries.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val favoritesLabel = stringResource(R.string.nav_favorites)
    val recentLabel = stringResource(R.string.nav_recently_viewed)
    var filter by rememberSaveable { mutableStateOf("") }
    // A non-blank filter searches every series in every category, not just whichever folder
    // happens to be open — loaded once, lazily, the first time it's needed.
    LaunchedEffect(filter.isNotBlank()) { if (filter.isNotBlank()) viewModel.loadAllSeriesIfNeeded() }

    val real = (categoriesState as? UiState.Success)?.data
    val folders = remember(real, favoritesLabel, recentLabel) {
        listOf(favoritesCategory(favoritesLabel), recentlyViewedCategory(recentLabel)) + real.orEmpty()
    }
    val open: (Category) -> Unit = { category ->
        when {
            category.isFavoritesCategory -> viewModel.selectFavorites(favoritesLabel)
            category.isRecentlyViewedCategory -> viewModel.selectRecentlyViewed(recentLabel)
            else -> viewModel.selectCategory(category)
        }
    }
    val gate = rememberCategoryGate(real, open)
    LaunchedEffect(real) {
        if (selectedCategory == null) real?.firstOrNull { !isAdultCategory(it.categoryName) }?.let(open)
    }

    val seriesList = (seriesState as? UiState.Success)?.data.orEmpty()
    val searching = filter.isNotBlank()
    // Whichever list is actually on screen right now — the open folder, or every series while searching.
    val lookupSeries = if (searching) allSeries else seriesList
    val entries: UiState<List<CatalogEntry>> = if (searching) {
        UiState.Success(allSeries.map {
            CatalogEntry(it.seriesId, it.name, viewModel.iconUrl(it.cover), ratingLabel(it.rating), it.seriesId in favoriteIds)
        })
    } else when (val s = seriesState) {
        is UiState.Success -> UiState.Success(s.data.map {
            CatalogEntry(it.seriesId, it.name, viewModel.iconUrl(it.cover), ratingLabel(it.rating), it.seriesId in favoriteIds)
        })
        is UiState.Error -> s
        is UiState.Loading -> UiState.Loading
        UiState.Idle -> UiState.Loading
    }
    SmartersCatalogScreen(
        title = "Series",
        folders = folders,
        categoriesState = categoriesState,
        selectedCategoryId = selectedCategory?.categoryId,
        onSelectCategory = gate,
        onRetryCategories = { viewModel.loadCategories(force = true) },
        itemsState = entries,
        onRetryItems = { selectedCategory?.let(open) },
        filter = filter,
        onFilterChange = { filter = it },
        onOpen = { entry ->
            val series: Series? = lookupSeries.firstOrNull { it.seriesId == entry.id }
            onOpenSeries(entry.id, entry.title, series?.categoryId)
        },
        onToggleFavorite = { entry -> lookupSeries.firstOrNull { it.seriesId == entry.id }?.let(viewModel::toggleFavorite) },
        onBack = onBack
    )
}
