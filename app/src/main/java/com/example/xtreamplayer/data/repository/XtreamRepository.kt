package com.example.xtreamplayer.data.repository

import com.example.xtreamplayer.data.local.CatalogCacheManager
import com.example.xtreamplayer.data.local.CatalogKind
import com.example.xtreamplayer.data.local.FavoriteItem
import com.example.xtreamplayer.data.local.FavoritesManager
import com.example.xtreamplayer.data.local.LiveStreamFormat
import com.example.xtreamplayer.data.local.RecentlyViewed
import com.example.xtreamplayer.data.local.RecentlyViewedManager
import com.example.xtreamplayer.data.local.SessionManager
import com.example.xtreamplayer.data.local.WatchProgress
import com.example.xtreamplayer.data.local.WatchProgressManager
import com.example.xtreamplayer.data.local.WatchType
import com.example.xtreamplayer.data.local.XtreamSession
import com.example.xtreamplayer.data.model.AuthResponse
import com.example.xtreamplayer.data.model.Category
import com.example.xtreamplayer.data.model.LiveStream
import com.example.xtreamplayer.data.model.Series
import com.example.xtreamplayer.data.model.SeriesInfoResponse
import com.example.xtreamplayer.data.model.ShortEpgResponse
import com.example.xtreamplayer.data.model.VodInfoResponse
import com.example.xtreamplayer.data.model.VodStream
import com.example.xtreamplayer.data.remote.XmltvParser
import com.example.xtreamplayer.data.remote.XmltvProgramme
import com.example.xtreamplayer.data.remote.XtreamApi
import com.example.xtreamplayer.data.remote.XtreamUrlBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Single entry point the ViewModels talk to. Wraps every call in
 * runCatching since Xtream panels fail in all sorts of undocumented ways
 * (timeouts, wrong credentials, malformed JSON on shared hosting, etc.).
 */
class XtreamRepository(
    private val api: XtreamApi,
    private val sessionManager: SessionManager,
    private val favoritesManager: FavoritesManager,
    private val guideHttpClient: OkHttpClient,
    private val catalogCacheManager: CatalogCacheManager,
    private val watchProgressManager: WatchProgressManager,
    private val recentlyViewedManager: RecentlyViewedManager
) {
    var urlBuilder: XtreamUrlBuilder? = null
        private set

    var activeSession: XtreamSession? = null
        private set

    /** Mirrors the "live format" setting (kept in sync by MainActivity) so every screen builds live URLs the same way. */
    @Volatile
    var liveStreamFormat: LiveStreamFormat = LiveStreamFormat.AUTO

    fun configure(session: XtreamSession) {
        activeSession = session
        urlBuilder = XtreamUrlBuilder(XtreamUrlBuilder.normalize(session.serverUrl))
    }

    suspend fun restoreSession(): XtreamSession? {
        val saved = sessionManager.getSession()
        if (saved != null) configure(saved)
        return saved
    }

    suspend fun login(serverUrl: String, username: String, password: String, remember: Boolean): Result<AuthResponse> {
        val session = XtreamSession(serverUrl, username, password)
        configure(session)
        val builder = requireBuilder()
        return runCatching {
            val response = api.authenticate(builder.playerApiUrl, username, password)
            val auth = response.userInfo?.auth
            if (auth != 1) {
                error(
                    response.userInfo?.message?.takeIf { it.isNotBlank() }
                        ?: "Datos mal ingresados. Revisá que no tengan espacios de más y que respetes mayúsculas y minúsculas en el usuario y la contraseña."
                )
            }
            if (remember) sessionManager.saveSession(session)
            response
        }
    }

    /** Re-authenticates the active session just to read the account's status/expiry (shown by the v3 home). */
    suspend fun getAccountInfo(): Result<AuthResponse> = runCatching {
        val session = requireSession()
        api.authenticate(requireBuilder().playerApiUrl, session.username, session.password)
    }

    suspend fun logout() {
        sessionManager.clearSession()
        activeSession = null
        urlBuilder = null
    }

    /**
     * [preferCache] = true returns the last-cached "folders" instantly when
     * available instead of always hitting the panel — used to honor
     * [com.example.xtreamplayer.data.local.RefreshPolicy] slower than
     * ALWAYS. A manual refresh action should pass false to force a real fetch.
     */
    suspend fun getLiveCategories(preferCache: Boolean = false): Result<List<Category>> = runCatching {
        if (preferCache) {
            catalogCacheManager.getCategories(accountKey(), CatalogKind.LIVE)?.let { return@runCatching it }
        }
        val session = requireSession()
        val builder = requireBuilder()
        val fresh = api.getLiveCategories(builder.playerApiUrl, session.username, session.password).filter { it.categoryId.isNotBlank() }
        catalogCacheManager.saveCategories(accountKey(), CatalogKind.LIVE, fresh)
        fresh
    }

    suspend fun getLiveStreams(categoryId: String?): Result<List<LiveStream>> = runCatching {
        val session = requireSession()
        val builder = requireBuilder()
        // Large panels routinely carry a handful of corrupted catalog rows
        // (null/blank id) — drop those rather than let one bad row taint
        // an otherwise-fine list of thousands of channels/movies/series.
        api.getLiveStreams(builder.playerApiUrl, session.username, session.password, categoryId = categoryId)
            .filter { it.streamId.isNotBlank() }
    }

    suspend fun getVodCategories(preferCache: Boolean = false): Result<List<Category>> = runCatching {
        if (preferCache) {
            catalogCacheManager.getCategories(accountKey(), CatalogKind.VOD)?.let { return@runCatching it }
        }
        val session = requireSession()
        val builder = requireBuilder()
        val fresh = api.getVodCategories(builder.playerApiUrl, session.username, session.password).filter { it.categoryId.isNotBlank() }
        catalogCacheManager.saveCategories(accountKey(), CatalogKind.VOD, fresh)
        fresh
    }

    suspend fun getVodStreams(categoryId: String?): Result<List<VodStream>> = runCatching {
        val session = requireSession()
        val builder = requireBuilder()
        api.getVodStreams(builder.playerApiUrl, session.username, session.password, categoryId = categoryId)
            .filter { it.streamId.isNotBlank() }
    }

    suspend fun getVodInfo(vodId: String): Result<VodInfoResponse> = runCatching {
        val session = requireSession()
        val builder = requireBuilder()
        api.getVodInfo(builder.playerApiUrl, session.username, session.password, vodId = vodId)
    }

    suspend fun getSeriesCategories(preferCache: Boolean = false): Result<List<Category>> = runCatching {
        if (preferCache) {
            catalogCacheManager.getCategories(accountKey(), CatalogKind.SERIES)?.let { return@runCatching it }
        }
        val session = requireSession()
        val builder = requireBuilder()
        val fresh = api.getSeriesCategories(builder.playerApiUrl, session.username, session.password).filter { it.categoryId.isNotBlank() }
        catalogCacheManager.saveCategories(accountKey(), CatalogKind.SERIES, fresh)
        fresh
    }

    suspend fun getSeries(categoryId: String?): Result<List<Series>> = runCatching {
        val session = requireSession()
        val builder = requireBuilder()
        api.getSeries(builder.playerApiUrl, session.username, session.password, categoryId = categoryId)
            .filter { it.seriesId.isNotBlank() }
    }

    suspend fun getSeriesInfo(seriesId: String): Result<SeriesInfoResponse> = runCatching {
        val session = requireSession()
        val builder = requireBuilder()
        api.getSeriesInfo(builder.playerApiUrl, session.username, session.password, seriesId = seriesId)
    }

    suspend fun getShortEpg(streamId: String, limit: Int = 5): Result<ShortEpgResponse> = runCatching {
        val session = requireSession()
        val builder = requireBuilder()
        api.getShortEpg(builder.playerApiUrl, session.username, session.password, streamId = streamId, limit = limit)
    }

    /**
     * Fetches and parses the panel's full XMLTV guide, returning only the
     * programmes for [channelEpgIds] that overlap [windowStart]..[windowEnd].
     * There's no bulk JSON equivalent in the Xtream API — get_short_epg is
     * one HTTP call per channel, which doesn't scale to a whole guide grid.
     */
    suspend fun getEpgGuide(
        channelEpgIds: Set<String>,
        windowStart: Long,
        windowEnd: Long
    ): Result<Map<String, List<XmltvProgramme>>> = withContext(Dispatchers.IO) {
        runCatching {
            val session = requireSession()
            val builder = requireBuilder()
            val request = Request.Builder().url(builder.xmltvUrl(session.username, session.password)).build()
            guideHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body ?: error("Respuesta vacía del servidor")
                body.byteStream().use { stream ->
                    XmltvParser.parse(stream, channelEpgIds, windowStart, windowEnd)
                }
            }
        }
    }

    fun liveStreamUrl(streamId: String, extension: String = liveStreamFormat.extension): String {
        val session = requireSession()
        return requireBuilder().liveStreamUrl(session.username, session.password, streamId, extension)
    }

    fun vodStreamUrl(streamId: String, extension: String): String {
        val session = requireSession()
        return requireBuilder().vodStreamUrl(session.username, session.password, streamId, extension)
    }

    fun seriesEpisodeUrl(episodeId: String, extension: String): String {
        val session = requireSession()
        return requireBuilder().seriesEpisodeUrl(session.username, session.password, episodeId, extension)
    }

    fun streamIconUrl(iconPath: String?): String? = urlBuilder?.streamIconUrl(iconPath)

    fun favoritesFlow(): Flow<List<FavoriteItem>> = favoritesManager.favoritesFlow(accountKey())

    suspend fun toggleFavorite(item: FavoriteItem) = favoritesManager.toggleFavorite(accountKey(), item)

    suspend fun clearAllFavorites() = favoritesManager.clearAll(accountKey())

    fun watchProgressFlow(): Flow<List<WatchProgress>> = watchProgressManager.watchProgressFlow(accountKey())

    suspend fun getWatchProgress(type: WatchType, id: String): WatchProgress? =
        watchProgressManager.get(accountKey(), type, id)

    /** Starts tracking an item if it isn't already — a no-op (preserving
     *  existing progress) when replaying something already in progress. */
    suspend fun ensureWatchEntry(entry: WatchProgress) = watchProgressManager.ensureEntry(accountKey(), entry)

    suspend fun updateWatchPosition(type: WatchType, id: String, positionMs: Long, durationMs: Long) =
        watchProgressManager.updatePosition(accountKey(), type, id, positionMs, durationMs)

    suspend fun clearWatchProgress(type: WatchType, id: String) = watchProgressManager.remove(accountKey(), type, id)

    fun recentlyViewedFlow(): Flow<List<RecentlyViewed>> = recentlyViewedManager.recentFlow(accountKey())

    suspend fun recordRecentlyViewed(entry: RecentlyViewed) =
        recentlyViewedManager.record(accountKey(), entry.copy(viewedAt = System.currentTimeMillis()))

    private fun accountKey(): String {
        val session = activeSession ?: return "anonymous"
        return "${session.serverUrl}|${session.username}"
    }

    private fun requireSession(): XtreamSession =
        activeSession ?: error("No hay una sesión activa. Inicia sesión primero.")

    private fun requireBuilder(): XtreamUrlBuilder =
        urlBuilder ?: error("No hay una sesión activa. Inicia sesión primero.")
}
