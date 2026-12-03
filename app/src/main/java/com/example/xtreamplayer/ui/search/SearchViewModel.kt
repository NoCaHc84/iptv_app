package com.example.xtreamplayer.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xtreamplayer.data.local.RecentType
import com.example.xtreamplayer.data.local.RecentlyViewed
import com.example.xtreamplayer.data.local.WatchProgress
import com.example.xtreamplayer.data.local.WatchType
import com.example.xtreamplayer.data.model.LiveStream
import com.example.xtreamplayer.data.model.Series
import com.example.xtreamplayer.data.model.VodStream
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchResults(
    val live: List<LiveStream> = emptyList(),
    val movies: List<VodStream> = emptyList(),
    val series: List<Series> = emptyList()
) {
    val isEmpty: Boolean get() = live.isEmpty() && movies.isEmpty() && series.isEmpty()
}

private const val MAX_RESULTS_PER_SECTION = 25

/**
 * Xtream has no search endpoint, so this loads the full Live/VOD/Series
 * catalogs once (same "fetch everything, filter in memory" approach the
 * Dashboard's "recently added" rows and the Guide already rely on) and then
 * filters client-side per keystroke — one network round trip total, not one
 * per character typed.
 */
class SearchViewModel(private val repository: XtreamRepository) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _loadState = MutableStateFlow<UiState<Unit>>(UiState.Loading)
    val loadState: StateFlow<UiState<Unit>> = _loadState.asStateFlow()

    private val _allLive = MutableStateFlow<List<LiveStream>>(emptyList())
    private val _allMovies = MutableStateFlow<List<VodStream>>(emptyList())
    private val _allSeries = MutableStateFlow<List<Series>>(emptyList())

    val results: StateFlow<SearchResults> = combine(_query, _allLive, _allMovies, _allSeries) { q, live, movies, series ->
        if (q.isBlank()) {
            SearchResults()
        } else {
            // Some Xtream panels list the same stream/series under more than one
            // category, so the full catalog can contain duplicate ids — dedupe
            // here or the results list crashes (LazyColumn/Row require unique
            // keys per item).
            SearchResults(
                live = live.filter { it.name.contains(q, ignoreCase = true) }.distinctBy { it.streamId }.take(MAX_RESULTS_PER_SECTION),
                movies = movies.filter { it.name.contains(q, ignoreCase = true) }.distinctBy { it.streamId }.take(MAX_RESULTS_PER_SECTION),
                series = series.filter { it.name.contains(q, ignoreCase = true) }.distinctBy { it.seriesId }.take(MAX_RESULTS_PER_SECTION)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults())

    init {
        loadCatalog()
    }

    /** Sequentially, not in parallel — some panels flood-block bursts of simultaneous requests. */
    fun loadCatalog() {
        _loadState.value = UiState.Loading
        viewModelScope.launch {
            val live = repository.getLiveStreams(null)
            val movies = repository.getVodStreams(null)
            val series = repository.getSeries(null)
            if (live.isSuccess && movies.isSuccess && series.isSuccess) {
                _allLive.value = live.getOrDefault(emptyList())
                _allMovies.value = movies.getOrDefault(emptyList())
                _allSeries.value = series.getOrDefault(emptyList())
                _loadState.value = UiState.Success(Unit)
            } else {
                _loadState.value = UiState.Error(
                    live.exceptionOrNull()?.message
                        ?: movies.exceptionOrNull()?.message
                        ?: series.exceptionOrNull()?.message
                        ?: "No se pudo cargar el catálogo para buscar"
                )
            }
        }
    }

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun iconUrl(path: String?): String? = repository.streamIconUrl(path)

    fun liveStreamUrl(streamId: String): String = repository.liveStreamUrl(streamId)

    fun movieUrl(movie: VodStream): String = repository.vodStreamUrl(movie.streamId, movie.containerExtension ?: "mp4")

    /** Starts a "resume playback" entry for a movie played directly from a search result (no-op if already tracked). */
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

    fun recordRecentlyViewed(stream: LiveStream) {
        viewModelScope.launch {
            repository.recordRecentlyViewed(
                RecentlyViewed(type = RecentType.LIVE, id = stream.streamId, name = stream.name, iconPath = stream.streamIcon, categoryId = stream.categoryId)
            )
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
