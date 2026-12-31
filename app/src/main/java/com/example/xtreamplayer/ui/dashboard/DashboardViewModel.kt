package com.example.xtreamplayer.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xtreamplayer.data.local.AppSettingsRepository
import com.example.xtreamplayer.data.local.FavoriteItem
import com.example.xtreamplayer.data.local.FavoriteType
import com.example.xtreamplayer.data.local.RecentType
import com.example.xtreamplayer.data.local.RecentlyViewed
import com.example.xtreamplayer.data.local.WatchProgress
import com.example.xtreamplayer.data.local.WatchType
import com.example.xtreamplayer.data.model.Series
import com.example.xtreamplayer.data.model.VodStream
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DashboardViewModel(
    private val repository: XtreamRepository,
    private val settingsRepository: AppSettingsRepository
) : ViewModel() {

    val favorites: StateFlow<List<FavoriteItem>> = repository.favoritesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Only worth surfacing once meaningfully started and not already
     *  finished — a 10-second checkpoint or a 98%-done movie isn't "continue
     *  watching" material. */
    val continueWatching: StateFlow<List<WatchProgress>> = repository.watchProgressFlow()
        .map { list ->
            list.filter { it.durationMs > 0 && it.positionMs > 15_000 && it.positionMs < it.durationMs * 0.95 }
                .sortedByDescending { it.updatedAt }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _recentMovies = MutableStateFlow<UiState<List<VodStream>>>(UiState.Loading)
    val recentMovies: StateFlow<UiState<List<VodStream>>> = _recentMovies.asStateFlow()

    private val _recentSeries = MutableStateFlow<UiState<List<Series>>>(UiState.Loading)
    val recentSeries: StateFlow<UiState<List<Series>>> = _recentSeries.asStateFlow()

    init {
        loadRecent()
    }

    /** Movies then series, one request after the other rather than in
     *  parallel — some panels apply anti-flood blocking to bursts of
     *  simultaneous requests, so this keeps startup traffic to one call at a
     *  time instead of racing two against the panel right away. */
    fun loadRecent() {
        _recentMovies.value = UiState.Loading
        _recentSeries.value = UiState.Loading
        viewModelScope.launch {
            val limit = settingsRepository.settingsFlow.first().recentlyAddedLimit
            repository.getVodStreams(null)
                .onSuccess { list ->
                    // Panels commonly cross-list the same movie under several
                    // categories — querying with no category filter returns
                    // every one of those duplicates, which crashes the
                    // LazyRow below (Compose requires a unique key per item).
                    _recentMovies.value = UiState.Success(
                        list.distinctBy { it.streamId }
                            .sortedByDescending { it.added?.toLongOrNull() ?: 0L }
                            .take(limit)
                    )
                }
                .onFailure { _recentMovies.value = UiState.Error(it.message ?: "Error al cargar películas recientes") }

            repository.getSeries(null)
                .onSuccess { list ->
                    _recentSeries.value = UiState.Success(
                        list.distinctBy { it.seriesId }
                            .sortedByDescending { it.added?.toLongOrNull() ?: 0L }
                            .take(limit)
                    )
                }
                .onFailure { _recentSeries.value = UiState.Error(it.message ?: "Error al cargar series recientes") }
        }
    }

    /** Refreshes the recent lists now, and marks Live/Movies/Series category
     *  caches stale too, so opening any of them right after also re-fetches
     *  instead of showing whatever was cached before the user's server-side
     *  changes. */
    fun refresh() {
        viewModelScope.launch { settingsRepository.forceContentRefreshOnNextLoad() }
        loadRecent()
    }

    fun toggleFavorite(item: FavoriteItem) {
        viewModelScope.launch { repository.toggleFavorite(item) }
    }

    fun iconUrl(path: String?): String? = repository.streamIconUrl(path)

    fun movieUrl(movie: VodStream): String = repository.vodStreamUrl(movie.streamId, movie.containerExtension ?: "mp4")

    fun favoritePlaybackUrl(item: FavoriteItem): String = when (item.type) {
        FavoriteType.LIVE -> repository.liveStreamUrl(item.id)
        FavoriteType.VOD -> repository.vodStreamUrl(item.id, item.extension ?: "mp4")
        FavoriteType.SERIES -> error("Series favorites are opened via navigation, not played directly")
    }

    /** Starts a "resume playback" entry for a movie played directly from a poster card (no-op if already tracked). */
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

    /** Same as [ensureWatchEntry], for a VOD favorite played directly (series favorites open via navigation instead). */
    fun ensureWatchEntry(favorite: FavoriteItem) {
        if (favorite.type != FavoriteType.VOD) return
        viewModelScope.launch {
            repository.ensureWatchEntry(
                WatchProgress(
                    type = WatchType.VOD, id = favorite.id, title = favorite.name,
                    iconPath = favorite.iconPath, extension = favorite.extension, categoryId = favorite.categoryId
                )
            )
        }
    }

    fun resumeUrl(progress: WatchProgress): String = when (progress.type) {
        WatchType.VOD -> repository.vodStreamUrl(progress.id, progress.extension ?: "mp4")
        WatchType.EPISODE -> repository.seriesEpisodeUrl(progress.id, progress.extension ?: "mp4")
    }

    fun dismissWatchProgress(progress: WatchProgress) {
        viewModelScope.launch { repository.clearWatchProgress(progress.type, progress.id) }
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

    /** Series favorites are recorded at actual episode-play time instead (see SeriesQuickViewScreen). */
    fun recordRecentlyViewed(favorite: FavoriteItem) {
        if (favorite.type == FavoriteType.SERIES) return
        val type = if (favorite.type == FavoriteType.LIVE) RecentType.LIVE else RecentType.VOD
        viewModelScope.launch {
            repository.recordRecentlyViewed(
                RecentlyViewed(
                    type = type, id = favorite.id, name = favorite.name,
                    iconPath = favorite.iconPath, extension = favorite.extension, categoryId = favorite.categoryId
                )
            )
        }
    }
}
