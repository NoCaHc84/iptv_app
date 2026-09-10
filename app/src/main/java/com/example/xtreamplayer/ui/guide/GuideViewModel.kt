package com.example.xtreamplayer.ui.guide

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xtreamplayer.data.local.RecentType
import com.example.xtreamplayer.data.local.RecentlyViewed
import com.example.xtreamplayer.data.model.LiveStream
import com.example.xtreamplayer.data.remote.XmltvProgramme
import com.example.xtreamplayer.data.repository.XtreamRepository
import com.example.xtreamplayer.ui.common.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val WINDOW_BEFORE_MS = 30 * 60 * 1000L
private const val WINDOW_AFTER_MS = 4 * 60 * 60 * 1000L

class GuideViewModel(private val repository: XtreamRepository) : ViewModel() {

    val windowStart: Long
    val windowEnd: Long

    private val _channels = MutableStateFlow<UiState<List<LiveStream>>>(UiState.Loading)
    val channels: StateFlow<UiState<List<LiveStream>>> = _channels.asStateFlow()

    private val _programmes = MutableStateFlow<Map<String, List<XmltvProgramme>>>(emptyMap())
    val programmes: StateFlow<Map<String, List<XmltvProgramme>>> = _programmes.asStateFlow()

    private val _guideError = MutableStateFlow<String?>(null)
    val guideError: StateFlow<String?> = _guideError.asStateFlow()

    init {
        val now = System.currentTimeMillis()
        windowStart = now - WINDOW_BEFORE_MS
        windowEnd = now + WINDOW_AFTER_MS
        load()
    }

    fun load() {
        _channels.value = UiState.Loading
        _guideError.value = null
        viewModelScope.launch {
            repository.getLiveStreams(null)
                .onSuccess { streams ->
                    _channels.value = UiState.Success(streams)
                    val epgIds = streams.mapNotNull { it.epgChannelId?.takeIf(String::isNotBlank) }.toSet()
                    if (epgIds.isEmpty()) return@onSuccess
                    repository.getEpgGuide(epgIds, windowStart, windowEnd)
                        .onSuccess { _programmes.value = it }
                        .onFailure { _guideError.value = it.message ?: "No se pudo cargar la guía" }
                }
                .onFailure { _channels.value = UiState.Error(it.message ?: "Error al cargar canales") }
        }
    }

    fun streamUrl(stream: LiveStream): String = repository.liveStreamUrl(stream.streamId)

    fun iconUrl(path: String?): String? = repository.streamIconUrl(path)

    fun recordRecentlyViewed(stream: LiveStream) {
        viewModelScope.launch {
            repository.recordRecentlyViewed(
                RecentlyViewed(type = RecentType.LIVE, id = stream.streamId, name = stream.name, iconPath = stream.streamIcon, categoryId = stream.categoryId)
            )
        }
    }
}
