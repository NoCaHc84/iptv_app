package com.example.xtreamplayer.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.imageLoader
import com.example.xtreamplayer.data.local.AppLanguage
import com.example.xtreamplayer.data.local.AppSettingsRepository
import com.example.xtreamplayer.data.local.AppSettingsState
import com.example.xtreamplayer.data.local.AppTheme
import com.example.xtreamplayer.data.local.LiveStreamFormat
import com.example.xtreamplayer.data.local.RefreshPolicy
import com.example.xtreamplayer.data.repository.XtreamRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Step-by-step progress for the manual "refresh content now" action, so the
 *  UI can show a real progress bar instead of a fire-and-forget message. */
sealed interface ContentRefreshState {
    data object Idle : ContentRefreshState
    data class InProgress(val completed: Int, val total: Int) : ContentRefreshState
    data object Done : ContentRefreshState
}

class SettingsViewModel(
    private val settingsRepository: AppSettingsRepository,
    private val xtreamRepository: XtreamRepository,
    private val appContext: Context
) : ViewModel() {

    val settings: StateFlow<AppSettingsState> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettingsState())

    private val _refreshState = MutableStateFlow<ContentRefreshState>(ContentRefreshState.Idle)
    val refreshState: StateFlow<ContentRefreshState> = _refreshState.asStateFlow()

    fun setTheme(theme: AppTheme) = viewModelScope.launch { settingsRepository.setTheme(theme) }
    fun setLanguage(language: AppLanguage) = viewModelScope.launch { settingsRepository.setLanguage(language) }
    fun setSubtitlesDefaultOn(value: Boolean) = viewModelScope.launch { settingsRepository.setSubtitlesDefaultOn(value) }
    fun setPipEnabled(value: Boolean) = viewModelScope.launch { settingsRepository.setPipEnabled(value) }
    fun setShowEpgInChannelList(value: Boolean) = viewModelScope.launch { settingsRepository.setShowEpgInChannelList(value) }
    fun setRecentlyAddedLimit(value: Int) = viewModelScope.launch { settingsRepository.setRecentlyAddedLimit(value) }
    fun setAutoClearCache(value: Boolean) = viewModelScope.launch { settingsRepository.setAutoClearCache(value) }
    fun setPin(pin: String?) = viewModelScope.launch { settingsRepository.setPin(pin) }
    fun setRefreshPolicy(policy: RefreshPolicy) = viewModelScope.launch { settingsRepository.setRefreshPolicy(policy) }
    fun setLiveStreamFormat(format: LiveStreamFormat) = viewModelScope.launch { settingsRepository.setLiveStreamFormat(format) }
    /** Fetches Live/Movies/Series categories fresh from the panel right now
     *  (one after another, not in parallel, since some panels flood-block
     *  bursts of simultaneous requests), reporting progress as it goes so
     *  the button press has a real, visible result instead of a silent flag. */
    fun refreshContentNow() {
        if (_refreshState.value is ContentRefreshState.InProgress) return
        viewModelScope.launch {
            val total = 3
            _refreshState.value = ContentRefreshState.InProgress(0, total)
            xtreamRepository.getLiveCategories(preferCache = false)
            _refreshState.value = ContentRefreshState.InProgress(1, total)
            xtreamRepository.getVodCategories(preferCache = false)
            _refreshState.value = ContentRefreshState.InProgress(2, total)
            xtreamRepository.getSeriesCategories(preferCache = false)
            settingsRepository.touchContentRefreshed()
            _refreshState.value = ContentRefreshState.Done
        }
    }

    fun clearFavorites() = viewModelScope.launch { xtreamRepository.clearAllFavorites() }

    fun clearCacheNow() = viewModelScope.launch(Dispatchers.IO) {
        runCatching {
            appContext.imageLoader.diskCache?.clear()
            appContext.imageLoader.memoryCache?.clear()
        }
    }
}
