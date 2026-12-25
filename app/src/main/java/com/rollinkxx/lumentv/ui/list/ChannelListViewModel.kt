package com.rollinkxx.lumentv.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rollinkxx.lumentv.AppContainer
import com.rollinkxx.lumentv.data.ChannelCatalog
import com.rollinkxx.lumentv.data.ChannelFilter
import com.rollinkxx.lumentv.data.ChannelFilters
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.withDeviceVerifiedFirst
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChannelListUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val title: String = "",
    val sourceChannels: List<Channel> = emptyList(),
    val channels: List<Channel> = emptyList(),
    val filter: ChannelFilter = ChannelFilter.VERIFIED,
    val verifiedCount: Int = 0,
    val geoCount: Int = 0,
    val visibleCount: Int = 0,
    val totalCount: Int = 0,
    val favorites: Set<String> = emptySet(),
    val failed: Set<String> = emptySet(),
    val deviceVerified: Set<String> = emptySet(),
)

class ChannelListViewModel(
    private val container: AppContainer,
    val source: ListSource,
) : ViewModel() {

    private val _state = MutableStateFlow(ChannelListUiState())
    val state: StateFlow<ChannelListUiState> = _state.asStateFlow()

    private var catalog: ChannelCatalog? = null

    init {
        load()
        viewModelScope.launch {
            container.library.favorites.collect { favorites ->
                _state.update { it.copy(favorites = favorites) }
                if (source is ListSource.Favorites) refreshFromLibrary()
            }
        }
        viewModelScope.launch {
            container.library.history.collect {
                if (source is ListSource.History) refreshFromLibrary()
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
                refreshFromLibrary()
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, hasError = false) }
            runCatching { container.channelRepository.catalog() }
                .onSuccess { loaded ->
                    catalog = loaded
                    val title = when (source) {
                        is ListSource.Category -> loaded.categoryName(source.id)
                        is ListSource.Country -> loaded.countryName(source.code)
                        ListSource.All -> ""
                        ListSource.Favorites -> ""
                        ListSource.History -> ""
                    }
                    _state.update { it.copy(isLoading = false, hasError = false, title = title) }
                    refreshFromLibrary()
                }
                .onFailure {
                    _state.update { it.copy(isLoading = false, hasError = true) }
                }
        }
    }

    fun setFilter(filter: ChannelFilter) {
        if (_state.value.filter == filter) return
        _state.update { it.copy(filter = filter) }
        refreshFromLibrary()
    }

    fun clearHistory() {
        container.library.clearHistory()
    }

    fun toggleFavorite(channelId: String) {
        container.library.toggleFavorite(channelId)
    }

    private fun channelsFor(catalog: ChannelCatalog): List<Channel> = when (source) {
        ListSource.All -> catalog.channels
        is ListSource.Category -> catalog.inCategory(source.id)
        is ListSource.Country -> catalog.inCountry(source.code)
        ListSource.Favorites -> catalog.channelsForIds(container.library.favorites.value)
        ListSource.History -> catalog.channelsInOrder(container.library.history.value)
    }

    private fun refreshFromLibrary() {
        val loaded = catalog ?: return
        val filter = _state.value.filter
        val deviceVerified = _state.value.deviceVerified
        viewModelScope.launch {
            val (sourceChannels, visible, counts) = withContext(Dispatchers.Default) {
                val all = channelsFor(loaded)
                val filtered = ChannelFilters.apply(all, filter, deviceVerified)
                val ordered = if (filter == ChannelFilter.ALL) {
                    filtered
                } else {
                    filtered.withDeviceVerifiedFirst(deviceVerified)
                }
                Triple(
                    all,
                    ordered,
                    intArrayOf(
                        all.count { it.isVerified },
                        all.count { it.isGeo },
                        all.count { it.isVisible || it.id in deviceVerified },
                    ),
                )
            }
            _state.update {
                it.copy(
                    sourceChannels = sourceChannels,
                    channels = visible,
                    verifiedCount = counts[0],
                    geoCount = counts[1],
                    visibleCount = counts[2],
                    totalCount = sourceChannels.size,
                )
            }
        }
    }
}
