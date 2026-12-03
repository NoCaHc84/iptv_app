package com.example.xtreamplayer.ui.series

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xtreamplayer.data.local.AppSettingsRepository
import com.example.xtreamplayer.data.local.FavoriteItem
import com.example.xtreamplayer.data.local.FavoriteType
import com.example.xtreamplayer.data.local.RecentType
import com.example.xtreamplayer.data.local.RecentlyViewed
import com.example.xtreamplayer.data.local.WatchProgress
import com.example.xtreamplayer.data.local.WatchType
import com.example.xtreamplayer.data.model.Category
import com.example.xtreamplayer.data.model.Series
import com.example.xtreamplayer.data.model.SeriesInfoResponse
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.UiState
import com.example.xtreamplayer.ui.common.favoritesCategory
import com.example.xtreamplayer.ui.common.isFavoritesCategory
import com.example.xtreamplayer.ui.common.recentlyViewedCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SeriesViewModel(
    private val repository: XtreamRepository,
    private val settingsRepository: AppSettingsRepository
) : ViewModel() {

    private val _categories = MutableStateFlow<UiState<List<Category>>>(UiState.Loading)
    val categories: StateFlow<UiState<List<Category>>> = _categories.asStateFlow()

    private val _seriesList = MutableStateFlow<UiState<List<Series>>>(UiState.Idle)
    val seriesList: StateFlow<UiState<List<Series>>> = _seriesList.asStateFlow()

    private val _selectedCategory = MutableStateFlow<Category?>(null)
    val selectedCategory: StateFlow<Category?> = _selectedCategory.asStateFlow()

    private val _selectedSeries = MutableStateFlow<Series?>(null)
    val selectedSeries: StateFlow<Series?> = _selectedSeries.asStateFlow()

    private val _seriesInfo = MutableStateFlow<UiState<SeriesInfoResponse>>(UiState.Idle)
    val seriesInfo: StateFlow<UiState<SeriesInfoResponse>> = _seriesInfo.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = repository.favoritesFlow()
        .map { list -> list.filter { it.type == FavoriteType.SERIES }.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _allSeries = MutableStateFlow<List<Series>>(emptyList())
    /** Every series across every category, for a search box that shouldn't be limited to whichever folder happens to be open. Fetched once, lazily. */
    val allSeries: StateFlow<List<Series>> = _allSeries.asStateFlow()

    init {
        loadCategories()
    }

    fun loadAllSeriesIfNeeded() {
        if (_allSeries.value.isNotEmpty()) return
        viewModelScope.launch {
            repository.getSeries(null).onSuccess { _allSeries.value = it }
        }
    }

    fun toggleFavorite(series: Series) {
        viewModelScope.launch {
            repository.toggleFavorite(
                FavoriteItem(FavoriteType.SERIES, series.seriesId, series.name, series.cover, categoryId = series.categoryId)
            )
            _selectedCategory.value?.takeIf { it.isFavoritesCategory }?.let { selectFavorites(it.categoryName) }
        }
    }

    /** Synthetic "Favorites" folder: shows this section's starred series without a real category id. */
    fun selectFavorites(label: String) {
        _selectedCategory.value = favoritesCategory(label)
        _seriesList.value = UiState.Loading
        viewModelScope.launch {
            val favoriteSeries = repository.favoritesFlow().first()
                .filter { it.type == FavoriteType.SERIES }
                .map { Series(name = it.name, seriesId = it.id, cover = it.iconPath, categoryId = it.categoryId) }
            _seriesList.value = UiState.Success(favoriteSeries)
        }
    }

    fun loadCategories(force: Boolean = false) {
        _categories.value = UiState.Loading
        viewModelScope.launch {
            val preferCache = !force && !settingsRepository.isContentRefreshDue()
            repository.getSeriesCategories(preferCache)
                .onSuccess {
                    _categories.value = UiState.Success(it)
                    if (!preferCache) settingsRepository.touchContentRefreshed()
                }
                .onFailure { _categories.value = UiState.Error(it.message ?: "Error al cargar categorías") }
        }
    }

    fun refresh() {
        clearCategorySelection()
        loadCategories(force = true)
    }

    fun selectCategory(category: Category) {
        _selectedCategory.value = category
        _seriesList.value = UiState.Loading
        viewModelScope.launch {
            repository.getSeries(category.categoryId)
                .onSuccess { _seriesList.value = UiState.Success(it) }
                .onFailure { _seriesList.value = UiState.Error(it.message ?: "Error al cargar series") }
        }
    }

    fun clearCategorySelection() {
        _selectedCategory.value = null
        _seriesList.value = UiState.Idle
    }

    fun selectSeries(series: Series) {
        _selectedSeries.value = series
        _seriesInfo.value = UiState.Loading
        viewModelScope.launch {
            repository.getSeriesInfo(series.seriesId)
                .onSuccess { _seriesInfo.value = UiState.Success(it) }
                .onFailure { _seriesInfo.value = UiState.Error(it.message ?: "Error al cargar temporadas") }
        }
    }

    fun clearSeriesSelection() {
        _selectedSeries.value = null
        _seriesInfo.value = UiState.Idle
    }

    fun episodeUrl(episodeId: String, extension: String?): String =
        repository.seriesEpisodeUrl(episodeId, extension ?: "mp4")

    /** Starts a "resume playback" entry for this episode (no-op if it's already tracked). */
    fun ensureWatchEntry(episodeId: String, title: String, extension: String?, categoryId: String?, coverPath: String?) {
        viewModelScope.launch {
            repository.ensureWatchEntry(
                WatchProgress(type = WatchType.EPISODE, id = episodeId, title = title, iconPath = coverPath, extension = extension, categoryId = categoryId)
            )
        }
    }

    fun iconUrl(path: String?): String? = repository.streamIconUrl(path)

    /** Synthetic "Recently viewed" folder: series the user recently played an episode of. */
    fun selectRecentlyViewed(label: String) {
        _selectedCategory.value = recentlyViewedCategory(label)
        _seriesList.value = UiState.Loading
        viewModelScope.launch {
            val recent = repository.recentlyViewedFlow().first()
                .filter { it.type == RecentType.SERIES }
                .map { Series(name = it.name, seriesId = it.id, cover = it.iconPath, categoryId = it.categoryId) }
            _seriesList.value = UiState.Success(recent)
        }
    }

    /** Records the *series* as recently viewed (not the individual episode) — this folder is a shortcut back into a show, not an episode list. */
    fun recordRecentlyViewed(seriesId: String, seriesName: String, categoryId: String?, coverPath: String?) {
        viewModelScope.launch {
            repository.recordRecentlyViewed(
                RecentlyViewed(type = RecentType.SERIES, id = seriesId, name = seriesName, iconPath = coverPath, categoryId = categoryId)
            )
        }
    }
}
