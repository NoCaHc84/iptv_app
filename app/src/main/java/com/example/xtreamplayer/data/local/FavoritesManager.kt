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

private val Context.favoritesDataStore by preferencesDataStore(name = "xtream_favorites")

/**
 * Favorites are scoped per Xtream account (server + username), since a
 * stream/vod/series id is only meaningful within the panel it came from —
 * switching accounts must not surface another panel's favorited ids.
 */
class FavoritesManager(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private fun key(accountKey: String) = stringPreferencesKey("favorites_$accountKey")

    fun favoritesFlow(accountKey: String): Flow<List<FavoriteItem>> =
        context.favoritesDataStore.data.map { prefs ->
            decode(prefs[key(accountKey)])
        }

    suspend fun toggleFavorite(accountKey: String, item: FavoriteItem) {
        context.favoritesDataStore.edit { prefs ->
            val current = decode(prefs[key(accountKey)])
            val exists = current.any { it.type == item.type && it.id == item.id }
            val updated = if (exists) {
                current.filterNot { it.type == item.type && it.id == item.id }
            } else {
                current + item
            }
            prefs[key(accountKey)] = json.encodeToString(updated)
        }
    }

    suspend fun clearAll(accountKey: String) {
        context.favoritesDataStore.edit { prefs -> prefs.remove(key(accountKey)) }
    }

    private fun decode(raw: String?): List<FavoriteItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<FavoriteItem>>(raw) }.getOrDefault(emptyList())
    }
}
