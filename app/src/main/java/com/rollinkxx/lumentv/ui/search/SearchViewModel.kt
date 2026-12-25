package com.rollinkxx.lumentv.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rollinkxx.lumentv.AppContainer
import com.rollinkxx.lumentv.data.ChannelFilter
import com.rollinkxx.lumentv.data.ChannelFilters
import com.rollinkxx.lumentv.data.model.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<Channel> = emptyList(),
    val totalMatches: Int = 0,
    val verifiedOnly: Boolean = true,
    val favorites: Set<String> = emptySet(),
    val failed: Set<String> = emptySet(),
    val deviceVerified: Set<String> = emptySet(),
)

class SearchViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var matches: List<Channel> = emptyList()

    init {
        viewModelScope.launch {
            container.library.favorites.collect { favorites ->
                _state.update { it.copy(favorites = favorites) }
            }
        }
        viewModelScope.launch {
            container.library.failed.collect { failed ->
                _state.update { it.copy(failed = failed) }
            }
        }
        viewModelScope.launch {
            container.playbackMemory.deviceVerifications().collect { verifications ->
                val channelIds = verifications.channelIds
                if (channelIds == _state.value.deviceVerified) return@collect
                _state.update { it.copy(deviceVerified = channelIds) }
                refreshResults()
            }
        }
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
        searchJob?.cancel()
        val needle = query.trim()
        if (needle.length < MIN_QUERY_LENGTH) {
            matches = emptyList()
            _state.update {
                it.copy(results = emptyList(), totalMatches = 0, isSearching = false)
            }
            return
        }
        searchJob = viewModelScope.launch {
            _state.update { it.copy(isSearching = true) }
            delay(250)
            val catalog = runCatching { container.channelRepository.catalog() }.getOrNull()
            val found = withContext(Dispatchers.Default) { catalog?.search(needle).orEmpty() }
            matches = found
            _state.update { it.copy(totalMatches = found.size, isSearching = false) }
            refreshResults()
        }
    }

    fun toggleFavorite(channelId: String) {
        container.library.toggleFavorite(channelId)
    }

    fun setVerifiedOnly(verifiedOnly: Boolean) {
        if (_state.value.verifiedOnly == verifiedOnly) return
        _state.update { it.copy(verifiedOnly = verifiedOnly) }
        refreshResults()
    }

    private fun refreshResults() {
        val current = _state.value
        _state.update {
            it.copy(
                results = ChannelFilters.apply(
                    matches,
                    if (current.verifiedOnly) ChannelFilter.VERIFIED else ChannelFilter.ALL,
                    current.deviceVerified,
                ),
            )
        }
    }

    private companion object {
        const val MIN_QUERY_LENGTH = 2
    }
}
