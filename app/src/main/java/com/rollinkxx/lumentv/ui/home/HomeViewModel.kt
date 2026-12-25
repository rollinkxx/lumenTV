package com.rollinkxx.lumentv.ui.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rollinkxx.lumentv.AppContainer
import com.rollinkxx.lumentv.data.ChannelCatalog
import com.rollinkxx.lumentv.data.ChannelFilter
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
    val geoChannels: Int = 0,
    val visibleChannels: Int = 0,
    val favoritesCount: Int = 0,
    val historyCount: Int = 0,
    val filter: ChannelFilter = ChannelFilter.VERIFIED,
    val deviceVerified: Set<String> = emptySet(),
    val featured: List<Channel> = emptyList(),
    val featuredCount: Int = 0,
    val indonesia: List<Channel> = emptyList(),
    val pool: List<Channel> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val failed: Set<String> = emptySet(),
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var catalog: ChannelCatalog? = null
    private var loadStartedAtNanos = System.nanoTime()
    private var lastFeaturedFilter: ChannelFilter? = null
    private var lastFeaturedDeviceVerified: Set<String>? = null

    init {
        load()
        viewModelScope.launch {
            container.library.favorites.collect { favorites ->
                _state.update {
                    it.copy(favoritesCount = favorites.size, favorites = favorites)
                }
            }
        }
        viewModelScope.launch {
            container.library.history.collect { history ->
                _state.update { it.copy(historyCount = history.size) }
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
                refreshFeatured()
            }
        }
    }

    fun load() {
        loadStartedAtNanos = System.nanoTime()
        lastFeaturedFilter = null
        lastFeaturedDeviceVerified = null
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
                            countries = prioritizeCountries(loaded.countries),
                            totalChannels = loaded.channels.size,
                            verifiedChannels = loaded.verifiedChannels.size,
                            geoChannels = loaded.geoChannels.size,
                            visibleChannels = loaded.visibleChannels.size,
                        )
                    }
                    refreshFeatured()
                }
                .onFailure {
                    _state.update { it.copy(isLoading = false, hasError = true) }
                }
        }
    }

    fun setFilter(filter: ChannelFilter) {
        if (_state.value.filter == filter) return
        _state.update { it.copy(filter = filter) }
        refreshFeatured()
    }

    private fun refreshFeatured() {
        val loaded = catalog ?: return
        val filter = _state.value.filter
        val deviceVerified = _state.value.deviceVerified
        if (filter == lastFeaturedFilter && deviceVerified == lastFeaturedDeviceVerified) return
        lastFeaturedFilter = filter
        lastFeaturedDeviceVerified = deviceVerified
        val startedAtNanos = System.nanoTime()
        viewModelScope.launch {
            val bundle = withContext(Dispatchers.Default) {
                val pool = ChannelFilters.apply(loaded.channels, filter, deviceVerified)
                val ordered = pool.sortedWith(featuredOrder(deviceVerified))
                val local = if (filter == ChannelFilter.INDONESIA) {
                    pool
                } else {
                    ChannelFilters.apply(loaded.inCountry(INDONESIA), filter, deviceVerified)
                }
                FeaturedBundle(
                    featured = ordered.take(FEATURED_LIMIT),
                    count = pool.size,
                    indonesia = local.sortedWith(localOrder(deviceVerified)).take(INDONESIA_LIMIT),
                    pool = ordered,
                )
            }
            _state.update {
                it.copy(
                    featured = bundle.featured,
                    featuredCount = bundle.count,
                    indonesia = bundle.indonesia,
                    pool = bundle.pool,
                    isLoading = false,
                    hasError = false,
                )
            }
            Log.i(
                TAG,
                "home filter=$filter featured=${bundle.featured.size} " +
                    "indonesia=${bundle.indonesia.size} pool=${bundle.pool.size} " +
                    "computeMs=${(System.nanoTime() - startedAtNanos) / 1_000_000} " +
                    "sinceLoadMs=${(System.nanoTime() - loadStartedAtNanos) / 1_000_000}",
            )
        }
    }

    fun toggleFavorite(channelId: String) {
        container.library.toggleFavorite(channelId)
    }

    private data class FeaturedBundle(
        val featured: List<Channel>,
        val count: Int,
        val indonesia: List<Channel>,
        val pool: List<Channel>,
    )

    private fun prioritizeCountries(countries: List<CountryInfo>): List<CountryInfo> =
        countries.sortedWith(
            compareBy({ it.code != INDONESIA }, { -it.count }, { it.name.lowercase() }),
        )

    private companion object {
        const val TAG = "LumenTVHome"
        const val FEATURED_LIMIT = 30
        const val INDONESIA_LIMIT = 24
        const val INDONESIA = ChannelFilters.INDONESIA

        val PRIORITY_NAMES = listOf(
            "RCTI", "SCTV", "INDOSIAR", "TRANS TV", "TRANS7", "MNCTV", "GTV", "NET",
            "RTV", "KOMPAS TV", "CNN INDONESIA", "NUSANTARA TV", "GARUDA TV", "DAAI TV",
        )

        val channelOrder = compareByDescending<Channel> { it.isVerified }
            .thenBy { it.name.lowercase() }

        fun featuredOrder(deviceVerified: Set<String>): Comparator<Channel> =
            compareBy<Channel> { channel ->
                if (channel.id in deviceVerified) 0 else 1
            }.then(channelOrder)

        val indonesiaOrder = compareBy<Channel> {
            val name = it.name.uppercase()
            PRIORITY_NAMES.indexOfFirst { priority -> name == priority }.let { index ->
                if (index < 0) PRIORITY_NAMES.size else index
            }
        }.thenByDescending { it.isVerified }
            .thenBy { it.name.lowercase() }

        fun localOrder(deviceVerified: Set<String>): Comparator<Channel> =
            compareBy<Channel> { channel ->
                if (channel.id in deviceVerified) 0 else 1
            }.then(indonesiaOrder)
    }
}
