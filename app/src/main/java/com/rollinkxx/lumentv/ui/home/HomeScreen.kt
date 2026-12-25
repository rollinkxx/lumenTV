package com.rollinkxx.lumentv.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.ChannelFilter
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.ui.components.ActionButton
import com.rollinkxx.lumentv.ui.components.CategoryTile
import com.rollinkxx.lumentv.ui.components.ChannelTile
import com.rollinkxx.lumentv.ui.components.CountryTile
import com.rollinkxx.lumentv.ui.components.ErrorState
import com.rollinkxx.lumentv.ui.components.LoadingState
import com.rollinkxx.lumentv.ui.components.LumenChip
import com.rollinkxx.lumentv.ui.components.RequestInitialFocus
import com.rollinkxx.lumentv.ui.components.VerifiedEmptyState
import com.rollinkxx.lumentv.ui.theme.LumenColors
import com.rollinkxx.lumentv.ui.theme.categoryAccent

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
    onOpenChannel: (Channel) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()
    val searchFocus = remember { FocusRequester() }
    RequestInitialFocus(searchFocus, enabled = isTv && !state.isLoading)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumenColors.Background)
            .then(if (isTv) Modifier else Modifier.safeDrawingPadding()),
    ) {
        HomeHero(
            state = state,
            isTv = isTv,
            onOpenSearch = onOpenSearch,
            onOpenAll = onOpenAll,
            onOpenFavorites = onOpenFavorites,
            onOpenHistory = onOpenHistory,
            searchFocusRequester = searchFocus,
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
                    top = 4.dp,
                    bottom = 28.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().weight(1f).testTag(TestTags.HOME_GRID),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "filters") {
                    FilterRow(
                        state = state,
                        isTv = isTv,
                        onFilter = viewModel::setFilter,
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }, key = "section-indonesia") {
                    SectionHeader(text = stringResource(R.string.home_indonesia), isTv = isTv)
                }
                item(span = { GridItemSpan(maxLineSpan) }, key = "indonesia-row") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.testTag(TestTags.HOME_INDONESIA),
                    ) {
                        items(state.indonesia, key = { "indonesia-${it.id}" }) { channel ->
                            ChannelTile(
                                channel = channel,
                                isTv = isTv,
                                isFavorite = false,
                                hasFailed = false,
                                isDeviceVerified = channel.id in state.deviceVerified,
                                onClick = { onOpenChannel(channel) },
                                modifier = Modifier
                                    .width(if (isTv) 210.dp else 150.dp)
                                    .testTag(TestTags.HOME_CHANNEL),
                            )
                        }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }, key = "section-categories") {
                    SectionHeader(text = stringResource(R.string.home_categories), isTv = isTv)
                }
                item(span = { GridItemSpan(maxLineSpan) }, key = "category-chips") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.categories, key = { "category-chip-${it.id}" }) { category ->
                            LumenChip(
                                text = category.name,
                                selected = false,
                                isTv = isTv,
                                accent = categoryAccent(category.id),
                                onClick = { onOpenCategory(category.id) },
                            )
                        }
                    }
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
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }, key = "section-countries") {
                    SectionHeader(text = stringResource(R.string.home_countries), isTv = isTv)
                }
                item(span = { GridItemSpan(maxLineSpan) }, key = "country-chips") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.countries.take(COUNTRY_CHIP_LIMIT), key = { "country-chip-${it.code}" }) {
                            LumenChip(
                                text = it.name,
                                selected = false,
                                isTv = isTv,
                                accent = LumenColors.Sky,
                                onClick = { onOpenCountry(it.code) },
                            )
                        }
                    }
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
                item(span = { GridItemSpan(maxLineSpan) }, key = "section-featured") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionHeader(
                            text = stringResource(R.string.home_featured),
                            isTv = isTv,
                            modifier = Modifier.weight(1f),
                        )
                        ActionButton(isTv = isTv, onClick = onOpenAll) {
                            Text(
                                text = stringResource(
                                    R.string.home_action_all_count,
                                    state.featuredCount,
                                ),
                            )
                        }
                    }
                }
                if (state.featured.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "featured-empty") {
                        Box(modifier = Modifier.fillMaxWidth().height(220.dp)) {
                            VerifiedEmptyState(
                                isTv = isTv,
                                onShowAll = { viewModel.setFilter(ChannelFilter.ALL) },
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = state.featured,
                        key = { _, channel -> "featured-${channel.id}" },
                    ) { _, channel ->
                        ChannelTile(
                            channel = channel,
                            isTv = isTv,
                            isFavorite = false,
                            hasFailed = false,
                            isDeviceVerified = channel.id in state.deviceVerified,
                            onClick = { onOpenChannel(channel) },
                            modifier = Modifier.testTag(TestTags.HOME_CHANNEL),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHero(
    state: HomeUiState,
    isTv: Boolean,
    onOpenSearch: () -> Unit,
    onOpenAll: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    searchFocusRequester: FocusRequester,
) {
    val actionsScroll = rememberScrollState()
    val showActionsFade by remember {
        derivedStateOf { actionsScroll.canScrollForward }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        LumenColors.Gold.copy(alpha = 0.26f),
                        LumenColors.Sky.copy(alpha = 0.12f),
                        LumenColors.Background,
                    ),
                ),
            )
            .testTag(TestTags.HOME_HERO),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(if (isTv) 220.dp else 140.dp)
                .background(
                    Brush.radialGradient(
                        listOf(LumenColors.Gold.copy(alpha = 0.22f), LumenColors.Background.copy(alpha = 0f)),
                    ),
                ),
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(
                start = if (isTv) 32.dp else 16.dp,
                end = if (isTv) 32.dp else 16.dp,
                top = if (isTv) 24.dp else 14.dp,
                bottom = 14.dp,
            ),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        color = LumenColors.TextPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        color = LumenColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (state.totalChannels > 0) {
                    Text(
                        text = stringResource(
                            R.string.home_hero_stats,
                            state.totalChannels,
                            state.verifiedChannels,
                            state.geoChannels,
                        ),
                        color = LumenColors.Gold,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Surface(
                onClick = onOpenSearch,
                shape = RoundedCornerShape(50),
                color = LumenColors.Surface,
                modifier = Modifier.fillMaxWidth().focusRequester(searchFocusRequester),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = LumenColors.Gold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.home_search_hint),
                        color = LumenColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(actionsScroll),
                ) {
                    ActionButton(isTv = isTv, onClick = onOpenAll) {
                        Text(
                            text = stringResource(
                                R.string.home_action_all_count,
                                state.totalChannels,
                            ),
                        )
                    }
                    ActionButton(isTv = isTv, onClick = onOpenFavorites) {
                        Text(
                            text = stringResource(
                                R.string.home_action_favorites_count,
                                state.favoritesCount,
                            ),
                        )
                    }
                    ActionButton(isTv = isTv, onClick = onOpenHistory) {
                        Text(
                            text = stringResource(
                                R.string.home_action_history_count,
                                state.historyCount,
                            ),
                        )
                    }
                    // Keeps the last pill clear of the fade so it stays fully readable.
                    Spacer(Modifier.width(28.dp))
                }
                if (showActionsFade) {
                    // matchParentSize keeps the overlay at the pill row's height;
                    // fillMaxHeight alone would stretch the hero to the whole screen
                    // and push the channel grid out of view.
                    Box(modifier = Modifier.matchParentSize()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .width(28.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, LumenColors.Background),
                                    ),
                                )
                                .testTag(TestTags.HOME_ACTIONS_FADE),
                        )
                    }
                }
            }
            if (isTv) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.tv_hint),
                    color = LumenColors.TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun FilterRow(
    state: HomeUiState,
    isTv: Boolean,
    onFilter: (ChannelFilter) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LumenChip(
            text = stringResource(R.string.filter_verified),
            selected = state.filter == ChannelFilter.VERIFIED,
            isTv = isTv,
            onClick = { onFilter(ChannelFilter.VERIFIED) },
            accent = LumenColors.Teal,
            modifier = Modifier.testTag(TestTags.FILTER_VERIFIED),
        )
        LumenChip(
            text = stringResource(R.string.filter_indonesia),
            selected = state.filter == ChannelFilter.INDONESIA,
            isTv = isTv,
            onClick = { onFilter(ChannelFilter.INDONESIA) },
            accent = LumenColors.Gold,
            modifier = Modifier.testTag(TestTags.FILTER_INDONESIA),
        )
        LumenChip(
            text = stringResource(R.string.filter_all),
            selected = state.filter == ChannelFilter.ALL,
            isTv = isTv,
            onClick = { onFilter(ChannelFilter.ALL) },
            modifier = Modifier.testTag(TestTags.FILTER_ALL),
        )
    }
}

@Composable
private fun SectionHeader(text: String, isTv: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = LumenColors.TextPrimary,
        style = if (isTv) {
            MaterialTheme.typography.titleLarge
        } else {
            MaterialTheme.typography.titleMedium
        },
        modifier = modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}

private const val COUNTRY_CHIP_LIMIT = 40
