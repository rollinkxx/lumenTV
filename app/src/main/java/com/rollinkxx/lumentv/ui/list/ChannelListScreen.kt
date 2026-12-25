package com.rollinkxx.lumentv.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.ui.browse.BrowseActions
import com.rollinkxx.lumentv.ui.browse.BrowsePanel
import com.rollinkxx.lumentv.ui.browse.compactChannelCount
import com.rollinkxx.lumentv.ui.components.ActionButton
import com.rollinkxx.lumentv.ui.components.LumenLogo
import com.rollinkxx.lumentv.ui.components.StatusPill
import com.rollinkxx.lumentv.ui.theme.LumenColors
import com.rollinkxx.lumentv.ui.theme.LumenShapes

@Composable
fun ChannelListScreen(
    viewModel: ChannelListViewModel,
    isTv: Boolean,
    onBack: () -> Unit,
    onOpenChannel: (Channel) -> Unit,
    actions: BrowseActions = BrowseActions(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val screenTitle = state.title.ifBlank {
        when (viewModel.source) {
            ListSource.All -> stringResource(R.string.all_channels_title)
            ListSource.Favorites -> stringResource(R.string.favorites_title)
            ListSource.History -> stringResource(R.string.history_title)
            else -> stringResource(R.string.app_name)
        }
    }
    val heroSubtitle = stringResource(
        R.string.home_hero_stats,
        state.channels.size,
        state.channels.count { it.isVerified },
        state.channels.count { it.isGeo },
    )
    val compactSubtitle = compactChannelCount(state.totalCount)
    val listSubtitle = stringResource(
        R.string.list_stats,
        state.channels.size,
        state.channels.count { it.isVerified },
    )
    val showClearHistory = viewModel.source == ListSource.History && state.channels.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumenColors.Background)
            .then(if (isTv) Modifier else Modifier.safeDrawingPadding()),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            LumenColors.Primary.copy(alpha = 0.18f),
                            LumenColors.Background,
                            LumenColors.BackgroundDeep,
                        ),
                    ),
                ),
        )
        if (isTv) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight().padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LumenLogo(size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = screenTitle,
                            color = LumenColors.TextPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    StatusPill(text = heroSubtitle, color = LumenColors.Accent, fontSize = 11.sp)
                    Text(
                        text = stringResource(R.string.tv_hint),
                        color = LumenColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (showClearHistory) {
                        ActionButton(isTv = true, onClick = viewModel::clearHistory) {
                            Text(text = stringResource(R.string.clear_history))
                        }
                    }
                }
                BrowsePanel(
                    isTv = true,
                    title = screenTitle,
                    subtitle = compactSubtitle,
                    filter = state.filter,
                    onFilter = viewModel::setFilter,
                    channels = state.channels,
                    totalCount = state.totalCount,
                    isLoading = state.isLoading,
                    hasError = state.hasError,
                    favorites = state.favorites,
                    failed = state.failed,
                    deviceVerified = state.deviceVerified,
                    currentChannelId = null,
                    onReload = viewModel::load,
                    onOpenChannel = onOpenChannel,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onSearch = actions.onSearch,
                    onCategories = actions.onCategories,
                    onFavorites = actions.onFavorites,
                    onSettings = actions.onSettings,
                    onInfo = actions.onInfo,
                    onExit = actions.onExit,
                    onBack = onBack,
                    listTag = TestTags.CHANNEL_GRID,
                    rowTag = TestTags.CHANNEL_TILE,
                    modifier = Modifier
                        .width(330.dp)
                        .fillMaxHeight()
                        .clip(LumenShapes.Panel)
                        .background(LumenColors.Panel.copy(alpha = 0.97f)),
                )
            }
        } else {
            BrowsePanel(
                isTv = false,
                title = screenTitle,
                subtitle = listSubtitle,
                subtitleSize = 9.sp,
                filter = state.filter,
                onFilter = viewModel::setFilter,
                channels = state.channels,
                totalCount = state.totalCount,
                isLoading = state.isLoading,
                hasError = state.hasError,
                favorites = state.favorites,
                failed = state.failed,
                deviceVerified = state.deviceVerified,
                currentChannelId = null,
                onReload = viewModel::load,
                onOpenChannel = onOpenChannel,
                onToggleFavorite = viewModel::toggleFavorite,
                onSearch = actions.onSearch,
                onCategories = actions.onCategories,
                onFavorites = actions.onFavorites,
                onSettings = actions.onSettings,
                onInfo = actions.onInfo,
                onExit = actions.onExit,
                onBack = onBack,
                modifier = Modifier.fillMaxSize().background(Color.Transparent),
                listTag = TestTags.CHANNEL_GRID,
                rowTag = TestTags.CHANNEL_TILE,
            )
        }
    }
}
