package com.rollinkxx.lumentv.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rollinkxx.lumentv.AppContainer
import com.rollinkxx.lumentv.data.ChannelCatalog
import com.rollinkxx.lumentv.data.ChannelFilter
import com.rollinkxx.lumentv.data.ChannelFilters
import com.rollinkxx.lumentv.data.model.Channel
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
        viewModelScope.launch {
            val (sourceChannels, visible, counts) = withContext(Dispatchers.Default) {
                val all = channelsFor(loaded)
                val filtered = ChannelFilters.apply(all, filter)
                Triple(
                    all,
                    filtered,
                    intArrayOf(
                        all.count { it.isVerified },
                        all.count { it.isGeo },
                        all.count { it.isVisible },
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
