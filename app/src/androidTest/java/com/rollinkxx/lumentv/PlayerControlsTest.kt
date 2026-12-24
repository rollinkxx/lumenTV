package com.rollinkxx.lumentv

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rollinkxx.lumentv.core.DeviceMode
import com.rollinkxx.lumentv.core.TestTags
import java.io.File
import java.io.FileOutputStream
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

    @Test
    fun controlsExposeBrightnessAndVolumeSlidersThenAutoHide() {
        launchPlayer().use { scenario ->
            composeRule.waitUntil(timeoutMillis = 20_000) {
                composeRule.onAllNodesWithTag(TestTags.BRIGHTNESS_SLIDER)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.BRIGHTNESS_SLIDER).assertExists()
            composeRule.onNodeWithTag(TestTags.VOLUME_SLIDER).assertExists()
            composeRule.onNodeWithTag(TestTags.PLAYER_CONTROLS).assertExists()
            captureScreenshot("05-player-controls")

            composeRule.waitUntil(timeoutMillis = 20_000) {
                composeRule.onAllNodesWithTag(TestTags.BRIGHTNESS_SLIDER)
                    .fetchSemanticsNodes().isEmpty()
            }
            composeRule.onAllNodesWithTag(TestTags.VOLUME_SLIDER).assertCountEquals(0)
            assertNotEquals(Lifecycle.State.DESTROYED, scenario.state)
        }
    }

    @Test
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
    ) {
        val deadline = SystemClock.elapsedRealtime() + ORIENTATION_TIMEOUT_MS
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

    private fun captureScreenshot(name: String) {
        runCatching {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val bitmap: Bitmap = instrumentation.uiAutomation.takeScreenshot()
            val directory = File(
                instrumentation.targetContext.getExternalFilesDir(null),
                "screenshots",
            )
            directory.mkdirs()
            FileOutputStream(File(directory, "$name.png")).use { output ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 90, output)
            }
        }
    }

    private companion object {
        val SAMPLE_FILES = listOf("sample.m3u8", "sample0.ts", "sample1.ts")
        const val ORIENTATION_TIMEOUT_MS = 20_000L
    }
}
