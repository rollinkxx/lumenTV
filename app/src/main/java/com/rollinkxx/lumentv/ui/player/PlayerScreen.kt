package com.rollinkxx.lumentv.ui.player

import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.ui.components.ActionButton
import com.rollinkxx.lumentv.ui.components.RequestInitialFocus
import com.rollinkxx.lumentv.ui.theme.LumenColors

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    isTv: Boolean,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onHostStart() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onHostStop() }

    val backFocus = remember { FocusRequester() }
    RequestInitialFocus(backFocus, enabled = isTv)

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { context ->
                PlayerView(context).apply {
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { view -> viewModel.bindPlayerView(view) },
            modifier = Modifier.fillMaxSize().testTag(TestTags.PLAYER_SURFACE),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xCC000000), Color.Transparent),
                    ),
                )
                .padding(if (isTv) 24.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionButton(
                isTv = isTv,
                onClick = onClose,
                modifier = Modifier.focusRequester(backFocus).testTag(TestTags.BACK_BUTTON),
            ) {
                Text(text = stringResource(R.string.back))
            }
            if (state.channel != null) {
                Spacer(Modifier.width(10.dp))
                ActionButton(
                    isTv = isTv,
                    onClick = viewModel::toggleFavorite,
                    modifier = Modifier.testTag(TestTags.FAVORITE_BUTTON),
                ) {
                    Text(
                        text = stringResource(
                            if (state.isFavorite) R.string.favorite_remove else R.string.favorite_add,
                        ),
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.title.ifBlank { stringResource(R.string.player_unknown_channel) },
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (state.streams.size > 1) {
                    Text(
                        text = stringResource(
                            R.string.player_stream_position,
                            state.currentStreamIndex + 1,
                            state.streams.size,
                        ),
                        color = LumenColors.TextSecondary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        if (state.isBuffering && state.failure == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .testTag(TestTags.PLAYER_BUFFERING),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = LumenColors.Gold)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.player_buffering),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        if (state.isReady) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(1.dp)
                    .testTag(TestTags.PLAYER_READY),
            )
        }

        if (state.failure != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(24.dp)
                    .testTag(TestTags.PLAYER_ERROR),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.player_error_title),
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = when (state.failure) {
                        PlayerFailure.NoStream -> stringResource(R.string.player_no_stream)
                        else -> stringResource(R.string.player_error_hint)
                    },
                    color = LumenColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionButton(isTv = isTv, onClick = viewModel::retry) {
                        Text(text = stringResource(R.string.retry))
                    }
                    ActionButton(isTv = isTv, onClick = onClose) {
                        Text(text = stringResource(R.string.back))
                    }
                }
            }
        }

        if (state.streams.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xCC000000)),
                        ),
                    )
                    .padding(if (isTv) 24.dp else 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(state.streams) { index, stream ->
                    val label = stream.quality ?: stringResource(R.string.player_stream_n, index + 1)
                    ActionButton(
                        isTv = isTv,
                        onClick = { viewModel.selectStream(index) },
                    ) {
                        Text(
                            text = if (index == state.currentStreamIndex) {
                                stringResource(R.string.player_stream_current, label)
                            } else {
                                label
                            },
                        )
                    }
                }
            }
        }
    }
}
