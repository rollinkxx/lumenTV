package com.rollinkxx.lumentv.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rollinkxx.lumentv.AppContainer
import com.rollinkxx.lumentv.data.ChannelCatalog
import com.rollinkxx.lumentv.data.ChannelFilters
import com.rollinkxx.lumentv.data.model.CategoryInfo
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.model.CountryInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HomeUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val categories: List<CategoryInfo> = emptyList(),
    val countries: List<CountryInfo> = emptyList(),
    val totalChannels: Int = 0,
    val verifiedChannels: Int = 0,
    val favoritesCount: Int = 0,
    val historyCount: Int = 0,
    val verifiedOnly: Boolean = true,
    val featured: List<Channel> = emptyList(),
    val featuredCount: Int = 0,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var catalog: ChannelCatalog? = null

    init {
        load()
        viewModelScope.launch {
            container.library.favorites.collect { favorites ->
                _state.update { it.copy(favoritesCount = favorites.size) }
            }
        }
        viewModelScope.launch {
            container.library.history.collect { history ->
                _state.update { it.copy(historyCount = history.size) }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, hasError = false) }
            runCatching { container.channelRepository.catalog() }
                .onSuccess { loaded ->
                    catalog = loaded
                    _state.update {
                        it.copy(
                            isLoading = false,
                            hasError = false,
                            categories = loaded.categories,
                            countries = loaded.countries,
                            totalChannels = loaded.channels.size,
                            verifiedChannels = loaded.verifiedChannels.size,
                        )
                    }
                    refreshFeatured()
                }
                .onFailure {
                    _state.update { it.copy(isLoading = false, hasError = true) }
                }
        }
    }

    fun setVerifiedOnly(verifiedOnly: Boolean) {
        if (_state.value.verifiedOnly == verifiedOnly) return
        _state.update { it.copy(verifiedOnly = verifiedOnly) }
        refreshFeatured()
    }

    private fun refreshFeatured() {
        val loaded = catalog ?: return
        val verifiedOnly = _state.value.verifiedOnly
        viewModelScope.launch {
            val (featured, count) = withContext(Dispatchers.Default) {
                val pool = ChannelFilters.apply(loaded.channels, verifiedOnly)
                val ordered = if (verifiedOnly) {
                    pool
                } else {
                    pool.sortedWith(compareByDescending<Channel> { it.isVerified })
                }
                ordered.take(FEATURED_LIMIT) to pool.size
            }
            _state.update { it.copy(featured = featured, featuredCount = count) }
        }
    }

    private companion object {
        const val FEATURED_LIMIT = 30
    }
}
