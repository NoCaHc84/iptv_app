package com.example.xtreamplayer.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.watchProgressDataStore by preferencesDataStore(name = "xtream_watch_progress")

private const val MAX_ENTRIES = 40

/**
 * Per-account "resume playback" checkpoints, scoped like favorites/catalog
 * cache since ids are only meaningful within their panel.
 */
class WatchProgressManager(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private fun key(accountKey: String) = stringPreferencesKey("watch_progress_$accountKey")

    fun watchProgressFlow(accountKey: String): Flow<List<WatchProgress>> =
        context.watchProgressDataStore.data.map { prefs -> decode(prefs[key(accountKey)]) }

    suspend fun get(accountKey: String, type: WatchType, id: String): WatchProgress? =
        decode(context.watchProgressDataStore.data.first()[key(accountKey)])
            .firstOrNull { it.type == type && it.id == id }

    /** Inserts a fresh zero-progress entry only if this item isn't already
     *  tracked — replaying an already-in-progress item must never reset it. */
    suspend fun ensureEntry(accountKey: String, entry: WatchProgress) {
        context.watchProgressDataStore.edit { prefs ->
            val current = decode(prefs[key(accountKey)])
            if (current.any { it.type == entry.type && it.id == entry.id }) return@edit
            prefs[key(accountKey)] = json.encodeToString((listOf(entry) + current).take(MAX_ENTRIES))
        }
    }

    suspend fun updatePosition(accountKey: String, type: WatchType, id: String, positionMs: Long, durationMs: Long) {
        context.watchProgressDataStore.edit { prefs ->
            val current = decode(prefs[key(accountKey)])
            val updated = current.map {
                if (it.type == type && it.id == id) {
                    it.copy(positionMs = positionMs, durationMs = durationMs, updatedAt = System.currentTimeMillis())
                } else it
            }
            prefs[key(accountKey)] = json.encodeToString(updated)
        }
    }

    suspend fun remove(accountKey: String, type: WatchType, id: String) {
        context.watchProgressDataStore.edit { prefs ->
            val current = decode(prefs[key(accountKey)]).filterNot { it.type == type && it.id == id }
            prefs[key(accountKey)] = json.encodeToString(current)
        }
    }

    private fun decode(raw: String?): List<WatchProgress> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<WatchProgress>>(raw) }.getOrDefault(emptyList())
    }
}
