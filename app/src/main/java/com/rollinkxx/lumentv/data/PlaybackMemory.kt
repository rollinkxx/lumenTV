package com.rollinkxx.lumentv.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.security.MessageDigest
import kotlinx.coroutines.flow.first

/** Remembers the last stream URL that reached STATE_READY for each channel. */
class PlaybackMemory(private val dataStore: DataStore<Preferences>) {

    suspend fun lastStream(key: String): String? =
        dataStore.data.first()[preferenceKey(key)]

    suspend fun remember(key: String, url: String) {
        dataStore.edit { preferences -> preferences[preferenceKey(key)] = url }
    }

    suspend fun forget(key: String) {
        dataStore.edit { preferences -> preferences.remove(preferenceKey(key)) }
    }

    private fun preferenceKey(key: String): Preferences.Key<String> {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(key.toByteArray())
            .take(16)
            .joinToString("") { byte -> "%02x".format(byte) }
        return stringPreferencesKey("last_stream_$digest")
    }
}
