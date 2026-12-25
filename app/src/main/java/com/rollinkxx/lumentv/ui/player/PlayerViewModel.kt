package com.rollinkxx.lumentv.ui.player

import android.graphics.Rect
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.ui.PlayerView
import com.rollinkxx.lumentv.AppContainer
import com.rollinkxx.lumentv.data.ChannelFilter
import com.rollinkxx.lumentv.data.ChannelFilters
import com.rollinkxx.lumentv.data.DeviceVerificationRecorder
import com.rollinkxx.lumentv.data.StreamPlaylist
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.model.StreamSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PlayerFailure {
    data object NoStream : PlayerFailure
    data object AllStreamsFailed : PlayerFailure
}

data class PlayerUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val channel: Channel? = null,
    val streams: List<StreamSource> = emptyList(),
    val currentStreamIndex: Int = 0,
    val isBuffering: Boolean = true,
    val isPlaying: Boolean = false,
    val isReady: Boolean = false,
    val isFavorite: Boolean = false,
    val isDeviceVerified: Boolean = false,
    val isTryingNextStream: Boolean = false,
    val failure: PlayerFailure? = null,
    val playlist: List<Channel> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val aspectLabel: String = "16:9",
    val audioLabel: String = "Audio",
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val deviceVerifiedChannels: Set<String> = emptySet(),
    val failedChannels: Set<String> = emptySet(),
)

@OptIn(UnstableApi::class)
class PlayerViewModel(
    private val container: AppContainer,
    channelId: String?,
    private val directUrl: String?,
    private val directUrls: List<String> = emptyList(),
    private val directTitle: String?,
    private val preferredStreamIndex: Int? = null,
) : ViewModel() {

    private var activeChannelId: String? = channelId

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private var bufferingWatchdog: Job? = null

    private val verificationRecorder = DeviceVerificationRecorder(
        scope = viewModelScope,
        isStillPlaying = {
            val current = _state.value
            current.isReady && current.failure == null
        },
        onVerified = { verification ->
            container.playbackMemory.markDeviceVerified(verification)
            _state.update { it.copy(isDeviceVerified = true) }
        },
    )

    init {
        viewModelScope.launch {
            container.library.favorites.collect { favorites ->
                val channelId = _state.value.channel?.id
                _state.update {
                    it.copy(
                        isFavorite = channelId != null && channelId in favorites,
                        favorites = favorites,
                    )
                }
            }
        }
        viewModelScope.launch {
            container.playbackMemory.deviceVerifications().collect { verifications ->
                val channelId = _state.value.channel?.id
                _state.update {
                    it.copy(
                        isDeviceVerified = channelId != null && verifications.contains(channelId),
                        deviceVerifiedChannels = verifications.channelIds,
                    )
                }
            }
        }
        viewModelScope.launch {
            container.library.failed.collect { failed ->
                _state.update { it.copy(failedChannels = failed) }
            }
        }
    }

    fun toggleFavorite() {
        _state.value.channel?.id?.let { container.library.toggleFavorite(it) }
    }

    fun forgetDeviceVerification() {
        val channelId = _state.value.channel?.id ?: return
        viewModelScope.launch {
            container.playbackMemory.forgetDeviceVerified(channelId)
            _state.update { it.copy(isDeviceVerified = false) }
        }
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            val ready = playbackState == Player.STATE_READY
            _state.update { it.copy(isBuffering = buffering, isReady = ready) }
            if (ready) {
                cancelWatchdog()
                val current = _state.value
                _state.update { it.copy(failure = null, isTryingNextStream = false) }
                current.channel?.let { channel ->
                    container.library.addHistory(channel.id)
                    container.library.clearFailed(channel.id)
                }
                val key = playbackKey(current.channel, directTitle)
                val stream = current.streams.getOrNull(current.currentStreamIndex)
                if (key != null && stream != null) {
                    viewModelScope.launch {
                        container.playbackMemory.remember(key, stream.url)
                    }
                    // Only a channel-backed stream can own a local proof, and only
                    // after it keeps playing without errors.
                    current.channel?.let { channel ->
                        verificationRecorder.playbackReady(channel.id, stream.url)
                    }
                }
            } else if (buffering) {
                startWatchdog()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            handleStreamFailure()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _state.update { it.copy(aspectLabel = ratioLabel(videoSize.width, videoSize.height)) }
            }
        }

        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
            val audioTracks = tracks.groups
                .filter { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO }
                .sumOf { it.length }
            val label = when {
                audioTracks <= 1 -> "Audio"
                else -> "Audio $audioTracks"
            }
            _state.update { it.copy(audioLabel = label) }
        }
    }

    /** Switches the activity to another channel from the drawer or the bars. */
    fun openChannel(channel: Channel) {
        verificationRecorder.cancel()
        activeChannelId = channel.id
        _state.update {
            it.copy(
                channel = channel,
                title = channel.name,
                streams = emptyList(),
                currentStreamIndex = 0,
                failure = null,
                isTryingNextStream = false,
                isBuffering = true,
                isReady = false,
            )
        }
        resolveAndStart()
    }

    fun playNextChannel() {
        val neighbour = neighbourChannel(offset = 1) ?: return
        openChannel(neighbour)
    }

    fun playPreviousChannel() {
        val neighbour = neighbourChannel(offset = -1) ?: return
        openChannel(neighbour)
    }

    /** Cycles the video scaling mode: fit, fill, zoom. */
    fun cycleResizeMode() {
        val view = playerView ?: return
        view.resizeMode = when (view.resizeMode) {
            androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT ->
                androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL

            androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL ->
                androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM

            else -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
    }

    fun player(): Player? = player

    private fun neighbourChannel(offset: Int): Channel? {
        val current = _state.value
        val index = current.playlist.indexOfFirst { it.id == current.channel?.id }
        if (index < 0) return null
        return current.playlist.getOrNull(index + offset)
    }

    private fun ratioLabel(width: Int, height: Int): String {
        val divisor = gcd(width, height)
        val w = width / divisor
        val h = height / divisor
        return if (w <= 32 && h <= 32) "$w:$h" else {
            val ratio = width.toFloat() / height
            if (ratio >= 1.7f) "16:9" else if (ratio >= 1.3f) "4:3" else "1:1"
        }
    }

    private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    fun bindPlayerView(view: PlayerView) {
        playerView = view
        if (view.player !== player) {
            view.player = player
        }
    }

    /** Bounds of the video inside the player view, for the PiP source rect hint. */
    fun videoSourceRectHint(): Rect? {
        val view = playerView ?: return null
        val video = player?.videoSize ?: return null
        if (view.width <= 0 || view.height <= 0) return null
        if (video.width <= 0 || video.height <= 0) return null
        val scale = minOf(
            view.width.toFloat() / video.width,
            view.height.toFloat() / video.height,
        )
        val width = (video.width * scale).toInt().coerceIn(1, view.width)
        val height = (video.height * scale).toInt().coerceIn(1, view.height)
        val left = (view.width - width) / 2
        val top = (view.height - height) / 2
        return Rect(left, top, left + width, top + height)
    }

    fun hasActivePlayback(): Boolean = player != null && _state.value.streams.isNotEmpty()

    fun onHostStart() {
        if (player != null) return
        val current = _state.value
        when {
            current.streams.isNotEmpty() -> {
                val index = current.currentStreamIndex.coerceIn(0, current.streams.lastIndex)
                _state.update { it.copy(failure = null, isBuffering = true, isReady = false) }
                startPlayer(current.streams[index])
            }

            current.failure == null -> resolveAndStart()
        }
    }

    fun onHostStop() {
        cancelWatchdog()
        verificationRecorder.cancel()
        // Keep the view binding: the host activity owns the PlayerView and reattaches
        // it when playback starts again.
        playerView?.player = null
        player?.release()
        player = null
        _state.update { it.copy(isBuffering = false, isPlaying = false, isReady = false) }
    }

    fun retry() {
        verificationRecorder.cancel()
        val current = _state.value
        if (current.streams.isEmpty()) {
            _state.update { it.copy(failure = null) }
            resolveAndStart()
        } else {
            _state.update {
                it.copy(currentStreamIndex = 0, failure = null, isBuffering = true, isReady = false)
            }
            startPlayer(current.streams[0])
        }
    }

    fun togglePlayPause() {
        val current = player ?: return
        current.playWhenReady = !current.playWhenReady
        _state.update { it.copy(isPlaying = current.playWhenReady) }
    }

    fun selectStream(index: Int) {
        verificationRecorder.cancel()
        val current = _state.value
        if (index !in current.streams.indices) return
        _state.update {
            it.copy(
                currentStreamIndex = index,
                failure = null,
                isBuffering = true,
                isReady = false,
                isTryingNextStream = false,
            )
        }
        startPlayer(current.streams[index])
    }

    override fun onCleared() {
        onHostStop()
        super.onCleared()
    }

    private fun resolveAndStart() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, failure = null) }
            // Direct-URL playback never touches the catalog; only channel playback
            // needs it for the title, streams and the neighbour playlist.
            val catalog = if (activeChannelId != null) {
                runCatching { container.channelRepository.catalog() }.getOrNull()
            } else {
                null
            }
            val channel = activeChannelId?.let { id -> catalog?.channel(id) }
            val baseStreams: List<StreamSource> = when {
                channel != null && channel.streams.isNotEmpty() -> channel.streams
                directUrls.isNotEmpty() -> directUrls
                    .filter { it.isNotBlank() }
                    .distinct()
                    .map { StreamSource(url = it) }
                directUrl != null -> listOf(StreamSource(url = directUrl))
                else -> emptyList()
            }
            if (baseStreams.isEmpty()) {
                _state.update {
                    it.copy(isLoading = false, isBuffering = false, failure = PlayerFailure.NoStream)
                }
                return@launch
            }
            val key = playbackKey(channel, directTitle)
            val remembered = key?.let { runCatching { container.playbackMemory.lastStream(it) }.getOrNull() }
            val deviceVerified = channel?.id?.let { id ->
                runCatching { container.playbackMemory.isDeviceVerified(id) }.getOrDefault(false)
            } ?: false
            // A variant picked in the drawer wins over the remembered stream.
            val preferred = preferredStreamIndex
                ?.takeIf { it in baseStreams.indices && it > 0 }
                ?.let { index ->
                    listOf(baseStreams[index]) + baseStreams.filterIndexed { i, _ -> i != index }
                }
            val streams = preferred ?: if (remembered != null) {
                val index = baseStreams.indexOfFirst { it.url == remembered }
                if (index > 0) {
                    listOf(baseStreams[index]) + baseStreams.filterIndexed { i, _ -> i != index }
                } else {
                    baseStreams
                }
            } else {
                baseStreams
            }
            val deviceIds = runCatching {
                container.playbackMemory.deviceVerificationsNow().channelIds
            }.getOrDefault(emptySet())
            val playlist = catalog?.let { loaded ->
                ChannelFilters.apply(loaded.channels, ChannelFilter.VERIFIED, deviceIds)
            }.orEmpty()
            val playlistIndex = playlist.indexOfFirst { it.id == channel?.id }
            _state.update {
                it.copy(
                    isLoading = false,
                    channel = channel,
                    streams = streams,
                    title = channel?.name ?: directTitle.orEmpty(),
                    currentStreamIndex = 0,
                    isFavorite = channel?.id?.let { id ->
                        container.library.favorites.value.contains(id)
                    } ?: false,
                    isDeviceVerified = deviceVerified,
                    failure = null,
                    isTryingNextStream = false,
                    playlist = playlist,
                    hasPrevious = playlistIndex > 0,
                    hasNext = playlistIndex >= 0 && playlistIndex < playlist.lastIndex,
                )
            }
            startPlayer(streams[0])
        }
    }

    private fun startPlayer(stream: StreamSource) {
        verificationRecorder.cancel()
        val currentPlayer = player ?: ExoPlayer.Builder(container.appContext).build().also { built ->
            built.addListener(listener)
            playerView?.player = built
            player = built
        }
        _state.update { it.copy(isBuffering = true, isReady = false) }
        currentPlayer.stop()
        currentPlayer.setMediaSource(buildMediaSource(stream))
        currentPlayer.prepare()
        currentPlayer.playWhenReady = true
    }

    private fun buildMediaSource(stream: StreamSource): MediaSource {
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(stream.userAgent ?: DEFAULT_USER_AGENT)
            .setConnectTimeoutMs(HTTP_TIMEOUT_MS)
            .setReadTimeoutMs(HTTP_TIMEOUT_MS)
            .setAllowCrossProtocolRedirects(true)
        val referrer = stream.referrer
        if (!referrer.isNullOrBlank()) {
            httpDataSourceFactory.setDefaultRequestProperties(mapOf("Referer" to referrer))
        }
        val dataSourceFactory = DefaultDataSource.Factory(container.appContext, httpDataSourceFactory)
        return DefaultMediaSourceFactory(dataSourceFactory)
            // Fail fast so the next stream is tried instead of retrying the
            // same dead host three times.
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(0))
            .createMediaSource(MediaItem.fromUri(stream.url))
    }

    private fun handleStreamFailure() {
        if (_state.value.failure != null) return
        cancelWatchdog()
        verificationRecorder.cancel()
        val current = _state.value
        val next = StreamPlaylist.nextIndex(current.currentStreamIndex, current.streams.size)
        if (next != null) {
            _state.update {
                it.copy(
                    currentStreamIndex = next,
                    isBuffering = true,
                    isReady = false,
                    isTryingNextStream = true,
                    failure = null,
                )
            }
            startPlayer(current.streams[next])
        } else {
            current.channel?.id?.let { container.library.markFailed(it) }
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    isReady = false,
                    isTryingNextStream = false,
                    failure = PlayerFailure.AllStreamsFailed,
                )
            }
        }
    }

    private fun startWatchdog() {
        if (bufferingWatchdog?.isActive == true) return
        bufferingWatchdog = viewModelScope.launch {
            delay(BUFFER_TIMEOUT_MS)
            val current = _state.value
            if (current.isBuffering && !current.isReady && current.failure == null) {
                handleStreamFailure()
            }
        }
    }

    private fun cancelWatchdog() {
        bufferingWatchdog?.cancel()
        bufferingWatchdog = null
    }

    private fun playbackKey(channel: Channel?, title: String?): String? =
        channel?.id ?: title?.takeIf { it.isNotBlank() }?.let { "direct:$it" }

    private companion object {
        const val DEFAULT_USER_AGENT = "LumenTV/1.0 (Android)"
        const val HTTP_TIMEOUT_MS = 15_000
        const val BUFFER_TIMEOUT_MS = 25_000L
    }
}
