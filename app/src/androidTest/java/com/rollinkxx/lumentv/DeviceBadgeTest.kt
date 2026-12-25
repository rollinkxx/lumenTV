package com.rollinkxx.lumentv

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.LocalVerification
import com.rollinkxx.lumentv.data.model.CatalogFile
import com.rollinkxx.lumentv.data.model.Channel
import java.io.File
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Proves the local device marker reaches the UI: the badge shows up on Home,
 * the player forget action clears it, and the active quality chip is unique.
 */
@RunWith(AndroidJUnit4::class)
class DeviceBadgeTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test(timeout = 240_000)
    fun homeShowsDeviceBadgeAndForgetActionClearsIt() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val container = (context.applicationContext as LumenTvApp).container
        val channel = indonesianChannel()
        val marker = LocalVerification(
            channelId = channel.id,
            streamUrl = channel.primaryStream?.url.orEmpty(),
            verifiedAt = System.currentTimeMillis(),
        )
        runBlocking { container.playbackMemory.markDeviceVerified(marker) }
        try {
            ActivityScenario.launch<MainActivity>(
                Intent(context, MainActivity::class.java),
            ).use {
                composeRule.waitUntil(timeoutMillis = 120_000) {
                    composeRule.onAllNodesWithTag(TestTags.HOME_GRID)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                composeRule.onNodeWithTag(TestTags.HOME_GRID)
                    .performScrollToNode(hasTestTag(TestTags.HOME_INDONESIA))
                composeRule.waitUntil(timeoutMillis = 30_000) {
                    composeRule.onAllNodesWithTag(
                        TestTags.DEVICE_BADGE,
                        useUnmergedTree = true,
                    ).fetchSemanticsNodes().isNotEmpty()
                }
                captureScreenshot("18-home-device-badge")
            }

            ActivityScenario.launch<PlayerActivity>(playerIntent(channel)).use { scenario ->
                composeRule.waitUntil(timeoutMillis = 30_000) {
                    composeRule.onAllNodesWithTag(TestTags.PLAYER_SURFACE)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                ensureControlsVisible()
                composeRule.waitUntil(timeoutMillis = 15_000) {
                    composeRule.onAllNodesWithTag(TestTags.FORGET_DEVICE_VERIFICATION)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                captureScreenshot("20-player-forget-verification")
                composeRule.onNodeWithTag(TestTags.FORGET_DEVICE_VERIFICATION)
                    .performSemanticsAction(SemanticsActions.OnClick)
                composeRule.waitUntil(timeoutMillis = 15_000) {
                    var verified = true
                    scenario.onActivity { activity ->
                        verified = activity.viewModel.state.value.isDeviceVerified
                    }
                    !verified
                }
                // Close before playback can reach the five second gate again.
                scenario.onActivity { activity -> activity.finish() }
            }
            composeRule.waitUntil(timeoutMillis = 15_000) {
                runBlocking { !container.playbackMemory.isDeviceVerified(channel.id) }
            }

            ActivityScenario.launch<MainActivity>(
                Intent(context, MainActivity::class.java),
            ).use {
                composeRule.waitUntil(timeoutMillis = 120_000) {
                    composeRule.onAllNodesWithTag(TestTags.HOME_GRID)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                composeRule.onNodeWithTag(TestTags.HOME_GRID)
                    .performScrollToNode(hasTestTag(TestTags.HOME_INDONESIA))
                composeRule.waitUntil(timeoutMillis = 30_000) {
                    composeRule.onAllNodesWithTag(TestTags.HOME_INDONESIA)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                composeRule.waitUntil(timeoutMillis = 15_000) {
                    composeRule.onAllNodesWithTag(
                        TestTags.DEVICE_BADGE,
                        useUnmergedTree = true,
                    ).fetchSemanticsNodes().isEmpty()
                }
                assertEquals(
                    "badge lokal masih tampil setelah penanda dihapus",
                    0,
                    composeRule.onAllNodesWithTag(
                        TestTags.DEVICE_BADGE,
                        useUnmergedTree = true,
                    ).fetchSemanticsNodes().size,
                )
            }
        } finally {
            runBlocking { container.playbackMemory.forgetDeviceVerified(channel.id) }
        }
    }

    @Test(timeout = 180_000)
    fun qualityChipRowMarksOnlyTheActiveStreamAndScrolls() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        for (name in SAMPLE_FILES) {
            instrumentation.context.assets.open(name).use { input ->
                File(context.cacheDir, name).outputStream().use { output -> input.copyTo(output) }
            }
        }
        val urls = ArrayList<String>()
        for (index in 1..4) {
            val copy = File(context.cacheDir, "quality-$index.m3u8")
            File(context.cacheDir, "sample.m3u8").copyTo(copy, overwrite = true)
            urls.add(Uri.fromFile(copy).toString())
        }
        val intent = Intent(context, PlayerActivity::class.java).apply {
            putStringArrayListExtra(PlayerActivity.EXTRA_STREAM_URLS, urls)
            putExtra(PlayerActivity.EXTRA_TITLE, "Uji Kualitas")
        }

        ActivityScenario.launch<PlayerActivity>(intent).use {
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.PLAYER_STREAM_CHIP_ACTIVE)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithTag(TestTags.PLAYER_STREAM_CHIP)
                    .fetchSemanticsNodes().size == 3
            }
            assertEquals(
                "label aktif muncul lebih dari sekali",
                1,
                composeRule.onAllNodesWithText("Sedang diputar", useUnmergedTree = true)
                    .fetchSemanticsNodes().size,
            )
            composeRule.onNodeWithTag(TestTags.PLAYER_STREAM_ROW).performScrollToIndex(3)
            ensureControlsVisible()
            captureScreenshot("19-player-quality-chips")
        }
    }

    private fun playerIntent(channel: Channel): Intent =
        Intent(InstrumentationRegistry.getInstrumentation().targetContext, PlayerActivity::class.java)
            .putExtra(PlayerActivity.EXTRA_CHANNEL_ID, channel.id)
            .putExtra(PlayerActivity.EXTRA_TITLE, channel.name)

    private fun indonesianChannel(): Channel {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val raw = context.assets.open("channels.json.gzip").use { input ->
            GZIPInputStream(input).bufferedReader().use { it.readText() }
        }
        val catalog = Json { ignoreUnknownKeys = true }
            .decodeFromString(CatalogFile.serializer(), raw)
        return catalog.channels.firstOrNull { it.country == "ID" && it.name.contains("RCTI") }
            ?: catalog.channels.first { it.country == "ID" && it.streams.isNotEmpty() }
    }

    private fun ensureControlsVisible() {
        val visible = composeRule.onAllNodesWithTag(TestTags.PLAYER_CONTROLS)
            .fetchSemanticsNodes().isNotEmpty()
        if (!visible) {
            // The overlay auto-hides after four seconds; a remote OK brings it back.
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .executeShellCommand("input keyevent 23").close()
        }
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithTag(TestTags.PLAYER_CONTROLS)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun captureScreenshot(name: String) = ScreenshotSupport.capture(name)

    private companion object {
        val SAMPLE_FILES = listOf("sample.m3u8", "sample0.ts", "sample1.ts")
    }
}
