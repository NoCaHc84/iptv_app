package com.example.xtreamplayer.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.recentlyViewedDataStore by preferencesDataStore(name = "xtream_recently_viewed")

private const val MAX_ENTRIES = 60

/** Per-account "recently viewed" log across live/VOD/series, scoped like
 *  favorites/watch-progress since ids are only meaningful within their panel. */
class RecentlyViewedManager(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private fun key(accountKey: String) = stringPreferencesKey("recently_viewed_$accountKey")

    fun recentFlow(accountKey: String): Flow<List<RecentlyViewed>> =
        context.recentlyViewedDataStore.data.map { prefs -> decode(prefs[key(accountKey)]) }

    /** Moves this item to the front (or inserts it), deduped by (type, id). */
    suspend fun record(accountKey: String, entry: RecentlyViewed) {
        context.recentlyViewedDataStore.edit { prefs ->
            val current = decode(prefs[key(accountKey)]).filterNot { it.type == entry.type && it.id == entry.id }
            prefs[key(accountKey)] = json.encodeToString((listOf(entry) + current).take(MAX_ENTRIES))
        }
    }

    suspend fun clear(accountKey: String) {
        context.recentlyViewedDataStore.edit { prefs -> prefs.remove(key(accountKey)) }
    }

    private fun decode(raw: String?): List<RecentlyViewed> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<RecentlyViewed>>(raw) }.getOrDefault(emptyList())
    }
}
