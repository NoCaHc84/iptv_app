package com.example.xtreamplayer

import android.app.Application
import coil.imageLoader
import com.example.xtreamplayer.data.local.AppSettingsRepository
import com.example.xtreamplayer.data.local.CatalogCacheManager
import com.example.xtreamplayer.data.local.FavoritesManager
import com.example.xtreamplayer.data.local.RecentlyViewedManager
import com.example.xtreamplayer.data.local.SessionManager
import com.example.xtreamplayer.data.local.WatchProgressManager
import com.example.xtreamplayer.data.remote.NetworkModule
import com.example.xtreamplayer.data.repository.XtreamRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class XtreamApp : Application() {

    lateinit var repository: XtreamRepository
        private set

    lateinit var settingsRepository: AppSettingsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val sessionManager = SessionManager(this)
        val favoritesManager = FavoritesManager(this)
        val catalogCacheManager = CatalogCacheManager(this)
        val watchProgressManager = WatchProgressManager(this)
        val recentlyViewedManager = RecentlyViewedManager(this)
        settingsRepository = AppSettingsRepository(this)
        repository = XtreamRepository(
            NetworkModule.xtreamApi, sessionManager, favoritesManager, NetworkModule.mediaOkHttpClient,
            catalogCacheManager, watchProgressManager, recentlyViewedManager
        )

        CoroutineScope(Dispatchers.IO).launch {
            if (settingsRepository.settingsFlow.first().autoClearCache) {
                runCatching {
                    imageLoader.diskCache?.clear()
                    imageLoader.memoryCache?.clear()
                }
            }
        }
    }
}
