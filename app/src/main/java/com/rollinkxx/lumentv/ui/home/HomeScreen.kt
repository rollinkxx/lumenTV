package com.rollinkxx.lumentv.ui.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.ChannelFilter
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.ui.browse.BrowsePanel
import com.rollinkxx.lumentv.ui.browse.compactChannelCount
import com.rollinkxx.lumentv.ui.browse.floatingDrawer
import com.rollinkxx.lumentv.ui.components.ActionButton
import com.rollinkxx.lumentv.ui.components.CategoryTile
import com.rollinkxx.lumentv.ui.components.ChannelCard
import com.rollinkxx.lumentv.ui.components.CountryTile
import com.rollinkxx.lumentv.ui.components.RequestInitialFocus
import com.rollinkxx.lumentv.ui.components.SectionLabel
import com.rollinkxx.lumentv.ui.components.StatusPill
import com.rollinkxx.lumentv.ui.theme.LumenColors
import com.rollinkxx.lumentv.ui.theme.LumenShapes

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
    onOpenCategoryPicker: () -> Unit = {},
    onOpenCountryPicker: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    onOpenChannelVariant: ((Channel, Int) -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val searchFocus = remember { FocusRequester() }
    val drawerFocus = remember { FocusRequester() }
    var drawerOpen by remember { mutableStateOf(true) }
    // The open drawer covers the hero, so the remote starts on the drawer header.
    RequestInitialFocus(drawerFocus, enabled = isTv && drawerOpen && !state.isLoading)
    RequestInitialFocus(searchFocus, enabled = isTv && !drawerOpen && !state.isLoading)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumenColors.Background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            LumenColors.Primary.copy(alpha = 0.22f),
                            LumenColors.Background,
                            LumenColors.BackgroundDeep,
                        ),
                    ),
                ),
        )
        if (isTv) {
            HomeContent(
                modifier = Modifier.fillMaxSize(),
                state = state,
                isTv = true,
                searchFocus = searchFocus,
                onOpenSearch = onOpenSearch,
                onOpenAll = onOpenAll,
                onOpenFavorites = onOpenFavorites,
                onOpenHistory = onOpenHistory,
                onOpenCategory = onOpenCategory,
                onOpenCountry = onOpenCountry,
                onOpenChannel = onOpenChannel,
                onToggleDrawer = { drawerOpen = !drawerOpen },
                drawerOpen = drawerOpen,
            )
            if (drawerOpen) {
                BrowsePanel(
                    isTv = true,
                    title = stringResource(R.string.browse_title_short),
                    subtitle = compactChannelCount(state.totalChannels),
                    countryLabel = stringResource(R.string.country_default),
                    filter = state.filter,
                    onFilter = viewModel::setFilter,
                    channels = state.pool,
                    totalCount = state.featuredCount,
                    isLoading = state.isLoading,
                    hasError = state.hasError,
                    favorites = state.favorites,
                    failed = state.failed,
                    deviceVerified = state.deviceVerified,
                    currentChannelId = null,
                    onReload = viewModel::load,
                    onOpenChannel = onOpenChannel,
                    onOpenVariant = onOpenChannelVariant,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onSearch = onOpenSearch,
                    onCategories = onOpenCategoryPicker,
                    onFavorites = onOpenFavorites,
                    onSettings = onOpenSettings,
                    onInfo = onOpenAbout,
                    onPower = onRequestExit,
                    onCountry = onOpenCountryPicker,
                    showReloadFooter = false,
                    initialFocusRequester = drawerFocus,
                    listTag = TestTags.HOME_DRAWER_LIST,
                    rowTag = TestTags.HOME_CHANNEL,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .floatingDrawer()
                        .testTag(TestTags.HOME_DRAWER),
                )
            }
        } else {
            BrowsePanel(
                isTv = false,
                title = stringResource(R.string.browse_title),
                subtitle = compactChannelCount(state.totalChannels),
                countryLabel = stringResource(R.string.country_default),
                filter = state.filter,
                onFilter = viewModel::setFilter,
                channels = state.featured,
                totalCount = state.featuredCount,
                isLoading = state.isLoading,
                hasError = state.hasError,
                favorites = state.favorites,
                failed = state.failed,
                deviceVerified = state.deviceVerified,
                currentChannelId = null,
                onReload = viewModel::load,
                onOpenChannel = onOpenChannel,
                onOpenVariant = onOpenChannelVariant,
                onToggleFavorite = viewModel::toggleFavorite,
                onSearch = onOpenSearch,
                onCategories = onOpenCategoryPicker,
                onFavorites = onOpenFavorites,
                onSettings = onOpenSettings,
                onInfo = onOpenAbout,
                onPower = onRequestExit,
                onCountry = onOpenCountryPicker,
                modifier = Modifier.fillMaxSize().safeDrawingPadding(),
                listTag = TestTags.HOME_GRID,
                rowTag = TestTags.HOME_CHANNEL,
                channelsLabel = stringResource(R.string.home_featured),
                leadingContent = {
                    phoneHeroItems(
                        state = state,
                        onOpenSearch = onOpenSearch,
                        onOpenAll = onOpenAll,
                        onOpenFavorites = onOpenFavorites,
                        onOpenHistory = onOpenHistory,
                        onOpenCategoryPicker = onOpenCategoryPicker,
                    )
                    homeSections(
                        state = state,
                        isTv = false,
                        onOpenCategory = onOpenCategory,
                        onOpenCountry = onOpenCountry,
                        onOpenChannel = onOpenChannel,
                    )
                },
            )
        }
    }
}

/** TV home behind the open drawer: hero, then the channel sections. */
@Composable
private fun HomeContent(
    modifier: Modifier,
    state: HomeUiState,
    isTv: Boolean,
    searchFocus: FocusRequester,
    onOpenSearch: () -> Unit,
    onOpenAll: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenCountry: (String) -> Unit,
    onOpenChannel: (Channel) -> Unit,
    onToggleDrawer: (() -> Unit)?,
    drawerOpen: Boolean,
) {
    Column(modifier = modifier) {
        HomeHero(
            state = state,
            isTv = isTv,
            onOpenSearch = onOpenSearch,
            onOpenAll = onOpenAll,
            onOpenFavorites = onOpenFavorites,
            onOpenHistory = onOpenHistory,
            onToggleDrawer = onToggleDrawer,
            drawerOpen = drawerOpen,
            searchFocusRequester = searchFocus,
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag(TestTags.HOME_GRID),
        ) {
            homeSections(
                state = state,
                isTv = true,
                onOpenCategory = onOpenCategory,
                onOpenCountry = onOpenCountry,
                onOpenChannel = onOpenChannel,
            )
        }
    }
}

/** Search and action pills that scroll with the phone channel list. */
private fun LazyListScope.phoneHeroItems(
    state: HomeUiState,
    onOpenSearch: () -> Unit,
    onOpenAll: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCategoryPicker: () -> Unit,
) {
    item(key = "phone-search") {
        Column(modifier = Modifier.fillMaxWidth().testTag(TestTags.HOME_HERO)) {
            HomeSearchPill(
                onClick = onOpenSearch,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            StatusPill(
                text = stringResource(
                    R.string.home_hero_stats_compact,
                    state.totalChannels,
                    state.verifiedChannels,
                    state.geoChannels,
                ),
                color = LumenColors.Accent,
            )
        }
    }
    item(key = "phone-actions") {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag(TestTags.HOME_ACTIONS),
        ) {
            HomeActionPill(
                text = stringResource(R.string.home_action_all_count, state.totalChannels),
                selected = state.filter == ChannelFilter.ALL,
                isTv = false,
                onClick = onOpenAll,
            )
            HomeActionPill(
                text = stringResource(
                    R.string.home_action_favorites_count,
                    state.favoritesCount,
                ),
                selected = false,
                isTv = false,
                onClick = onOpenFavorites,
            )
            HomeActionPill(
                text = stringResource(R.string.home_action_history_count, state.historyCount),
                selected = false,
                isTv = false,
                onClick = onOpenHistory,
            )
            HomeActionPill(
                text = stringResource(R.string.rail_categories),
                selected = false,
                isTv = false,
                onClick = onOpenCategoryPicker,
                modifier = Modifier.testTag(TestTags.HOME_ACTION_CATEGORIES),
            )
            HomeActionPill(
                text = stringResource(R.string.rail_search),
                selected = false,
                isTv = false,
                onClick = onOpenSearch,
            )
        }
    }
}

@Composable
private fun HomeSearchPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    Surface(
        onClick = onClick,
        shape = LumenShapes.Pill,
        color = LumenColors.Panel,
        border = BorderStroke(1.dp, LumenColors.Outline),
        modifier = modifier.then(
            if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = LumenColors.Primary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.home_search_hint),
                color = LumenColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
    onToggleDrawer: (() -> Unit)?,
    drawerOpen: Boolean,
    searchFocusRequester: FocusRequester,
) {
    val actionsScroll = rememberScrollState()
    val showActionsFade by remember { derivedStateOf { actionsScroll.canScrollForward } }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (isTv) 24.dp else 16.dp,
                end = if (isTv) 24.dp else 16.dp,
                top = if (isTv) 18.dp else 12.dp,
                bottom = 8.dp,
            )
            .testTag(TestTags.HOME_HERO),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.app_name),
                color = LumenColors.TextPrimary,
                fontSize = if (isTv) 26.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            StatusPill(
                text = stringResource(
                    R.string.home_hero_stats,
                    state.totalChannels,
                    state.verifiedChannels,
                    state.geoChannels,
                ),
                color = LumenColors.Accent,
            )
            if (onToggleDrawer != null) {
                Spacer(Modifier.width(8.dp))
                ActionButton(isTv, onToggleDrawer) {
                    Text(
                        text = stringResource(
                            if (drawerOpen) R.string.browse_close else R.string.browse_open,
                        ),
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.app_tagline),
            color = LumenColors.TextSecondary,
            fontSize = 12.sp,
            maxLines = 1,
        )
        Spacer(Modifier.height(10.dp))
        HomeSearchPill(
            onClick = onOpenSearch,
            modifier = Modifier.fillMaxWidth(if (isTv) 0.6f else 1f),
            focusRequester = searchFocusRequester,
        )
        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(actionsScroll)
                    .testTag(TestTags.HOME_ACTIONS),
            ) {
                HomeActionPill(
                    text = stringResource(R.string.home_action_all_count, state.totalChannels),
                    selected = state.filter == ChannelFilter.ALL,
                    isTv = isTv,
                    onClick = onOpenAll,
                )
                HomeActionPill(
                    text = stringResource(
                        R.string.home_action_favorites_count,
                        state.favoritesCount,
                    ),
                    selected = false,
                    isTv = isTv,
                    onClick = onOpenFavorites,
                )
                HomeActionPill(
                    text = stringResource(
                        R.string.home_action_history_count,
                        state.historyCount,
                    ),
                    selected = false,
                    isTv = isTv,
                    onClick = onOpenHistory,
                )
                Spacer(Modifier.width(28.dp))
            }
            if (showActionsFade) {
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
    }
}

private fun LazyListScope.homeSections(
    state: HomeUiState,
    isTv: Boolean,
    onOpenCategory: (String) -> Unit,
    onOpenCountry: (String) -> Unit,
    onOpenChannel: (Channel) -> Unit,
) {
    item(key = "section-indonesia") {
        SectionLabel(
            text = stringResource(R.string.home_indonesia),
            trailing = stringResource(R.string.channel_count, state.indonesia.size),
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
        )
    }
    item(key = "indonesia-row") {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.HOME_INDONESIA),
        ) {
            items(state.indonesia, key = { "indonesia-${it.id}" }) { channel ->
                ChannelCard(
                    channel = channel,
                    isTv = isTv,
                    isFavorite = channel.id in state.favorites,
                    hasFailed = channel.id in state.failed,
                    isDeviceVerified = channel.id in state.deviceVerified,
                    onClick = { onOpenChannel(channel) },
                    modifier = Modifier
                        .width(if (isTv) 190.dp else 150.dp)
                        .testTag(TestTags.HOME_CHANNEL),
                )
            }
        }
    }
    item(key = "section-categories") {
        SectionLabel(
            text = stringResource(R.string.home_categories),
            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
        )
    }
    item(key = "category-row") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.categories, key = { "category-${it.id}" }) { category ->
                CategoryTile(
                    category = category,
                    isTv = isTv,
                    onClick = { onOpenCategory(category.id) },
                    modifier = Modifier
                        .width(if (isTv) 190.dp else 150.dp)
                        .testTag(TestTags.CATEGORY_TILE),
                )
            }
        }
    }
    item(key = "section-countries") {
        SectionLabel(
            text = stringResource(R.string.home_countries),
            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
        )
    }
    item(key = "country-row") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.countries.take(COUNTRY_LIMIT), key = { "country-${it.code}" }) { country ->
                CountryTile(
                    country = country,
                    isTv = isTv,
                    onClick = { onOpenCountry(country.code) },
                    modifier = Modifier
                        .width(if (isTv) 190.dp else 150.dp)
                        .testTag(TestTags.COUNTRY_TILE),
                )
            }
        }
    }
}

@Composable
private fun HomeActionPill(
    text: String,
    selected: Boolean,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (selected) LumenColors.Green else LumenColors.Primary
    Surface(
        onClick = onClick,
        shape = LumenShapes.Pill,
        color = accent.copy(alpha = if (selected) 0.95f else 0.28f),
        border = BorderStroke(1.dp, LumenColors.Outline),
        modifier = modifier,
    ) {
        Text(
            text = text,
            color = if (selected) LumenColors.BackgroundDeep else LumenColors.TextLight,
            fontSize = if (isTv) 13.sp else 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

private const val COUNTRY_LIMIT = 30
