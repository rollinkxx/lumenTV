package com.rollinkxx.lumentv.data

import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.model.Health
import com.rollinkxx.lumentv.data.model.StreamSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeviceVerificationTest {

    @Test
    fun playbackReadyLeavesAMarkerOnlyAfterFiveSeconds() = runTest {
        var verified: LocalVerification? = null
        val recorder = DeviceVerificationRecorder(
            scope = this,
            isStillPlaying = { true },
            now = { VERIFIED_AT },
            onVerified = { verified = it },
        )

        recorder.playbackReady(CHANNEL_ID, STREAM_URL)
        advanceTimeBy(DeviceVerificationRecorder.MINIMUM_PLAYBACK_MS - 1)
        runCurrent()
        assertNull("penanda dibuat sebelum 5 detik", verified)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(
            LocalVerification(CHANNEL_ID, STREAM_URL, VERIFIED_AT),
            verified,
        )
    }

    @Test
    fun stoppedPlaybackBeforeFiveSecondsLeavesNoMarker() = runTest {
        var verified: LocalVerification? = null
        var playing = true
        val recorder = DeviceVerificationRecorder(
            scope = this,
            isStillPlaying = { playing },
            now = { VERIFIED_AT },
            onVerified = { verified = it },
        )

        recorder.playbackReady(CHANNEL_ID, STREAM_URL)
        advanceTimeBy(2_000)
        playing = false
        advanceTimeBy(DeviceVerificationRecorder.MINIMUM_PLAYBACK_MS)
        runCurrent()
        assertNull("penanda dibuat walau playback berhenti", verified)
    }

    @Test
    fun cancelledRecorderLeavesNoMarker() = runTest {
        var verified: LocalVerification? = null
        val recorder = DeviceVerificationRecorder(
            scope = this,
            isStillPlaying = { true },
            now = { VERIFIED_AT },
            onVerified = { verified = it },
        )

        recorder.playbackReady(CHANNEL_ID, STREAM_URL)
        advanceTimeBy(3_000)
        recorder.cancel()
        advanceTimeBy(DeviceVerificationRecorder.MINIMUM_PLAYBACK_MS)
        runCurrent()
        assertNull("penanda dibuat setelah recorder dibatalkan", verified)
    }

    @Test
    fun markersRoundTripThroughStorageAndRemoval() {
        val stored = DeviceVerifications.EMPTY
            .mark(LocalVerification(CHANNEL_ID, STREAM_URL, VERIFIED_AT))
            .mark(LocalVerification("other", "https://example.com/other.m3u8", VERIFIED_AT + 1))

        val decoded = DeviceVerifications.decode(stored.encode())
        assertEquals(stored, decoded)
        assertTrue(decoded.contains(CHANNEL_ID))
        assertEquals(STREAM_URL, decoded.verificationOf(CHANNEL_ID)?.streamUrl)
        assertEquals(VERIFIED_AT, decoded.verificationOf(CHANNEL_ID)?.verifiedAt)

        val removed = decoded.forget(CHANNEL_ID)
        assertFalse(removed.contains(CHANNEL_ID))
        assertTrue(removed.contains("other"))
        assertEquals(1, removed.toList().size)
        assertEquals(removed, DeviceVerifications.decode(removed.encode()))
    }

    @Test
    fun malformedStorageFallsBackToAnEmptyMarkerSet() {
        assertEquals(DeviceVerifications.EMPTY, DeviceVerifications.decode(null))
        assertEquals(DeviceVerifications.EMPTY, DeviceVerifications.decode("bukan json"))
    }

    @Test
    fun locallyVerifiedChannelStaysVisibleAndComesFirst() {
        val channels = listOf(
            channel("a", country = "US", health = Health.OK),
            channel("b", country = "ID", health = Health.GEO),
            channel("c", country = "ID", health = Health.DEAD),
        )
        val local = setOf("c")

        assertEquals(
            listOf("a", "b", "c"),
            ChannelFilters.apply(channels, ChannelFilter.VERIFIED, local).map { it.id },
        )
        assertEquals(
            listOf("b", "c"),
            ChannelFilters.apply(channels, ChannelFilter.INDONESIA, local).map { it.id },
        )
        assertEquals(
            listOf("c", "b"),
            ChannelFilters.apply(channels, ChannelFilter.INDONESIA, local)
                .withDeviceVerifiedFirst(local)
                .map { it.id },
        )
        // Without a local marker the dead channel stays out of the verified pool.
        assertEquals(
            listOf("a", "b"),
            ChannelFilters.apply(channels, ChannelFilter.VERIFIED).map { it.id },
        )
    }

    private fun channel(id: String, country: String, health: String) = Channel(
        id = id,
        name = id.uppercase(),
        country = country,
        health = health,
        streams = listOf(StreamSource(url = "https://example.com/$id.m3u8", health = health)),
    )

    private companion object {
        const val CHANNEL_ID = "rcti"
        const val STREAM_URL = "https://example.com/rcti.m3u8"
        const val VERIFIED_AT = 1_700_000_000_000L
    }
}
