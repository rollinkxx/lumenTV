package com.rollinkxx.lumentv.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.ChannelFilter
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.ui.components.ActionButton
import com.rollinkxx.lumentv.ui.components.ChannelTile
import com.rollinkxx.lumentv.ui.components.EmptyState
import com.rollinkxx.lumentv.ui.components.ErrorState
import com.rollinkxx.lumentv.ui.components.LoadingState
import com.rollinkxx.lumentv.ui.components.LumenChip
import com.rollinkxx.lumentv.ui.components.RequestInitialFocus
import com.rollinkxx.lumentv.ui.components.VerifiedEmptyState
import com.rollinkxx.lumentv.ui.theme.LumenColors

@Composable
fun ChannelListScreen(
    viewModel: ChannelListViewModel,
    isTv: Boolean,
    onBack: () -> Unit,
    onOpenChannel: (Channel) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()
    val firstChannelFocus = remember { FocusRequester() }
    val firstChannelId = state.channels.firstOrNull()?.id
    RequestInitialFocus(firstChannelFocus, enabled = isTv && state.channels.isNotEmpty())

    val screenTitle = state.title.ifBlank {
        when (viewModel.source) {
            ListSource.All -> stringResource(R.string.all_channels_title)
            ListSource.Favorites -> stringResource(R.string.favorites_title)
            ListSource.History -> stringResource(R.string.history_title)
            else -> stringResource(R.string.app_name)
        }
    }
    val emptyMessage = when (viewModel.source) {
        ListSource.Favorites -> stringResource(R.string.favorites_empty)
        ListSource.History -> stringResource(R.string.history_empty)
        else -> stringResource(R.string.channel_list_empty)
    }
    val showClearHistory = viewModel.source == ListSource.History && state.channels.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumenColors.Background)
            .then(if (isTv) Modifier else Modifier.safeDrawingPadding()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                start = if (isTv) 32.dp else 16.dp,
                end = if (isTv) 32.dp else 16.dp,
                top = if (isTv) 24.dp else 12.dp,
                bottom = 6.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionButton(
                isTv = isTv,
                onClick = onBack,
                modifier = Modifier.testTag(TestTags.BACK_BUTTON),
            ) {
                Text(text = stringResource(R.string.back))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = screenTitle,
                    color = LumenColors.TextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (state.filter == ChannelFilter.ALL) {
                        stringResource(R.string.channel_count, state.totalCount)
                    } else {
                        stringResource(
                            R.string.home_hero_stats,
                            state.channels.size,
                            state.channels.count { it.isVerified },
                            state.channels.count { it.isGeo },
                        )
                    },
                    color = LumenColors.TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            if (showClearHistory) {
                ActionButton(isTv = isTv, onClick = viewModel::clearHistory) {
                    Text(text = stringResource(R.string.clear_history))
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (isTv) 32.dp else 16.dp,
                    end = if (isTv) 32.dp else 16.dp,
                    bottom = 8.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LumenChip(
                text = stringResource(R.string.filter_verified),
                selected = state.filter == ChannelFilter.VERIFIED,
                isTv = isTv,
                onClick = { viewModel.setFilter(ChannelFilter.VERIFIED) },
                accent = LumenColors.Teal,
                modifier = Modifier.testTag(TestTags.FILTER_VERIFIED),
            )
            LumenChip(
                text = stringResource(R.string.filter_indonesia),
                selected = state.filter == ChannelFilter.INDONESIA,
                isTv = isTv,
                onClick = { viewModel.setFilter(ChannelFilter.INDONESIA) },
                accent = LumenColors.Gold,
                modifier = Modifier.testTag(TestTags.FILTER_INDONESIA),
            )
            LumenChip(
                text = stringResource(R.string.filter_all),
                selected = state.filter == ChannelFilter.ALL,
                isTv = isTv,
                onClick = { viewModel.setFilter(ChannelFilter.ALL) },
                modifier = Modifier.testTag(TestTags.FILTER_ALL),
            )
        }
        when {
            state.isLoading -> LoadingState(isTv, Modifier.fillMaxWidth().weight(1f))
            state.hasError -> ErrorState(isTv, viewModel::load, Modifier.fillMaxWidth().weight(1f))
            state.channels.isEmpty() -> {
                if (state.filter != ChannelFilter.ALL && state.totalCount > 0) {
                    VerifiedEmptyState(
                        isTv = isTv,
                        onShowAll = { viewModel.setFilter(ChannelFilter.ALL) },
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                } else {
                    EmptyState(emptyMessage, Modifier.fillMaxWidth().weight(1f))
                }
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(if (isTv) 220.dp else 140.dp),
                state = gridState,
                contentPadding = PaddingValues(
                    start = if (isTv) 32.dp else 16.dp,
                    end = if (isTv) 32.dp else 16.dp,
                    top = 4.dp,
                    bottom = 24.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().weight(1f).testTag(TestTags.CHANNEL_GRID),
            ) {
                itemsIndexed(
                    items = state.channels,
                    key = { _, channel -> channel.id },
                ) { _, channel ->
                    ChannelTile(
                        channel = channel,
                        isTv = isTv,
                        isFavorite = channel.id in state.favorites,
                        hasFailed = channel.id in state.failed,
                        isDeviceVerified = channel.id in state.deviceVerified,
                        onClick = { onOpenChannel(channel) },
                        modifier = Modifier.testTag(TestTags.CHANNEL_TILE),
                        focusRequester = if (isTv && channel.id == firstChannelId) {
                            firstChannelFocus
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}
