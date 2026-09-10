package com.example.xtreamplayer.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.xtreamplayer.data.model.Category
import kotlinx.coroutines.flow.first
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.catalogCacheDataStore by preferencesDataStore(name = "xtream_catalog_cache")

enum class CatalogKind { LIVE, VOD, SERIES }

/**
 * Persists just the top-level category lists ("folders") per account, so a
 * [RefreshPolicy] slower than ALWAYS still has something to show instantly
 * instead of an empty/loading screen while deciding whether it's time to
 * hit the panel again. Channel/movie/series lists *within* a category are
 * always fetched live when the user opens that category — caching those
 * too would multiply the storage/complexity for little benefit, since
 * opening a category is already a deliberate, infrequent action.
 */
class CatalogCacheManager(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private fun key(accountKey: String, kind: CatalogKind) =
        stringPreferencesKey("catalog_${kind.name}_$accountKey")

    suspend fun getCategories(accountKey: String, kind: CatalogKind): List<Category>? {
        val raw = context.catalogCacheDataStore.data.first()[key(accountKey, kind)] ?: return null
        return runCatching { json.decodeFromString<List<Category>>(raw) }.getOrNull()
    }

    suspend fun saveCategories(accountKey: String, kind: CatalogKind, categories: List<Category>) {
        context.catalogCacheDataStore.edit { prefs ->
            prefs[key(accountKey, kind)] = json.encodeToString(categories)
        }
    }
}
