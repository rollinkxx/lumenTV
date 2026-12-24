package com.rollinkxx.lumentv.data

import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class UserLibrary(private val preferences: SharedPreferences) {

    private val favoritesState = MutableStateFlow(loadIds(KEY_FAVORITES).toSet())
    val favorites: StateFlow<Set<String>> = favoritesState.asStateFlow()

    private val historyState = MutableStateFlow(loadIds(KEY_HISTORY))
    val history: StateFlow<List<String>> = historyState.asStateFlow()

    private val failedState = MutableStateFlow(loadIds(KEY_FAILED).toSet())
    val failed: StateFlow<Set<String>> = failedState.asStateFlow()

    fun toggleFavorite(channelId: String) {
        favoritesState.update { current ->
            if (channelId in current) current - channelId else current + channelId
        }
        persist(KEY_FAVORITES, favoritesState.value.toList())
    }

    fun addHistory(channelId: String) {
        historyState.update { current ->
            (listOf(channelId) + current.filterNot { it == channelId }).take(MAX_HISTORY)
        }
        persist(KEY_HISTORY, historyState.value)
    }

    fun clearHistory() {
        historyState.value = emptyList()
        persist(KEY_HISTORY, emptyList())
    }

    fun markFailed(channelId: String) {
        failedState.update { it + channelId }
        persist(KEY_FAILED, failedState.value.toList())
    }

    fun clearFailed(channelId: String) {
        failedState.update { it - channelId }
        persist(KEY_FAILED, failedState.value.toList())
    }

    private fun loadIds(key: String): List<String> =
        preferences.getString(key, null)
            ?.split(SEPARATOR)
            ?.filter { it.isNotBlank() }
            ?: emptyList()

    private fun persist(key: String, ids: List<String>) {
        preferences.edit().putString(key, ids.joinToString(SEPARATOR)).apply()
    }

    private companion object {
        const val KEY_FAVORITES = "favorites"
        const val KEY_HISTORY = "history"
        const val KEY_FAILED = "failed"
        const val SEPARATOR = "|"
        const val MAX_HISTORY = 60
    }
}
