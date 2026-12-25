package com.rollinkxx.lumentv.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.security.MessageDigest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Remembers the last stream URL that reached STATE_READY for each channel and
 * the channels the user proved playable on this device.
 */
class PlaybackMemory(private val dataStore: DataStore<Preferences>) {

    suspend fun lastStream(key: String): String? =
        dataStore.data.first()[preferenceKey(key)]

    suspend fun remember(key: String, url: String) {
        dataStore.edit { preferences -> preferences[preferenceKey(key)] = url }
    }

    suspend fun forget(key: String) {
        dataStore.edit { preferences -> preferences.remove(preferenceKey(key)) }
    }

    fun deviceVerifications(): Flow<DeviceVerifications> =
        dataStore.data.map { preferences -> DeviceVerifications.decode(preferences[DEVICE_VERIFIED]) }

    suspend fun deviceVerificationsNow(): DeviceVerifications =
        DeviceVerifications.decode(dataStore.data.first()[DEVICE_VERIFIED])

    suspend fun isDeviceVerified(channelId: String): Boolean =
        deviceVerificationsNow().contains(channelId)

    suspend fun markDeviceVerified(verification: LocalVerification) {
        dataStore.edit { preferences ->
            preferences[DEVICE_VERIFIED] = DeviceVerifications
                .decode(preferences[DEVICE_VERIFIED])
                .mark(verification)
                .encode()
        }
    }

    suspend fun forgetDeviceVerified(channelId: String) {
        dataStore.edit { preferences ->
            val current = DeviceVerifications.decode(preferences[DEVICE_VERIFIED])
            if (!current.contains(channelId)) return@edit
            val next = current.forget(channelId)
            if (next.toList().isEmpty()) {
                preferences.remove(DEVICE_VERIFIED)
            } else {
                preferences[DEVICE_VERIFIED] = next.encode()
            }
        }
    }

    private companion object {
        val DEVICE_VERIFIED = stringPreferencesKey("device_verified_channels")
    }

    private fun preferenceKey(key: String): Preferences.Key<String> {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(key.toByteArray())
            .take(16)
            .joinToString("") { byte -> "%02x".format(byte) }
        return stringPreferencesKey("last_stream_$digest")
    }
}
