package com.rollinkxx.lumentv.ui.search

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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.ui.components.ActionButton
import com.rollinkxx.lumentv.ui.components.ChannelTile
import com.rollinkxx.lumentv.ui.components.EmptyState
import com.rollinkxx.lumentv.ui.components.LumenChip
import com.rollinkxx.lumentv.ui.components.VerifiedEmptyState
import com.rollinkxx.lumentv.ui.theme.LumenColors

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    isTv: Boolean,
    onBack: () -> Unit,
    onOpenChannel: (Channel) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()
    val fieldFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { fieldFocus.requestFocus() }
    }

    val hint = when {
        state.query.trim().length < 2 -> stringResource(R.string.search_min_chars)
        state.isSearching -> stringResource(R.string.search_searching)
        state.results.isEmpty() && state.totalMatches == 0 -> stringResource(R.string.search_empty)
        else -> null
    }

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
                bottom = 8.dp,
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
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(fieldFocus)
                    .testTag(TestTags.SEARCH_FIELD),
                singleLine = true,
                label = { Text(text = stringResource(R.string.search_title)) },
                placeholder = { Text(text = stringResource(R.string.search_hint)) },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = ImeAction.Search,
                ),
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = stringResource(R.string.search_clear),
                            )
                        }
                    }
                },
            )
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
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LumenChip(
                text = stringResource(R.string.filter_verified),
                selected = state.verifiedOnly,
                isTv = isTv,
                onClick = { viewModel.setVerifiedOnly(true) },
                accent = LumenColors.Teal,
                modifier = Modifier.testTag(TestTags.FILTER_VERIFIED),
            )
            LumenChip(
                text = stringResource(R.string.filter_all),
                selected = !state.verifiedOnly,
                isTv = isTv,
                onClick = { viewModel.setVerifiedOnly(false) },
                modifier = Modifier.testTag(TestTags.FILTER_ALL),
            )
            Spacer(Modifier.width(4.dp))
            if (state.totalMatches > 0) {
                Text(
                    text = stringResource(R.string.search_results_count, state.totalMatches),
                    color = LumenColors.TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        when {
            hint != null -> EmptyState(hint, Modifier.fillMaxWidth().weight(1f))
            state.verifiedOnly && state.results.isEmpty() -> VerifiedEmptyState(
                isTv = isTv,
                onShowAll = { viewModel.setVerifiedOnly(false) },
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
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
                items(
                    items = state.results,
                    key = { channel -> channel.id },
                ) { channel ->
                    ChannelTile(
                        channel = channel,
                        isTv = isTv,
                        isFavorite = channel.id in state.favorites,
                        hasFailed = channel.id in state.failed,
                        onClick = { onOpenChannel(channel) },
                        modifier = Modifier.testTag(TestTags.CHANNEL_TILE),
                    )
                }
            }
        }
    }
}
