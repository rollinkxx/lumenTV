package com.rollinkxx.lumentv

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rollinkxx.lumentv.core.DeviceMode
import com.rollinkxx.lumentv.core.TestTags
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerControlsTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test(timeout = 150_000)
    fun controlsExposeSlidersOnTelevisionAndAutoHideEverywhere() {
        launchPlayer().use { scenario ->
            composeRule.waitUntil(timeoutMillis = 20_000) {
                composeRule.onAllNodesWithTag(TestTags.PLAYER_CONTROLS)
                    .fetchSemanticsNodes().isNotEmpty() ||
                    composeRule.onAllNodesWithTag(TestTags.BRIGHTNESS_SLIDER)
                        .fetchSemanticsNodes().isNotEmpty()
            }
            var isTv = false
            scenario.onActivity { activity -> isTv = DeviceMode.isTelevision(activity) }
            if (isTv) {
                composeRule.onNodeWithTag(TestTags.BRIGHTNESS_SLIDER).assertExists()
                composeRule.onNodeWithTag(TestTags.VOLUME_SLIDER).assertExists()
            } else {
                // The phone player has no always-visible icons or sliders.
                composeRule.onAllNodesWithTag(TestTags.BRIGHTNESS_SLIDER).assertCountEquals(0)
                composeRule.onAllNodesWithTag(TestTags.VOLUME_SLIDER).assertCountEquals(0)
                composeRule.onNodeWithTag(TestTags.PLAYER_GESTURE).assertExists()
            }
            composeRule.onNodeWithTag(TestTags.PLAYER_CONTROLS).assertExists()
            waitForReady(scenario)
            if (composeRule.onAllNodesWithTag(TestTags.PLAYER_CONTROLS)
                    .fetchSemanticsNodes().isEmpty()
            ) {
                InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(
                    "input keyevent 23",
                ).close()
                composeRule.waitUntil(timeoutMillis = 10_000) {
                    composeRule.onAllNodesWithTag(TestTags.PLAYER_CONTROLS)
                        .fetchSemanticsNodes().isNotEmpty()
                }
            }
            VideoVisibility.assertVideoVisible("overlay kontrol dengan media lokal")
            captureScreenshot("11-video-with-controls")
            captureScreenshot("05-player-controls")

            composeRule.waitUntil(timeoutMillis = 20_000) {
                composeRule.onAllNodesWithTag(TestTags.PLAYER_CONTROLS)
                    .fetchSemanticsNodes().isEmpty()
            }
            assertNotEquals(Lifecycle.State.DESTROYED, scenario.state)
        }
    }

    @Test(timeout = 150_000)
    fun verticalGesturesChangeBrightnessAndVolumeAndIndicatorHides() {
        launchPlayer().use { scenario ->
            var isTv = false
            scenario.onActivity { activity -> isTv = DeviceMode.isTelevision(activity) }
            if (isTv) return@use

            waitForReady(scenario)
            var brightnessBefore = -1f
            var volumeBefore = -1
            var maxVolume = 1
            scenario.onActivity { activity ->
                brightnessBefore = activity.window.attributes.screenBrightness
                val manager = activity.getSystemService(android.content.Context.AUDIO_SERVICE)
                    as android.media.AudioManager
                maxVolume = manager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
                manager.setStreamVolume(
                    android.media.AudioManager.STREAM_MUSIC,
                    maxVolume / 2,
                    0,
                )
                volumeBefore = manager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
            }
            // Hide the controls so the gesture layer receives the swipe.
            composeRule.onNodeWithTag(TestTags.PLAYER_GESTURE).performTouchInput {
                click(Offset(width * 0.5f, height * 0.5f))
            }
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithTag(TestTags.PLAYER_CONTROLS)
                    .fetchSemanticsNodes().isEmpty()
            }
            captureScreenshot("12-phone-gesture-before")

            composeRule.onNodeWithTag(TestTags.PLAYER_GESTURE).performTouchInput {
                swipe(
                    start = Offset(width * 0.25f, height * 0.85f),
                    end = Offset(width * 0.25f, height * 0.15f),
                    durationMillis = 300,
                )
            }
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.GESTURE_INDICATOR)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            Thread.sleep(INDICATOR_RENDER_MS)
            captureScreenshot("13-phone-gesture-brightness")

            var brightnessAfter = -1f
            scenario.onActivity { activity ->
                brightnessAfter = activity.window.attributes.screenBrightness
            }
            assertTrue(
                "gestur kecerahan tidak menaikkan nilai ($brightnessBefore -> $brightnessAfter)",
                brightnessAfter > 0.5f,
            )

            composeRule.waitUntil(timeoutMillis = 6_000) {
                composeRule.onAllNodesWithTag(TestTags.GESTURE_INDICATOR)
                    .fetchSemanticsNodes().isEmpty()
            }

            composeRule.onNodeWithTag(TestTags.PLAYER_GESTURE).performTouchInput {
                swipe(
                    start = Offset(width * 0.75f, height * 0.85f),
                    end = Offset(width * 0.75f, height * 0.15f),
                    durationMillis = 300,
                )
            }
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.GESTURE_INDICATOR)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            Thread.sleep(INDICATOR_RENDER_MS)
            captureScreenshot("14-phone-gesture-volume")
            var volumeAfter = -1
            scenario.onActivity { activity ->
                val manager = activity.getSystemService(android.content.Context.AUDIO_SERVICE)
                    as android.media.AudioManager
                volumeAfter = manager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
            }
            assertTrue(
                "gestur volume tidak menaikkan nilai ($volumeBefore -> $volumeAfter)",
                volumeAfter > volumeBefore,
            )
            assertTrue("volume melebihi maksimum", volumeAfter <= maxVolume)
            composeRule.waitUntil(timeoutMillis = 6_000) {
                composeRule.onAllNodesWithTag(TestTags.GESTURE_INDICATOR)
                    .fetchSemanticsNodes().isEmpty()
            }
        }
    }

    @Test(timeout = 150_000)
    fun phoneRotationFollowsSensorEvenWhenAutoRotateIsDisabled() {
        var isTv = false
        launchPlayer().use { scenario ->
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.PLAYER_SURFACE)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            scenario.onActivity { activity -> isTv = DeviceMode.isTelevision(activity) }
            if (isTv) return@use

            val previousAutoRotate = shell("settings get system accelerometer_rotation")
                .trim()
                .ifBlank { "1" }
            var identityBefore = 0
            scenario.onActivity { activity ->
                identityBefore = System.identityHashCode(activity)
            }
            try {
                shell("settings put system accelerometer_rotation 0")
                // SENSOR ignores the user's rotation lock; USER would honour it.
                assertEquals(
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR,
                    requestedOrientation(scenario),
                )
                // UiDevice.setOrientation* freezes the accelerometer, so a SENSOR
                // activity correctly keeps its last sensor orientation. The host
                // runner watches this marker and injects a real accelerometer
                // vector through the emulator console instead.
                Log.i(ROTATION_TAG, "REQUEST_LANDSCAPE")
                waitForOrientation(
                    scenario,
                    Configuration.ORIENTATION_LANDSCAPE,
                    SENSOR_ROTATION_TIMEOUT_MS,
                )
                Thread.sleep(ROTATION_SETTLE_MS)
                scenario.onActivity { activity ->
                    assertEquals(
                        "activity dibuat ulang saat rotasi sensor",
                        identityBefore,
                        System.identityHashCode(activity),
                    )
                }
                captureScreenshot("15-phone-sensor-landscape")
            } finally {
                Log.i(ROTATION_TAG, "REQUEST_RESET")
                shell("settings put system accelerometer_rotation $previousAutoRotate")
                // Leave the next test in a settled portrait surface.
                runCatching {
                    waitForOrientation(
                        scenario,
                        Configuration.ORIENTATION_PORTRAIT,
                        ORIENTATION_TIMEOUT_MS,
                    )
                }
                Thread.sleep(ROTATION_SETTLE_MS)
            }
        }
    }

    private fun requestedOrientation(scenario: ActivityScenario<PlayerActivity>): Int {
        var orientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        scenario.onActivity { activity -> orientation = activity.requestedOrientation }
        return orientation
    }

    private fun shell(command: String): String {
        val descriptor = InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand(command)
        return descriptor.use {
            java.io.FileInputStream(it.fileDescriptor).use { stream ->
                stream.readBytes().decodeToString()
            }
        }
    }

    @Test(timeout = 150_000)
    fun minimizeEntersPictureInPictureWhenSupported() {
        launchPlayer().use { scenario ->
            composeRule.waitUntil(timeoutMillis = 20_000) {
                composeRule.onAllNodesWithTag(TestTags.MINIMIZE_BUTTON)
                    .fetchSemanticsNodes().isNotEmpty() ||
                    composeRule.onAllNodesWithTag(TestTags.PLAYER_CONTROLS)
                        .fetchSemanticsNodes().isEmpty()
            }
            var supportsPip = false
            scenario.onActivity { activity ->
                supportsPip = activity.packageManager
                    .hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
            }
            if (!supportsPip) {
                composeRule.onAllNodesWithTag(TestTags.MINIMIZE_BUTTON).assertCountEquals(0)
                return@use
            }
            if (composeRule.onAllNodesWithTag(TestTags.MINIMIZE_BUTTON)
                    .fetchSemanticsNodes().isEmpty()
            ) {
                // Controls already auto-hid; a D-pad center press brings them back
                // on both the phone and the TV AVD.
                InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(
                    "input keyevent 23",
                ).close()
                composeRule.waitUntil(timeoutMillis = 10_000) {
                    composeRule.onAllNodesWithTag(TestTags.MINIMIZE_BUTTON)
                        .fetchSemanticsNodes().isNotEmpty()
                }
            }
            var channelIdBefore: String? = null
            scenario.onActivity { activity ->
                channelIdBefore = activity.viewModel.state.value.channel?.id
            }
            var hasStreams = false
            val stateDeadline = SystemClock.elapsedRealtime() + 15_000
            while (SystemClock.elapsedRealtime() < stateDeadline) {
                scenario.onActivity { activity ->
                    hasStreams = activity.viewModel.state.value.streams.isNotEmpty()
                }
                if (hasStreams) break
                Thread.sleep(200)
            }
            assertTrue("player belum menyiapkan stream lokal", hasStreams)
            composeRule.onNodeWithTag(TestTags.MINIMIZE_BUTTON).performClick()

            var inPip = false
            val deadline = SystemClock.elapsedRealtime() + PIP_TIMEOUT_MS
            while (SystemClock.elapsedRealtime() < deadline) {
                scenario.onActivity { activity -> inPip = activity.isInPictureInPictureMode }
                if (inPip) break
                Thread.sleep(200)
            }
            assertTrue("activity tidak masuk picture-in-picture", inPip)

            var channelIdInPip: String? = null
            var playbackAliveInPip = false
            scenario.onActivity { activity ->
                val state = activity.viewModel.state.value
                channelIdInPip = state.channel?.id
                playbackAliveInPip = state.streams.isNotEmpty() &&
                    (state.isPlaying || state.isReady || state.isBuffering)
            }
            assertEquals("channel berubah saat masuk PiP", channelIdBefore, channelIdInPip)
            assertTrue("playback berhenti saat masuk PiP", playbackAliveInPip)
            assertTrue("overlay kontrol masih tampil saat PiP", awaitOverlayHidden(scenario))
            // Let the PiP transition animation finish before grabbing evidence.
            Thread.sleep(PIP_SETTLE_MS)
            ScreenshotSupport.capture("08-player-minimized", requireAppFocus = false)

            // Expand path: the activity reports leaving PiP, controls come back and
            // the same channel/playback state is still there.
            scenario.onActivity { activity ->
                activity.onPictureInPictureModeChanged(false, activity.resources.configuration)
            }
            scenario.onActivity { activity ->
                val state = activity.viewModel.state.value
                assertTrue(
                    "overlay tidak kembali setelah keluar PiP",
                    !activity.isOverlayHiddenForPictureInPicture,
                )
                assertEquals("channel hilang setelah keluar PiP", channelIdBefore, state.channel?.id)
                assertTrue("stream hilang setelah keluar PiP", state.streams.isNotEmpty())
            }
            ScreenshotSupport.capture("09-player-expanded", requireAppFocus = false)
        }
    }

    @Test(timeout = 150_000)
    fun homeKeyAutoEntersPictureInPictureWhenSupported() {
        launchPlayer().use { scenario ->
            var supportsPip = false
            var isTv = false
            scenario.onActivity { activity ->
                isTv = DeviceMode.isTelevision(activity)
                supportsPip = activity.packageManager
                    .hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
            }
            // Home-key auto-enter is a phone behaviour; the TV Home key belongs to
            // the launcher, so only the button path is asserted there.
            if (!supportsPip || isTv) return@use

            var hasStreams = false
            val streamDeadline = SystemClock.elapsedRealtime() + 20_000
            while (SystemClock.elapsedRealtime() < streamDeadline) {
                scenario.onActivity { activity ->
                    hasStreams = activity.viewModel.state.value.streams.isNotEmpty()
                }
                if (hasStreams) break
                Thread.sleep(200)
            }
            assertTrue("player belum menyiapkan stream lokal", hasStreams)

            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(
                "input keyevent 3",
            ).close()

            var inPip = false
            val deadline = SystemClock.elapsedRealtime() + PIP_TIMEOUT_MS
            while (SystemClock.elapsedRealtime() < deadline) {
                scenario.onActivity { activity -> inPip = activity.isInPictureInPictureMode }
                if (inPip) break
                Thread.sleep(200)
            }
            assertTrue("Home tidak masuk picture-in-picture otomatis", inPip)

            var playbackAlive = false
            scenario.onActivity { activity ->
                val state = activity.viewModel.state.value
                playbackAlive = state.streams.isNotEmpty() &&
                    (state.isPlaying || state.isReady || state.isBuffering)
            }
            assertTrue("playback berhenti saat auto-enter PiP", playbackAlive)
            assertTrue(
                "overlay kontrol masih tampil saat auto-enter PiP",
                awaitOverlayHidden(scenario),
            )
            Thread.sleep(PIP_SETTLE_MS)
            ScreenshotSupport.capture("10-auto-pip", requireAppFocus = false)
        }
    }

    @Test(timeout = 150_000)
    fun playerOnlyForcesLandscapeOnTelevision() {
        var isTv = false
        var identityBefore = 0
        launchPlayer().use { scenario ->
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.PLAYER_SURFACE)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            scenario.onActivity { activity ->
                isTv = DeviceMode.isTelevision(activity)
                identityBefore = System.identityHashCode(activity)
                if (isTv) {
                    assertEquals(
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                        activity.requestedOrientation,
                    )
                } else {
                    assertNotEquals(
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                        activity.requestedOrientation,
                    )
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            }
            if (!isTv) {
                waitForOrientation(scenario, Configuration.ORIENTATION_PORTRAIT)
                scenario.onActivity { activity ->
                    assertEquals(
                        Configuration.ORIENTATION_PORTRAIT,
                        activity.resources.configuration.orientation,
                    )
                    assertEquals(
                        "activity dibuat ulang saat rotasi",
                        identityBefore,
                        System.identityHashCode(activity),
                    )
                }
                captureScreenshot("06-player-portrait")
                scenario.onActivity { activity ->
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                }
                waitForOrientation(scenario, Configuration.ORIENTATION_LANDSCAPE)
                scenario.onActivity { activity ->
                    assertEquals(
                        "activity dibuat ulang saat rotasi landscape",
                        identityBefore,
                        System.identityHashCode(activity),
                    )
                }
                Thread.sleep(1_500)
                captureScreenshot("04-player-landscape")
            }
            composeRule.onNodeWithTag(TestTags.PLAYER_SURFACE).assertExists()
        }
    }

    private fun launchPlayer(): ActivityScenario<PlayerActivity> {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val targetContext = instrumentation.targetContext
        for (name in SAMPLE_FILES) {
            instrumentation.context.assets.open(name).use { input ->
                File(targetContext.cacheDir, name).outputStream().use { output -> input.copyTo(output) }
            }
        }
        val playlist = File(targetContext.cacheDir, "sample.m3u8")
        val intent = Intent(targetContext, PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_STREAM_URL, Uri.fromFile(playlist).toString())
            putExtra(PlayerActivity.EXTRA_TITLE, "Uji Kontrol")
        }
        return ActivityScenario.launch(intent)
    }

    private fun waitForOrientation(
        scenario: ActivityScenario<PlayerActivity>,
        expected: Int,
        timeoutMs: Long = ORIENTATION_TIMEOUT_MS,
    ) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (scenario.state == Lifecycle.State.DESTROYED) {
                throw AssertionError("PlayerActivity selesai sebelum orientasi berubah")
            }
            var orientation = Configuration.ORIENTATION_UNDEFINED
            scenario.onActivity { activity ->
                orientation = activity.resources.configuration.orientation
            }
            if (orientation == expected) return
            Thread.sleep(200)
        }
        assertTrue("orientasi tidak berubah ke $expected", false)
    }

    private fun waitForReady(scenario: ActivityScenario<PlayerActivity>) {
        val deadline = SystemClock.elapsedRealtime() + 30_000
        while (SystemClock.elapsedRealtime() < deadline) {
            var ready = false
            scenario.onActivity { activity -> ready = activity.viewModel.state.value.isReady }
            if (ready) return
            Thread.sleep(200)
        }
        throw AssertionError("media lokal tidak siap sebelum cek piksel")
    }

    private fun awaitOverlayHidden(
        scenario: ActivityScenario<PlayerActivity>,
        timeoutMs: Long = 5_000L,
    ): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            var hidden = false
            scenario.onActivity { activity ->
                hidden = activity.isOverlayHiddenForPictureInPicture
            }
            if (hidden) return true
            Thread.sleep(100)
        }
        return false
    }

    private fun captureScreenshot(name: String) = ScreenshotSupport.capture(name)

    private companion object {
        val SAMPLE_FILES = listOf("sample.m3u8", "sample0.ts", "sample1.ts")
        const val ORIENTATION_TIMEOUT_MS = 20_000L
        const val SENSOR_ROTATION_TIMEOUT_MS = 30_000L
        const val ROTATION_TAG = "LumenRotate"
        const val INDICATOR_RENDER_MS = 400L
        const val ROTATION_SETTLE_MS = 800L
        const val PIP_TIMEOUT_MS = 15_000L
        const val PIP_SETTLE_MS = 2_000L
    }
}
