package com.example.xtreamplayer.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "xtream_session")

data class XtreamSession(
    val serverUrl: String,
    val username: String,
    val password: String
)

/** Persists the last successful Xtream Codes login so the app can auto-sign-in next launch. */
class SessionManager(private val context: Context) {

    private object Keys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val USERNAME = stringPreferencesKey("username")
        val PASSWORD = stringPreferencesKey("password")
    }

    val sessionFlow: Flow<XtreamSession?> = context.dataStore.data.map { prefs ->
        val url = prefs[Keys.SERVER_URL]
        val user = prefs[Keys.USERNAME]
        val pass = prefs[Keys.PASSWORD]
        if (url != null && user != null && pass != null) {
            XtreamSession(url, user, pass)
        } else {
            null
        }
    }

    suspend fun getSession(): XtreamSession? = sessionFlow.first()

    suspend fun saveSession(session: XtreamSession) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SERVER_URL] = session.serverUrl
            prefs[Keys.USERNAME] = session.username
            prefs[Keys.PASSWORD] = session.password
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { it.clear() }
    }
}
