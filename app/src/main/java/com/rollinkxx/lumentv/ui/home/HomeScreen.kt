package com.rollinkxx.lumentv.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.ui.components.ActionButton
import com.rollinkxx.lumentv.ui.components.CategoryTile
import com.rollinkxx.lumentv.ui.components.CountryTile
import com.rollinkxx.lumentv.ui.components.ErrorState
import com.rollinkxx.lumentv.ui.components.LoadingState
import com.rollinkxx.lumentv.ui.components.RequestInitialFocus
import com.rollinkxx.lumentv.ui.theme.LumenColors

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    isTv: Boolean,
    onOpenCategory: (String) -> Unit,
    onOpenCountry: (String) -> Unit,
    onOpenAll: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()
    val firstCategoryFocus = remember { FocusRequester() }
    val firstCategoryId = state.categories.firstOrNull()?.id
    RequestInitialFocus(firstCategoryFocus, enabled = isTv && state.categories.isNotEmpty())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumenColors.Background)
            .then(if (isTv) Modifier else Modifier.safeDrawingPadding()),
    ) {
        HomeHeader(
            state = state,
            isTv = isTv,
            onOpenSearch = onOpenSearch,
            onOpenAll = onOpenAll,
            onOpenFavorites = onOpenFavorites,
            onOpenHistory = onOpenHistory,
        )
        when {
            state.isLoading -> LoadingState(isTv, Modifier.fillMaxWidth().weight(1f))
            state.hasError -> ErrorState(isTv, viewModel::load, Modifier.fillMaxWidth().weight(1f))
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(if (isTv) 240.dp else 150.dp),
                state = gridState,
                contentPadding = PaddingValues(
                    start = if (isTv) 32.dp else 16.dp,
                    end = if (isTv) 32.dp else 16.dp,
                    top = 8.dp,
                    bottom = 24.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().weight(1f).testTag(TestTags.HOME_GRID),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "section-categories") {
                    SectionHeader(text = stringResource(R.string.home_categories), isTv = isTv)
                }
                itemsIndexed(
                    items = state.categories,
                    key = { _, category -> "category-${category.id}" },
                ) { _, category ->
                    CategoryTile(
                        category = category,
                        isTv = isTv,
                        onClick = { onOpenCategory(category.id) },
                        modifier = Modifier.testTag(TestTags.CATEGORY_TILE),
                        focusRequester = if (isTv && category.id == firstCategoryId) {
                            firstCategoryFocus
                        } else {
                            null
                        },
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }, key = "section-countries") {
                    SectionHeader(text = stringResource(R.string.home_countries), isTv = isTv)
                }
                itemsIndexed(
                    items = state.countries,
                    key = { _, country -> "country-${country.code}" },
                ) { _, country ->
                    CountryTile(
                        country = country,
                        isTv = isTv,
                        onClick = { onOpenCountry(country.code) },
                        modifier = Modifier.testTag(TestTags.COUNTRY_TILE),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    state: HomeUiState,
    isTv: Boolean,
    onOpenSearch: () -> Unit,
    onOpenAll: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(
            start = if (isTv) 32.dp else 16.dp,
            end = if (isTv) 32.dp else 16.dp,
            top = if (isTv) 24.dp else 12.dp,
            bottom = 4.dp,
        ),
    ) {
        Text(
            text = stringResource(R.string.app_name),
            color = LumenColors.TextPrimary,
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = stringResource(R.string.app_tagline),
            color = LumenColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (isTv) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.tv_hint),
                color = LumenColors.TextSecondary,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ActionButton(isTv = isTv, onClick = onOpenSearch) {
                Text(text = stringResource(R.string.home_actions_search))
            }
            ActionButton(isTv = isTv, onClick = onOpenAll) {
                Text(text = stringResource(R.string.home_action_all_count, state.totalChannels))
            }
            ActionButton(isTv = isTv, onClick = onOpenFavorites) {
                Text(text = stringResource(R.string.home_action_favorites_count, state.favoritesCount))
            }
            ActionButton(isTv = isTv, onClick = onOpenHistory) {
                Text(text = stringResource(R.string.home_action_history_count, state.historyCount))
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String, isTv: Boolean) {
    Text(
        text = text,
        color = LumenColors.TextPrimary,
        style = if (isTv) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}
