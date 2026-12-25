package com.rollinkxx.lumentv.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Turns "the player reached READY" into a local proof only after the stream keeps
 * playing for [minimumPlaybackMs] without being stopped or failing.
 */
class DeviceVerificationRecorder(
    private val scope: CoroutineScope,
    private val isStillPlaying: () -> Boolean,
    private val minimumPlaybackMs: Long = MINIMUM_PLAYBACK_MS,
    private val now: () -> Long = System::currentTimeMillis,
    private val onVerified: suspend (LocalVerification) -> Unit,
) {

    private var job: Job? = null

    fun playbackReady(channelId: String, streamUrl: String) {
        job?.cancel()
        job = scope.launch {
            delay(minimumPlaybackMs)
            if (!isStillPlaying()) return@launch
            onVerified(LocalVerification(channelId, streamUrl, now()))
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }

    companion object {
        const val MINIMUM_PLAYBACK_MS = 5_000L
    }
}
