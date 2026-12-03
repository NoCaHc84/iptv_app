package com.example.xtreamplayer.ui.vod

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
import com.example.xtreamplayer.data.model.VodInfoResponse
import com.example.xtreamplayer.data.model.VodStream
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

class VodViewModel(
    private val repository: XtreamRepository,
    private val settingsRepository: AppSettingsRepository
) : ViewModel() {

    private val _categories = MutableStateFlow<UiState<List<Category>>>(UiState.Loading)
    val categories: StateFlow<UiState<List<Category>>> = _categories.asStateFlow()

    private val _streams = MutableStateFlow<UiState<List<VodStream>>>(UiState.Idle)
    val streams: StateFlow<UiState<List<VodStream>>> = _streams.asStateFlow()

    private val _selectedCategory = MutableStateFlow<Category?>(null)
    val selectedCategory: StateFlow<Category?> = _selectedCategory.asStateFlow()

    private val _selectedMovie = MutableStateFlow<VodStream?>(null)
    val selectedMovie: StateFlow<VodStream?> = _selectedMovie.asStateFlow()

    private val _movieInfo = MutableStateFlow<UiState<VodInfoResponse>>(UiState.Idle)
    val movieInfo: StateFlow<UiState<VodInfoResponse>> = _movieInfo.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = repository.favoritesFlow()
        .map { list -> list.filter { it.type == FavoriteType.VOD }.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _allMovies = MutableStateFlow<List<VodStream>>(emptyList())
    /** Every movie across every category, for a search box that shouldn't be limited to whichever folder happens to be open. Fetched once, lazily. */
    val allMovies: StateFlow<List<VodStream>> = _allMovies.asStateFlow()

    init {
        loadCategories()
    }

    fun loadAllMoviesIfNeeded() {
        if (_allMovies.value.isNotEmpty()) return
        viewModelScope.launch {
            repository.getVodStreams(null).onSuccess { _allMovies.value = it }
        }
    }

    fun toggleFavorite(movie: VodStream) {
        viewModelScope.launch {
            repository.toggleFavorite(
                FavoriteItem(FavoriteType.VOD, movie.streamId, movie.name, movie.streamIcon, movie.containerExtension, categoryId = movie.categoryId)
            )
            _selectedCategory.value?.takeIf { it.isFavoritesCategory }?.let { selectFavorites(it.categoryName) }
        }
    }

    /** Synthetic "Favorites" folder: shows this section's starred movies without a real category id. */
    fun selectFavorites(label: String) {
        _selectedCategory.value = favoritesCategory(label)
        _streams.value = UiState.Loading
        viewModelScope.launch {
            val favoriteMovies = repository.favoritesFlow().first()
                .filter { it.type == FavoriteType.VOD }
                .map { VodStream(name = it.name, streamId = it.id, streamIcon = it.iconPath, categoryId = it.categoryId, containerExtension = it.extension) }
            _streams.value = UiState.Success(favoriteMovies)
        }
    }

    fun loadCategories(force: Boolean = false) {
        _categories.value = UiState.Loading
        viewModelScope.launch {
            val preferCache = !force && !settingsRepository.isContentRefreshDue()
            repository.getVodCategories(preferCache)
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
        _streams.value = UiState.Loading
        viewModelScope.launch {
            repository.getVodStreams(category.categoryId)
                .onSuccess { _streams.value = UiState.Success(it) }
                .onFailure { _streams.value = UiState.Error(it.message ?: "Error al cargar películas") }
        }
    }

    fun clearCategorySelection() {
        _selectedCategory.value = null
        _streams.value = UiState.Idle
    }

    fun selectMovie(movie: VodStream) {
        _selectedMovie.value = movie
        _movieInfo.value = UiState.Loading
        viewModelScope.launch {
            repository.getVodInfo(movie.streamId)
                .onSuccess { _movieInfo.value = UiState.Success(it) }
                .onFailure { _movieInfo.value = UiState.Error(it.message ?: "Error al cargar detalle") }
        }
    }

    fun clearMovieSelection() {
        _selectedMovie.value = null
        _movieInfo.value = UiState.Idle
    }

    fun playbackUrl(movie: VodStream): String =
        repository.vodStreamUrl(movie.streamId, movie.containerExtension ?: "mp4")

    fun iconUrl(path: String?): String? = repository.streamIconUrl(path)

    /** Starts a "resume playback" entry for this movie (no-op if it's already tracked). */
    fun ensureWatchEntry(movie: VodStream) {
        viewModelScope.launch {
            repository.ensureWatchEntry(
                WatchProgress(
                    type = WatchType.VOD, id = movie.streamId, title = movie.name,
                    iconPath = movie.streamIcon, extension = movie.containerExtension, categoryId = movie.categoryId
                )
            )
        }
    }

    /** Synthetic "Recently viewed" folder: this section's most recently played movies. */
    fun selectRecentlyViewed(label: String) {
        _selectedCategory.value = recentlyViewedCategory(label)
        _streams.value = UiState.Loading
        viewModelScope.launch {
            val recent = repository.recentlyViewedFlow().first()
                .filter { it.type == RecentType.VOD }
                .map { VodStream(name = it.name, streamId = it.id, streamIcon = it.iconPath, categoryId = it.categoryId, containerExtension = it.extension) }
            _streams.value = UiState.Success(recent)
        }
    }

    fun recordRecentlyViewed(movie: VodStream) {
        viewModelScope.launch {
            repository.recordRecentlyViewed(
                RecentlyViewed(
                    type = RecentType.VOD, id = movie.streamId, name = movie.name,
                    iconPath = movie.streamIcon, extension = movie.containerExtension, categoryId = movie.categoryId
                )
            )
        }
    }
}
