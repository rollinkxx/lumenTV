package com.rollinkxx.lumentv.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.ui.components.ChannelRow
import com.rollinkxx.lumentv.ui.components.EmptyState
import com.rollinkxx.lumentv.ui.components.LumenChip
import com.rollinkxx.lumentv.ui.components.LumenLogo
import com.rollinkxx.lumentv.ui.components.VerifiedEmptyState
import com.rollinkxx.lumentv.ui.theme.LumenColors
import com.rollinkxx.lumentv.ui.theme.LumenShapes

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    isTv: Boolean,
    onBack: () -> Unit,
    onOpenChannel: (Channel) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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
                start = if (isTv) 28.dp else 12.dp,
                end = if (isTv) 28.dp else 12.dp,
                top = if (isTv) 20.dp else 10.dp,
                bottom = 6.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onBack,
                shape = LumenShapes.Circle,
                color = LumenColors.Panel,
                modifier = Modifier.size(34.dp).testTag(TestTags.BACK_BUTTON),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = LumenColors.TextLight,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            LumenLogo(size = 30.dp)
            Spacer(Modifier.width(10.dp))
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(fieldFocus)
                    .testTag(TestTags.SEARCH_FIELD),
                singleLine = true,
                shape = LumenShapes.Pill,
                label = { Text(text = stringResource(R.string.search_title)) },
                placeholder = { Text(text = stringResource(R.string.search_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = LumenColors.Accent,
                    )
                },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = ImeAction.Search,
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = LumenColors.Panel,
                    unfocusedContainerColor = LumenColors.Panel,
                    focusedBorderColor = LumenColors.Accent,
                    unfocusedBorderColor = LumenColors.Outline,
                    focusedTextColor = LumenColors.TextPrimary,
                    unfocusedTextColor = LumenColors.TextPrimary,
                    focusedLabelColor = LumenColors.Accent,
                    unfocusedLabelColor = LumenColors.TextSecondary,
                    cursorColor = LumenColors.Accent,
                ),
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = stringResource(R.string.search_clear),
                                tint = LumenColors.TextSecondary,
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
                    start = if (isTv) 28.dp else 12.dp,
                    end = if (isTv) 28.dp else 12.dp,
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
                accent = LumenColors.Accent,
                modifier = Modifier.testTag(TestTags.FILTER_VERIFIED),
            )
            LumenChip(
                text = stringResource(R.string.filter_all),
                selected = !state.verifiedOnly,
                isTv = isTv,
                onClick = { viewModel.setVerifiedOnly(false) },
                accent = LumenColors.Green,
                modifier = Modifier.testTag(TestTags.FILTER_ALL),
            )
            Spacer(Modifier.width(4.dp))
            if (state.totalMatches > 0) {
                Text(
                    text = stringResource(R.string.search_results_count, state.totalMatches),
                    color = LumenColors.TextSecondary,
                    fontSize = 12.sp,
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
            else -> LazyColumn(
                contentPadding = PaddingValues(
                    start = if (isTv) 28.dp else 10.dp,
                    end = if (isTv) 28.dp else 10.dp,
                    top = 4.dp,
                    bottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag(TestTags.CHANNEL_GRID),
            ) {
                items(items = state.results, key = { channel -> channel.id }) { channel ->
                    ChannelRow(
                        channel = channel,
                        isTv = isTv,
                        isFavorite = channel.id in state.favorites,
                        hasFailed = channel.id in state.failed,
                        isDeviceVerified = channel.id in state.deviceVerified,
                        onRemove = { viewModel.toggleFavorite(channel.id) },
                        onClick = { onOpenChannel(channel) },
                        modifier = Modifier.testTag(TestTags.CHANNEL_TILE),
                    )
                }
            }
        }
    }
}
