package com.rollinkxx.lumentv.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.model.StreamSource
import com.rollinkxx.lumentv.ui.browse.BrowseActions
import com.rollinkxx.lumentv.ui.browse.BrowsePanel
import com.rollinkxx.lumentv.ui.components.CanvasButton
import com.rollinkxx.lumentv.ui.components.ChannelLogo
import com.rollinkxx.lumentv.ui.components.GlassPanel
import com.rollinkxx.lumentv.ui.components.LumenLogo
import com.rollinkxx.lumentv.ui.components.StatusPill
import com.rollinkxx.lumentv.ui.theme.LumenColors
import com.rollinkxx.lumentv.ui.theme.LumenShapes
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    isTv: Boolean,
    isInPictureInPicture: Boolean = false,
    onMinimize: (() -> Unit)? = null,
    onReadyForPictureInPicture: (() -> Unit)? = null,
    onToggleFullscreen: (() -> Unit)? = null,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val deviceControls = remember(activity) { activity?.let { PlayerDeviceControls(it) } }
    val portrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT

    var brightness by remember(deviceControls) {
        mutableFloatStateOf(deviceControls?.initialBrightness ?: 0.5f)
    }
    var volumeIndex by remember(deviceControls) { mutableIntStateOf(deviceControls?.volume() ?: 0) }
    val maxVolume = deviceControls?.maxVolume ?: 1
    var mutedFrom by remember { mutableIntStateOf(-1) }

    var controlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var indicator by remember { mutableStateOf<LevelIndicator?>(null) }
    var indicatorRelease by remember { mutableIntStateOf(0) }
    var locked by remember { mutableStateOf(false) }
    var unlockVisible by remember { mutableStateOf(false) }
    var drawerOpen by remember { mutableStateOf(false) }
    var slidersVisible by remember { mutableStateOf(true) }
    var chipsVisible by remember { mutableStateOf(true) }
    var playerFilter by remember { mutableStateOf(com.rollinkxx.lumentv.data.ChannelFilter.VERIFIED) }
    val focusManager = LocalFocusManager.current
    val backFocus = remember { FocusRequester() }

    LaunchedEffect(indicatorRelease) {
        if (indicatorRelease == 0) return@LaunchedEffect
        delay(INDICATOR_TIMEOUT_MS)
        indicator = null
    }

    fun keepControlsAlive() {
        interaction += 1
    }

    fun showControls() {
        if (locked) {
            unlockVisible = true
            return
        }
        controlsVisible = true
        keepControlsAlive()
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

    fun toggleMute() {
        if (mutedFrom >= 0) {
            changeVolume(mutedFrom.toFloat() / maxVolume)
            mutedFrom = -1
        } else {
            mutedFrom = volumeIndex
            changeVolume(0f)
            indicator = LevelIndicator(LevelKind.Volume, 0f)
        }
    }

    LaunchedEffect(controlsVisible, interaction, locked) {
        if (!controlsVisible || locked) return@LaunchedEffect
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

    LaunchedEffect(unlockVisible) {
        if (!unlockVisible) return@LaunchedEffect
        delay(UNLOCK_HINT_MS)
        unlockVisible = false
    }

    LaunchedEffect(state.failure) {
        if (state.failure != null && !locked) controlsVisible = true
    }

    LaunchedEffect(state.isReady) {
        if (state.isReady) onReadyForPictureInPicture?.invoke()
    }

    LaunchedEffect(isInPictureInPicture) {
        if (!isInPictureInPicture) {
            controlsVisible = true
            keepControlsAlive()
            drawerOpen = false
        }
    }

    LaunchedEffect(locked) {
        if (locked) {
            controlsVisible = false
            drawerOpen = false
        }
    }

    BackHandler(enabled = locked) {
        // Swallow Back while the screen is locked; unlock first.
        unlockVisible = true
    }

    Box(
        // Keep the overlay transparent: the video PlayerView lives behind this
        // ComposeView, so an opaque root would hide it.
        modifier = Modifier
            .fillMaxSize()
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                if (locked) {
                    if (event.key == Key.DirectionCenter || event.key == Key.Menu) {
                        unlockVisible = true
                        true
                    } else {
                        false
                    }
                } else if (!controlsVisible) {
                    when (event.key) {
                        Key.DirectionCenter, Key.Menu, Key.MediaPlayPause, Key.Spacebar -> {
                            showControls()
                            true
                        }

                        else -> false
                    }
                } else {
                    false
                }
            },
    ) {
        Box(modifier = Modifier.fillMaxSize().testTag(TestTags.PLAYER_SURFACE))

        if (!isInPictureInPicture) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isTv) Modifier else Modifier.testTag(TestTags.PLAYER_GESTURE))
                    .pointerInput(locked) {
                        detectTapGestures {
                            if (locked) {
                                unlockVisible = true
                            } else if (drawerOpen) {
                                drawerOpen = false
                            } else if (controlsVisible) {
                                controlsVisible = false
                            } else {
                                showControls()
                            }
                        }
                    }
                    .pointerInput(locked, isTv) {
                        if (isTv || locked) return@pointerInput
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
        }

        val channel = state.channel
        if (!isInPictureInPicture && !locked && state.title.isNotBlank()) {
            PlayerBadge(
                channel = channel,
                title = state.title,
                state = state,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = if (controlsVisible) 68.dp else 12.dp, end = 12.dp)
                    .testTag(TestTags.PLAYER_BADGE),
            )
        }

        if (!isInPictureInPicture && locked && unlockVisible) {
            Surface(
                onClick = {
                    locked = false
                    unlockVisible = false
                    showControls()
                },
                shape = LumenShapes.Pill,
                color = LumenColors.Panel.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .testTag(TestTags.PLAYER_UNLOCK),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    LockGlyph(tint = LumenColors.Cyan, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.player_unlock),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && !isInPictureInPicture && !locked && !drawerOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(TestTags.PLAYER_CONTROLS),
            ) {
                Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                    PlayerTopBar(
                        state = state,
                        isTv = isTv,
                        onBack = onClose,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onForgetVerification = viewModel::forgetDeviceVerification,
                        onVolume = {
                            if (isTv) {
                                slidersVisible = !slidersVisible
                            } else {
                                toggleMute()
                            }
                        },
                        onQuality = {
                            chipsVisible = !chipsVisible
                            keepControlsAlive()
                        },
                        onMinimize = onMinimize,
                        onLock = {
                            locked = true
                            controlsVisible = false
                        },
                        backFocus = backFocus,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SecondaryActions(
                        state = state,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onForgetVerification = viewModel::forgetDeviceVerification,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    if (chipsVisible && state.streams.isNotEmpty()) {
                        StreamQualityRow(
                            streams = state.streams,
                            currentIndex = state.currentStreamIndex,
                            isTv = isTv,
                            onSelect = viewModel::selectStream,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    PlayerBottomBar(
                        state = state,
                        isTv = isTv,
                        onAspect = {
                            viewModel.cycleResizeMode()
                            keepControlsAlive()
                        },
                        onPrevious = {
                            viewModel.playPreviousChannel()
                            keepControlsAlive()
                        },
                        onPlayPause = {
                            viewModel.togglePlayPause()
                            keepControlsAlive()
                        },
                        onNext = {
                            viewModel.playNextChannel()
                            keepControlsAlive()
                        },
                        onFullscreen = {
                            onToggleFullscreen?.invoke()
                            keepControlsAlive()
                        },
                        onPlaylist = {
                            drawerOpen = true
                            controlsVisible = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (isTv && slidersVisible) {
                    VerticalLevelSlider(
                        description = stringResource(R.string.player_brightness),
                        value = brightness,
                        onChange = { changeBrightness(it) },
                        isTv = true,
                        trackHeight = if (portrait) 118 else 150,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 24.dp)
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
                            .padding(end = 24.dp)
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
            }
        }

        if (!isInPictureInPicture && !isTv && !locked) {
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
                        .padding(horizontal = 20.dp)
                        .testTag(TestTags.GESTURE_INDICATOR),
                )
            }
        }

        if (!isInPictureInPicture && !locked && state.isTryingNextStream && state.failure == null) {
            Surface(
                color = LumenColors.Panel.copy(alpha = 0.86f),
                shape = LumenShapes.Pill,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (isTv) 96.dp else 84.dp)
                    .testTag(TestTags.PLAYER_TRYING_STREAM),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    CircularProgressIndicator(
                        color = LumenColors.Cyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.player_trying_stream),
                        color = LumenColors.TextLight,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        if (!isInPictureInPicture && !locked && state.isBuffering && state.failure == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .testTag(TestTags.PLAYER_BUFFERING),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = LumenColors.Cyan)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.player_buffering),
                    color = LumenColors.TextLight,
                    fontSize = 13.sp,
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

        if (!isInPictureInPicture && !locked && state.failure != null) {
            PlayerErrorPanel(
                state = state,
                onRetry = viewModel::retry,
                onNextChannel = viewModel::playNextChannel,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
        }

        if (!isInPictureInPicture && drawerOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .pointerInput(Unit) {
                        detectTapGestures { drawerOpen = false }
                    },
            )
            BrowsePanel(
                isTv = isTv,
                title = stringResource(R.string.browse_title_short),
                subtitle = stringResource(R.string.player_playlist),
                countryLabel = stringResource(R.string.player_playlist),
                filter = playerFilter,
                onFilter = { playerFilter = it },
                channels = com.rollinkxx.lumentv.data.ChannelFilters.apply(
                    state.playlist,
                    playerFilter,
                    state.deviceVerifiedChannels,
                ),
                totalCount = state.playlist.size,
                isLoading = false,
                hasError = false,
                favorites = state.favorites,
                failed = state.failedChannels,
                deviceVerified = state.deviceVerifiedChannels,
                currentChannelId = state.channel?.id,
                onReload = { },
                onOpenChannel = { channel ->
                    drawerOpen = false
                    viewModel.openChannel(channel)
                },
                onToggleFavorite = { viewModel.toggleFavorite() },
                onSearch = {},
                onCategories = {},
                onFavorites = {},
                onSettings = {},
                onInfo = {},
                onPower = {},
                onCountry = {},
                showRail = false,
                showVariants = false,
                showReloadFooter = false,
                headerContent = {
                    PlaylistHeader(onClose = { drawerOpen = false })
                },
                modifier = if (isTv) {
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(330.dp)
                        .fillMaxHeight()
                        .clip(LumenShapes.Panel)
                        .background(LumenColors.Panel.copy(alpha = 0.97f))
                } else {
                    Modifier
                        .fillMaxSize()
                        .background(LumenColors.Panel)
                },
            )
        }
    }
}

@Composable
private fun PlaylistHeader(onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LumenLogo(size = 28.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.player_playlist),
            color = LumenColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Surface(
            onClick = onClose,
            shape = LumenShapes.Large,
            color = Color.White.copy(alpha = 0.08f),
            modifier = Modifier.size(34.dp).testTag(TestTags.DRAWER_CLOSE),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.browse_close),
                    tint = LumenColors.TextLight,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun PlayerBadge(
    channel: Channel?,
    title: String,
    state: PlayerUiState,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(LumenShapes.Pill)
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        StatusPill(text = state.aspectLabel, color = LumenColors.Blue)
        Spacer(Modifier.width(4.dp))
        StatusPill(text = state.audioLabel, color = LumenColors.Green)
        val quality = state.streams.getOrNull(state.currentStreamIndex)?.quality
        if (!quality.isNullOrBlank()) {
            Spacer(Modifier.width(4.dp))
            StatusPill(text = quality, color = LumenColors.Accent)
        }
        Spacer(Modifier.width(8.dp))
        if (channel != null) {
            ChannelLogo(channel = channel, container = 28.dp, textSize = 11.sp)
        } else {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(LumenShapes.Small)
                    .background(LumenColors.Primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "L",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = title,
            color = LumenColors.TextLight,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 180.dp),
        )
    }
}

@Composable
private fun PlayerTopBar(
    state: PlayerUiState,
    isTv: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onForgetVerification: () -> Unit,
    onVolume: () -> Unit,
    onQuality: () -> Unit,
    onMinimize: (() -> Unit)?,
    onLock: () -> Unit,
    backFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(60.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xF2000000),
                        Color(0xB3000000),
                        Color(0x00000000),
                    ),
                ),
            )
            .padding(horizontal = 10.dp)
            .testTag(TestTags.PLAYER_TOP_BAR),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onBack,
            shape = LumenShapes.Circle,
            color = Color.Black.copy(alpha = 0.38f),
            modifier = Modifier
                .size(40.dp)
                .focusRequester(backFocus)
                .testTag(TestTags.BACK_BUTTON),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.player_back),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = state.title.ifBlank { stringResource(R.string.player_unknown_channel) },
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        val quality = state.streams.getOrNull(state.currentStreamIndex)?.quality
        CanvasButton(
            contentDescription = stringResource(R.string.player_volume),
            onClick = onVolume,
            background = Color.Black.copy(alpha = 0.38f),
        ) {
            VolumeGlyph(level = 1f, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            onClick = onQuality,
            shape = LumenShapes.Circle,
            color = Color.Black.copy(alpha = 0.38f),
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = quality ?: "AUTO",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
        if (onMinimize != null) {
            Spacer(Modifier.width(8.dp))
            CanvasButton(
                contentDescription = stringResource(R.string.player_minimize),
                onClick = onMinimize,
                background = Color.Black.copy(alpha = 0.38f),
                modifier = Modifier.testTag(TestTags.MINIMIZE_BUTTON),
            ) {
                PipGlyph(tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(8.dp))
        CanvasButton(
            contentDescription = stringResource(R.string.player_lock),
            onClick = onLock,
            background = Color.Black.copy(alpha = 0.38f),
            modifier = Modifier.testTag(TestTags.PLAYER_LOCK),
        ) {
            LockGlyph(tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun SecondaryActions(
    state: PlayerUiState,
    onToggleFavorite: () -> Unit,
    onForgetVerification: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.channel != null) {
            Surface(
                onClick = onToggleFavorite,
                shape = LumenShapes.Pill,
                color = Color.White.copy(alpha = 0.10f),
                modifier = Modifier.testTag(TestTags.FAVORITE_BUTTON),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = if (state.isFavorite) {
                            Icons.Filled.Favorite
                        } else {
                            Icons.Filled.FavoriteBorder
                        },
                        contentDescription = stringResource(
                            if (state.isFavorite) R.string.favorite_remove else R.string.favorite_add,
                        ),
                        tint = if (state.isFavorite) LumenColors.Green else Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.player_favorite_short),
                        color = Color.White,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
        }
        if (state.isDeviceVerified) {
            Surface(
                onClick = onForgetVerification,
                shape = LumenShapes.Pill,
                color = LumenColors.Green.copy(alpha = 0.18f),
                modifier = Modifier.testTag(TestTags.FORGET_DEVICE_VERIFICATION),
            ) {
                Text(
                    text = stringResource(R.string.player_forget_verification_short),
                    color = LumenColors.Green,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun PlayerBottomBar(
    state: PlayerUiState,
    isTv: Boolean,
    onAspect: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onFullscreen: () -> Unit,
    onPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val iconSize = 44.dp
    val gap = if (isTv) 16.dp else 10.dp
    Box(
        modifier = modifier
            .height(60.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0x00000000),
                        Color(0xB3000000),
                        Color(0xF2000000),
                    ),
                ),
            )
            .testTag(TestTags.PLAYER_BOTTOM_BAR),
        contentAlignment = Alignment.Center,
    ) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        CanvasButton(
            contentDescription = stringResource(R.string.player_aspect),
            onClick = onAspect,
            size = iconSize,
            background = Color.Black.copy(alpha = 0.32f),
        ) {
            AspectGlyph(tint = Color.White, modifier = Modifier.size(26.dp))
        }
        CanvasButton(
            contentDescription = stringResource(R.string.player_previous_channel),
            onClick = onPrevious,
            size = iconSize,
            background = Color.Black.copy(alpha = 0.32f),
        ) {
            SkipGlyph(
                tint = if (state.hasPrevious) Color.White else Color.White.copy(alpha = 0.35f),
                modifier = Modifier.size(26.dp),
                forward = false,
            )
        }
        Surface(
            onClick = onPlayPause,
            shape = LumenShapes.Circle,
            color = LumenColors.Primary,
            modifier = Modifier.size(48.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (state.isPlaying) {
                    PauseGlyph(tint = Color.White, modifier = Modifier.size(22.dp))
                } else {
                    PlayGlyph(tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
        CanvasButton(
            contentDescription = stringResource(R.string.player_next_channel),
            onClick = onNext,
            size = iconSize,
            background = Color.Black.copy(alpha = 0.32f),
            modifier = Modifier.testTag(TestTags.PLAYER_NEXT_CHANNEL),
        ) {
            SkipGlyph(
                tint = if (state.hasNext) Color.White else Color.White.copy(alpha = 0.35f),
                modifier = Modifier.size(26.dp),
                forward = true,
            )
        }
        CanvasButton(
            contentDescription = stringResource(R.string.player_fullscreen),
            onClick = onFullscreen,
            size = iconSize,
            background = Color.Black.copy(alpha = 0.32f),
        ) {
            FullscreenGlyph(tint = Color.White, modifier = Modifier.size(26.dp))
        }
        CanvasButton(
            contentDescription = stringResource(R.string.player_playlist),
            onClick = onPlaylist,
            size = iconSize,
            background = Color.Black.copy(alpha = 0.32f),
            modifier = Modifier.testTag(TestTags.PLAYER_PLAYLIST),
        ) {
            PlaylistGlyph(tint = Color.White, modifier = Modifier.size(24.dp))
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
            .padding(horizontal = if (isTv) 16.dp else 10.dp, vertical = 4.dp)
            .testTag(TestTags.PLAYER_STREAM_ROW),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 16.dp),
    ) {
        itemsIndexed(streams) { index, stream ->
            val label = stream.quality ?: stringResource(R.string.player_stream_n, index + 1)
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
        shape = LumenShapes.Pill,
        color = if (active) LumenColors.Cyan else LumenColors.Panel.copy(alpha = 0.85f),
        contentColor = if (active) LumenColors.BackgroundDeep else Color.White,
        modifier = Modifier.testTag(
            if (active) TestTags.PLAYER_STREAM_CHIP_ACTIVE else TestTags.PLAYER_STREAM_CHIP,
        ),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (isTv) 14.dp else 12.dp,
                vertical = if (active) 5.dp else 7.dp,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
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

@Composable
private fun PlayerErrorPanel(
    state: PlayerUiState,
    onRetry: () -> Unit,
    onNextChannel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassPanel(
        modifier = modifier.widthIn(max = 380.dp),
        shape = LumenShapes.XLarge,
        alpha = 0.92f,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp)
                .testTag(TestTags.PLAYER_ERROR),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = LumenColors.SoftRed,
                modifier = Modifier.size(36.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.player_error_title),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when (state.failure) {
                    PlayerFailure.NoStream -> stringResource(R.string.player_no_stream)
                    else -> stringResource(R.string.player_all_streams_failed)
                },
                color = LumenColors.TextSecondary,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = onRetry,
                    shape = LumenShapes.Pill,
                    color = LumenColors.Primary,
                    modifier = Modifier.testTag(TestTags.PLAYER_RETRY),
                ) {
                    Text(
                        text = stringResource(R.string.player_reload),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
                Surface(
                    onClick = onNextChannel,
                    shape = LumenShapes.Pill,
                    color = if (state.hasNext) {
                        LumenColors.PanelRaised
                    } else {
                        LumenColors.PanelRaised.copy(alpha = 0.4f)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.player_next_channel_action),
                        color = if (state.hasNext) LumenColors.TextLight else LumenColors.TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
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
private const val UNLOCK_HINT_MS = 3_000L
private const val GESTURE_SPAN_RATIO = 0.7f
