package com.rollinkxx.lumentv.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.model.StreamSource
import com.rollinkxx.lumentv.ui.components.ActionButton
import com.rollinkxx.lumentv.ui.theme.LumenColors
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    isTv: Boolean,
    isInPictureInPicture: Boolean = false,
    onMinimize: (() -> Unit)? = null,
    onReadyForPictureInPicture: (() -> Unit)? = null,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val deviceControls = remember(activity) { activity?.let { PlayerDeviceControls(it) } }
    val focusManager = LocalFocusManager.current
    val portrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT

    var brightness by remember(deviceControls) {
        mutableFloatStateOf(deviceControls?.initialBrightness ?: 0.5f)
    }
    var volumeIndex by remember(deviceControls) { mutableIntStateOf(deviceControls?.volume() ?: 0) }
    val maxVolume = deviceControls?.maxVolume ?: 1

    var controlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var indicator by remember { mutableStateOf<LevelIndicator?>(null) }
    var indicatorRelease by remember { mutableIntStateOf(0) }
    val backFocus = remember { FocusRequester() }

    LaunchedEffect(indicatorRelease) {
        if (indicatorRelease == 0) return@LaunchedEffect
        delay(INDICATOR_TIMEOUT_MS)
        indicator = null
    }

    fun keepControlsAlive() {
        interaction += 1
    }

    fun changeBrightness(value: Float, fromGesture: Boolean = false) {
        val next = value.coerceIn(0f, 1f)
        brightness = next
        deviceControls?.setBrightness(next)
        if (fromGesture) {
            indicator = LevelIndicator(LevelKind.Brightness, next)
        } else {
            keepControlsAlive()
        }
    }

    fun changeVolume(value: Float, fromGesture: Boolean = false) {
        val next = (value.coerceIn(0f, 1f) * maxVolume).roundToInt()
        volumeIndex = next
        deviceControls?.setVolume(next)
        if (fromGesture) {
            indicator = LevelIndicator(LevelKind.Volume, next.toFloat() / maxVolume)
        } else {
            keepControlsAlive()
        }
    }

    LaunchedEffect(controlsVisible, interaction) {
        if (!controlsVisible) return@LaunchedEffect
        delay(CONTROLS_TIMEOUT_MS)
        controlsVisible = false
        if (isTv) runCatching { focusManager.clearFocus() }
    }

    LaunchedEffect(controlsVisible, isTv, state.channel, state.failure) {
        if (!controlsVisible || !isTv) return@LaunchedEffect
        repeat(20) {
            if (runCatching { backFocus.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }

    LaunchedEffect(state.failure) {
        if (state.failure != null) controlsVisible = true
    }

    LaunchedEffect(state.isReady) {
        if (state.isReady) onReadyForPictureInPicture?.invoke()
    }

    LaunchedEffect(isInPictureInPicture) {
        if (!isInPictureInPicture) {
            controlsVisible = true
            keepControlsAlive()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onKeyEvent { event ->
                if (controlsVisible || event.type != KeyEventType.KeyDown) {
                    return@onKeyEvent false
                }
                when (event.key) {
                    Key.DirectionCenter, Key.Menu, Key.MediaPlayPause, Key.Spacebar -> {
                        controlsVisible = true
                        keepControlsAlive()
                        true
                    }
                    else -> false
                }
            },
    ) {
        Box(modifier = Modifier.fillMaxSize().testTag(TestTags.PLAYER_SURFACE))

        if (!isInPictureInPicture) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isTv) {
                            Modifier
                        } else {
                            Modifier.testTag(TestTags.PLAYER_GESTURE)
                        },
                    )
                    .pointerInput(Unit) {
                        detectTapGestures {
                            controlsVisible = !controlsVisible
                            keepControlsAlive()
                        }
                    }
                    .pointerInput(Unit) {
                        if (isTv) return@pointerInput
                        var kind = LevelKind.Brightness
                        var startValue = 0f
                        var lastValue = 0f
                        detectVerticalDragGestures(
                            onDragStart = { offset ->
                                kind = if (offset.x < size.width / 2f) {
                                    LevelKind.Brightness
                                } else {
                                    LevelKind.Volume
                                }
                                startValue = if (kind == LevelKind.Brightness) {
                                    brightness
                                } else {
                                    volumeIndex.toFloat() / maxVolume
                                }
                                lastValue = startValue
                                indicator = LevelIndicator(kind, startValue)
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val span = (size.height * GESTURE_SPAN_RATIO).coerceAtLeast(1f)
                                lastValue = (lastValue - dragAmount / span).coerceIn(0f, 1f)
                                if (kind == LevelKind.Brightness) {
                                    changeBrightness(lastValue, fromGesture = true)
                                } else {
                                    changeVolume(lastValue, fromGesture = true)
                                }
                            },
                            onDragEnd = { indicatorRelease += 1 },
                            onDragCancel = { indicatorRelease += 1 },
                        )
                    },
            )

            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x99000000),
                                    Color.Transparent,
                                    Color(0x99000000),
                                ),
                            ),
                        )
                        .safeDrawingPadding()
                        .testTag(TestTags.PLAYER_CONTROLS),
                ) {
                    PlayerTopBar(
                        state = state,
                        isTv = isTv,
                        backFocus = backFocus,
                        onClose = onClose,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onForgetVerification = viewModel::forgetDeviceVerification,
                        onMinimize = onMinimize,
                        modifier = Modifier.align(Alignment.TopStart),
                    )

                    if (isTv) {
                        VerticalLevelSlider(
                            description = stringResource(R.string.player_brightness),
                            value = brightness,
                            onChange = { changeBrightness(it) },
                            isTv = true,
                            trackHeight = if (portrait) 118 else 150,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 32.dp)
                                .testTag(TestTags.BRIGHTNESS_SLIDER),
                            glyph = { tint ->
                                BrightnessGlyph(tint = tint, modifier = Modifier.fillMaxSize())
                            },
                        )

                        VerticalLevelSlider(
                            description = stringResource(R.string.player_volume),
                            value = volumeIndex.toFloat() / maxVolume,
                            onChange = { changeVolume(it) },
                            isTv = true,
                            trackHeight = if (portrait) 118 else 150,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 32.dp)
                                .testTag(TestTags.VOLUME_SLIDER),
                            glyph = { tint ->
                                VolumeGlyph(
                                    level = volumeIndex.toFloat() / maxVolume,
                                    tint = tint,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            },
                        )
                    }

                    if (state.streams.isNotEmpty()) {
                        StreamQualityRow(
                            streams = state.streams,
                            currentIndex = state.currentStreamIndex,
                            isTv = isTv,
                            onSelect = viewModel::selectStream,
                            modifier = Modifier.align(Alignment.BottomStart),
                        )
                    }
                }
            }
        }

        if (!isInPictureInPicture && !isTv) {
            indicator?.let { current ->
                PlayerLevelIndicator(
                    kind = current.kind,
                    value = current.value,
                    modifier = Modifier
                        .align(
                            if (current.kind == LevelKind.Brightness) {
                                Alignment.CenterStart
                            } else {
                                Alignment.CenterEnd
                            },
                        )
                        .padding(horizontal = 24.dp)
                        .testTag(TestTags.GESTURE_INDICATOR),
                )
            }
        }

        if (!isInPictureInPicture && state.isTryingNextStream && state.failure == null) {
            Surface(
                color = Color(0xCC141C2E),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (isTv) 116.dp else 96.dp)
                    .testTag(TestTags.PLAYER_TRYING_STREAM),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    CircularProgressIndicator(
                        color = LumenColors.Gold,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.player_trying_stream),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        if (!isInPictureInPicture && state.isBuffering && state.failure == null) {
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

        if (!isInPictureInPicture && state.isReady) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(1.dp)
                    .testTag(TestTags.PLAYER_READY),
            )
        }

        if (!isInPictureInPicture && state.failure != null) {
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
                        else -> stringResource(R.string.player_all_streams_failed)
                    },
                    color = LumenColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionButton(
                        isTv = isTv,
                        onClick = viewModel::retry,
                        modifier = Modifier.testTag(TestTags.PLAYER_RETRY),
                    ) {
                        Text(text = stringResource(R.string.retry))
                    }
                    ActionButton(isTv = isTv, onClick = onClose) {
                        Text(text = stringResource(R.string.back))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerTopBar(
    state: PlayerUiState,
    isTv: Boolean,
    backFocus: FocusRequester,
    onClose: () -> Unit,
    onToggleFavorite: () -> Unit,
    onForgetVerification: () -> Unit,
    onMinimize: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xE6000000), Color(0x00000000)),
                ),
            )
            .padding(
                start = if (isTv) 24.dp else 12.dp,
                end = if (isTv) 24.dp else 12.dp,
                top = if (isTv) 18.dp else 10.dp,
                bottom = 20.dp,
            ),
    ) {
        // Buttons sit above the title so neither collides with the broadcast
        // watermark, the back button, or the favourite action.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ActionButton(
                isTv = isTv,
                onClick = onClose,
                modifier = Modifier
                    .focusRequester(backFocus)
                    .testTag(TestTags.BACK_BUTTON),
            ) {
                Text(text = stringResource(R.string.back))
            }
            if (state.channel != null) {
                ActionButton(
                    isTv = isTv,
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag(TestTags.FAVORITE_BUTTON),
                ) {
                    Text(
                        text = stringResource(
                            when {
                                isTv && state.isFavorite -> R.string.favorite_remove
                                isTv -> R.string.favorite_add
                                state.isFavorite -> R.string.player_unfavorite_short
                                else -> R.string.player_favorite_short
                            },
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (onMinimize != null) {
                ActionButton(
                    isTv = isTv,
                    onClick = onMinimize,
                    modifier = Modifier.testTag(TestTags.MINIMIZE_BUTTON),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MinimizeGlyph(tint = Color.White, modifier = Modifier.size(16.dp))
                        if (isTv) {
                            Spacer(Modifier.width(6.dp))
                            Text(text = stringResource(R.string.player_minimize))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(if (isTv) 10.dp else 8.dp))
        Text(
            text = state.title.ifBlank { stringResource(R.string.player_unknown_channel) },
            color = Color.White,
            style = if (isTv) {
                MaterialTheme.typography.headlineSmall
            } else {
                MaterialTheme.typography.titleLarge
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(if (isTv) 0.62f else 0.94f),
        )
        if (state.streams.size > 1) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(
                    R.string.player_stream_position,
                    state.currentStreamIndex + 1,
                    state.streams.size,
                ),
                color = LumenColors.TextSecondary,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(if (isTv) 0.62f else 0.94f),
            )
        }
        if (state.isDeviceVerified) {
            Spacer(Modifier.height(8.dp))
            ActionButton(
                isTv = isTv,
                onClick = onForgetVerification,
                modifier = Modifier.testTag(TestTags.FORGET_DEVICE_VERIFICATION),
            ) {
                Text(
                    text = stringResource(
                        if (isTv) {
                            R.string.player_forget_verification
                        } else {
                            R.string.player_forget_verification_short
                        },
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StreamQualityRow(
    streams: List<StreamSource>,
    currentIndex: Int,
    isTv: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0xCC000000)),
                ),
            )
            .padding(
                start = if (isTv) 24.dp else 12.dp,
                end = if (isTv) 24.dp else 12.dp,
                top = 10.dp,
                bottom = if (isTv) 24.dp else 12.dp,
            )
            .testTag(TestTags.PLAYER_STREAM_ROW),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(end = if (isTv) 24.dp else 16.dp),
    ) {
        itemsIndexed(streams) { index, stream ->
            val label = stream.quality
                ?: stringResource(R.string.player_stream_n, index + 1)
            StreamChip(
                label = label,
                active = index == currentIndex,
                isTv = isTv,
                onClick = { onSelect(index) },
            )
        }
    }
}

@Composable
private fun StreamChip(
    label: String,
    active: Boolean,
    isTv: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (active) LumenColors.Gold else Color(0xCC141C2E),
        contentColor = if (active) LumenColors.BackgroundDeep else Color.White,
        border = if (active) null else BorderStroke(1.dp, Color(0x66FFFFFF)),
        modifier = Modifier.testTag(
            if (active) TestTags.PLAYER_STREAM_CHIP_ACTIVE else TestTags.PLAYER_STREAM_CHIP,
        ),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (isTv) 16.dp else 14.dp,
                vertical = if (active) 6.dp else 9.dp,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            if (active) {
                Text(
                    text = stringResource(R.string.player_stream_current),
                    fontSize = 9.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private const val CONTROLS_TIMEOUT_MS = 4_000L
private const val INDICATOR_TIMEOUT_MS = 2_000L
private const val GESTURE_SPAN_RATIO = 0.7f
