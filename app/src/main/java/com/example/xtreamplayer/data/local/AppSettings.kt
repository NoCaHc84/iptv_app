package com.example.xtreamplayer.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

private val Context.settingsDataStore by preferencesDataStore(name = "xtream_settings")

enum class AppTheme { CINE_OSCURO, ARTICO, ESMERALDA }
enum class AppLanguage(val tag: String) { SPANISH("es"), ENGLISH("en") }

/**
 * How eagerly the catalog (live/movie/series categories) re-fetches from
 * the panel instead of showing the last cached copy. ALWAYS matches the
 * app's original behavior (fetch every time a section is opened); the
 * other options trade a bit of staleness for fewer requests to the panel.
 */
enum class RefreshPolicy(val intervalMillis: Long?) {
    ALWAYS(null),
    HOURLY(TimeUnit.HOURS.toMillis(1)),
    WEEKLY(TimeUnit.DAYS.toMillis(7)),
    MONTHLY(TimeUnit.DAYS.toMillis(30))
}

/**
 * Container used for live channels. Panels differ in which one is more
 * stable: AUTO starts with HLS and the player falls back to MPEG-TS by
 * itself if a channel won't start (see PlayerScreen).
 */
enum class LiveStreamFormat(val extension: String) { AUTO("m3u8"), HLS("m3u8"), TS("ts") }

data class AppSettingsState(
    val theme: AppTheme = AppTheme.CINE_OSCURO,
    val language: AppLanguage = AppLanguage.SPANISH,
    val pinEnabled: Boolean = false,
    val pinHash: String? = null,
    val subtitlesDefaultOn: Boolean = false,
    val autoplayNextEpisode: Boolean = true,
    val autoplayCountdownSeconds: Int = 10,
    val showEpgInChannelList: Boolean = true,
    val recentlyAddedLimit: Int = 15,
    val pipEnabled: Boolean = true,
    val autoClearCache: Boolean = false,
    val refreshPolicy: RefreshPolicy = RefreshPolicy.ALWAYS,
    val lastContentRefreshMillis: Long = 0L,
    val liveStreamFormat: LiveStreamFormat = LiveStreamFormat.AUTO
)

/** All non-account app preferences: theme, language, parental PIN, player/guide behavior. */
class AppSettingsRepository(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val LANGUAGE = stringPreferencesKey("language")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val SUBTITLES_DEFAULT_ON = booleanPreferencesKey("subtitles_default_on")
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        val AUTOPLAY_SECONDS = intPreferencesKey("autoplay_seconds")
        val SHOW_EPG_LIST = booleanPreferencesKey("show_epg_list")
        val RECENT_LIMIT = intPreferencesKey("recent_limit")
        val PIP_ENABLED = booleanPreferencesKey("pip_enabled")
        val AUTO_CLEAR_CACHE = booleanPreferencesKey("auto_clear_cache")
        val REFRESH_POLICY = stringPreferencesKey("refresh_policy")
        val LAST_CONTENT_REFRESH = longPreferencesKey("last_content_refresh")
        val LIVE_STREAM_FORMAT = stringPreferencesKey("live_stream_format")
    }

    val settingsFlow: Flow<AppSettingsState> = context.settingsDataStore.data.map { prefs ->
        AppSettingsState(
            theme = prefs[Keys.THEME]?.let { runCatching { AppTheme.valueOf(it) }.getOrNull() } ?: AppTheme.CINE_OSCURO,
            language = prefs[Keys.LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: AppLanguage.SPANISH,
            pinEnabled = prefs[Keys.PIN_ENABLED] ?: false,
            pinHash = prefs[Keys.PIN_HASH],
            subtitlesDefaultOn = prefs[Keys.SUBTITLES_DEFAULT_ON] ?: false,
            autoplayNextEpisode = prefs[Keys.AUTOPLAY_NEXT] ?: true,
            autoplayCountdownSeconds = prefs[Keys.AUTOPLAY_SECONDS] ?: 10,
            showEpgInChannelList = prefs[Keys.SHOW_EPG_LIST] ?: true,
            recentlyAddedLimit = prefs[Keys.RECENT_LIMIT] ?: 15,
            pipEnabled = prefs[Keys.PIP_ENABLED] ?: true,
            autoClearCache = prefs[Keys.AUTO_CLEAR_CACHE] ?: false,
            refreshPolicy = prefs[Keys.REFRESH_POLICY]?.let { runCatching { RefreshPolicy.valueOf(it) }.getOrNull() } ?: RefreshPolicy.ALWAYS,
            lastContentRefreshMillis = prefs[Keys.LAST_CONTENT_REFRESH] ?: 0L,
            liveStreamFormat = prefs[Keys.LIVE_STREAM_FORMAT]?.let { runCatching { LiveStreamFormat.valueOf(it) }.getOrNull() } ?: LiveStreamFormat.AUTO
        )
    }

    suspend fun setTheme(theme: AppTheme) = context.settingsDataStore.edit { it[Keys.THEME] = theme.name }
    suspend fun setLanguage(language: AppLanguage) = context.settingsDataStore.edit { it[Keys.LANGUAGE] = language.name }

    suspend fun setPin(pin: String?) = context.settingsDataStore.edit { prefs ->
        if (pin.isNullOrBlank()) {
            prefs[Keys.PIN_ENABLED] = false
            prefs.remove(Keys.PIN_HASH)
        } else {
            prefs[Keys.PIN_ENABLED] = true
            prefs[Keys.PIN_HASH] = hashPin(pin)
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val storedHash = context.settingsDataStore.data.first()[Keys.PIN_HASH]
        return storedHash != null && storedHash == hashPin(pin)
    }

    suspend fun setSubtitlesDefaultOn(value: Boolean) = context.settingsDataStore.edit { it[Keys.SUBTITLES_DEFAULT_ON] = value }
    suspend fun setAutoplayNextEpisode(value: Boolean) = context.settingsDataStore.edit { it[Keys.AUTOPLAY_NEXT] = value }
    suspend fun setAutoplayCountdownSeconds(value: Int) = context.settingsDataStore.edit { it[Keys.AUTOPLAY_SECONDS] = value }
    suspend fun setShowEpgInChannelList(value: Boolean) = context.settingsDataStore.edit { it[Keys.SHOW_EPG_LIST] = value }
    suspend fun setRecentlyAddedLimit(value: Int) = context.settingsDataStore.edit { it[Keys.RECENT_LIMIT] = value }
    suspend fun setPipEnabled(value: Boolean) = context.settingsDataStore.edit { it[Keys.PIP_ENABLED] = value }
    suspend fun setAutoClearCache(value: Boolean) = context.settingsDataStore.edit { it[Keys.AUTO_CLEAR_CACHE] = value }
    suspend fun setRefreshPolicy(policy: RefreshPolicy) = context.settingsDataStore.edit { it[Keys.REFRESH_POLICY] = policy.name }
    suspend fun setLiveStreamFormat(format: LiveStreamFormat) = context.settingsDataStore.edit { it[Keys.LIVE_STREAM_FORMAT] = format.name }

    /** Marks the catalog as freshly fetched now; called after any real network refresh. */
    suspend fun touchContentRefreshed() = context.settingsDataStore.edit { it[Keys.LAST_CONTENT_REFRESH] = System.currentTimeMillis() }

    /** Resetting to 0 makes every screen treat the cache as stale on next load — used by the "refresh now" action. */
    suspend fun forceContentRefreshOnNextLoad() = context.settingsDataStore.edit { it[Keys.LAST_CONTENT_REFRESH] = 0L }

    suspend fun isContentRefreshDue(): Boolean {
        val state = settingsFlow.first()
        val interval = state.refreshPolicy.intervalMillis ?: return true
        return System.currentTimeMillis() - state.lastContentRefreshMillis >= interval
    }

    private fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(pin.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
