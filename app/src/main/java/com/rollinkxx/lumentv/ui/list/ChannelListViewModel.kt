package com.rollinkxx.lumentv.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rollinkxx.lumentv.AppContainer
import com.rollinkxx.lumentv.data.ChannelCatalog
import com.rollinkxx.lumentv.data.model.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChannelListUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val title: String = "",
    val channels: List<Channel> = emptyList(),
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
                    _state.update {
                        it.copy(
                            isLoading = false,
                            hasError = false,
                            title = title,
                            channels = channelsFor(loaded),
                        )
                    }
                }
                .onFailure {
                    _state.update { it.copy(isLoading = false, hasError = true) }
                }
        }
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
        _state.update { it.copy(channels = channelsFor(loaded)) }
    }
}
