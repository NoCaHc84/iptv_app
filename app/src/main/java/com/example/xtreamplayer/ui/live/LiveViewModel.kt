package com.example.xtreamplayer.ui.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xtreamplayer.data.local.AppSettingsRepository
import com.example.xtreamplayer.data.local.FavoriteItem
import com.example.xtreamplayer.data.local.FavoriteType
import com.example.xtreamplayer.data.local.RecentType
import com.example.xtreamplayer.data.local.RecentlyViewed
import com.example.xtreamplayer.data.model.Category
import com.example.xtreamplayer.data.model.EpgListing
import com.example.xtreamplayer.data.model.LiveStream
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

class LiveViewModel(
    private val repository: XtreamRepository,
    private val settingsRepository: AppSettingsRepository
) : ViewModel() {

    private val _categories = MutableStateFlow<UiState<List<Category>>>(UiState.Loading)
    val categories: StateFlow<UiState<List<Category>>> = _categories.asStateFlow()

    private val _streams = MutableStateFlow<UiState<List<LiveStream>>>(UiState.Idle)
    val streams: StateFlow<UiState<List<LiveStream>>> = _streams.asStateFlow()

    private val _selectedCategory = MutableStateFlow<Category?>(null)
    val selectedCategory: StateFlow<Category?> = _selectedCategory.asStateFlow()

    private val _epg = MutableStateFlow<UiState<List<EpgListing>>>(UiState.Idle)
    val epg: StateFlow<UiState<List<EpgListing>>> = _epg.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = repository.favoritesFlow()
        .map { list -> list.filter { it.type == FavoriteType.LIVE }.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _allChannels = MutableStateFlow<List<LiveStream>>(emptyList())
    /** Every channel across every category, for a search box that shouldn't be limited to whichever folder happens to be open. Fetched once, lazily. */
    val allChannels: StateFlow<List<LiveStream>> = _allChannels.asStateFlow()

    init {
        loadCategories()
    }

    fun loadAllChannelsIfNeeded() {
        if (_allChannels.value.isNotEmpty()) return
        viewModelScope.launch {
            repository.getLiveStreams(null).onSuccess { _allChannels.value = it }
        }
    }

    fun toggleFavorite(stream: LiveStream) {
        viewModelScope.launch {
            repository.toggleFavorite(
                FavoriteItem(FavoriteType.LIVE, stream.streamId, stream.name, stream.streamIcon, categoryId = stream.categoryId)
            )
            _selectedCategory.value?.takeIf { it.isFavoritesCategory }?.let { selectFavorites(it.categoryName) }
        }
    }

    /** Synthetic "Favorites" folder: shows this section's starred channels without a real category id. */
    fun selectFavorites(label: String) {
        _selectedCategory.value = favoritesCategory(label)
        _streams.value = UiState.Loading
        viewModelScope.launch {
            val favoriteChannels = repository.favoritesFlow().first()
                .filter { it.type == FavoriteType.LIVE }
                .map { LiveStream(name = it.name, streamId = it.id, streamIcon = it.iconPath, categoryId = it.categoryId) }
            _streams.value = UiState.Success(favoriteChannels)
        }
    }

    fun loadCategories(force: Boolean = false) {
        _categories.value = UiState.Loading
        viewModelScope.launch {
            val preferCache = !force && !settingsRepository.isContentRefreshDue()
            repository.getLiveCategories(preferCache)
                .onSuccess {
                    _categories.value = UiState.Success(it)
                    if (!preferCache) settingsRepository.touchContentRefreshed()
                }
                .onFailure { _categories.value = UiState.Error(it.message ?: "Error al cargar categorías") }
        }
    }

    fun refresh() {
        clearSelection()
        loadCategories(force = true)
    }

    fun selectCategory(category: Category) {
        _selectedCategory.value = category
        _streams.value = UiState.Loading
        viewModelScope.launch {
            repository.getLiveStreams(category.categoryId)
                .onSuccess { _streams.value = UiState.Success(it) }
                .onFailure { _streams.value = UiState.Error(it.message ?: "Error al cargar canales") }
        }
    }

    fun clearSelection() {
        _selectedCategory.value = null
        _streams.value = UiState.Idle
    }

    fun loadEpg(streamId: String) {
        _epg.value = UiState.Loading
        viewModelScope.launch {
            repository.getShortEpg(streamId)
                .onSuccess { _epg.value = UiState.Success(it.epgListings) }
                .onFailure { _epg.value = UiState.Error(it.message ?: "EPG no disponible") }
        }
    }

    fun streamUrl(stream: LiveStream): String = repository.liveStreamUrl(stream.streamId)

    fun iconUrl(path: String?): String? = repository.streamIconUrl(path)

    /** Synthetic "Recently viewed" folder: this section's most recently played channels. */
    fun selectRecentlyViewed(label: String) {
        _selectedCategory.value = recentlyViewedCategory(label)
        _streams.value = UiState.Loading
        viewModelScope.launch {
            val recent = repository.recentlyViewedFlow().first()
                .filter { it.type == RecentType.LIVE }
                .map { LiveStream(name = it.name, streamId = it.id, streamIcon = it.iconPath, categoryId = it.categoryId) }
            _streams.value = UiState.Success(recent)
        }
    }

    fun recordRecentlyViewed(stream: LiveStream) {
        viewModelScope.launch {
            repository.recordRecentlyViewed(
                RecentlyViewed(type = RecentType.LIVE, id = stream.streamId, name = stream.name, iconPath = stream.streamIcon, categoryId = stream.categoryId)
            )
        }
    }
}
