package com.rollinkxx.lumentv.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rollinkxx.lumentv.AppContainer
import com.rollinkxx.lumentv.data.model.CategoryInfo
import com.rollinkxx.lumentv.data.model.CountryInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val categories: List<CategoryInfo> = emptyList(),
    val countries: List<CountryInfo> = emptyList(),
    val totalChannels: Int = 0,
    val favoritesCount: Int = 0,
    val historyCount: Int = 0,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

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
                .onSuccess { catalog ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            hasError = false,
                            categories = catalog.categories,
                            countries = catalog.countries,
                            totalChannels = catalog.channels.size,
                        )
                    }
                }
                .onFailure {
                    _state.update { it.copy(isLoading = false, hasError = true) }
                }
        }
    }
}
