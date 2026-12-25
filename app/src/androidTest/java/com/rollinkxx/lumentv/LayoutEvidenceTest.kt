package com.rollinkxx.lumentv

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rollinkxx.lumentv.core.DeviceMode
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.model.CatalogFile
import java.io.File
import java.util.zip.GZIPInputStream
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Evidence for the 2.0.0 layout: the splash, the TV channel drawer and the two
 * player bars. Functional behaviour stays covered by the other test classes.
 */
@RunWith(AndroidJUnit4::class)
class LayoutEvidenceTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test(timeout = 150_000)
    fun splashShowsLogoVersionAndConnectionStatus() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ActivityScenario.launch<MainActivity>(
            Intent(context, MainActivity::class.java),
        ).use {
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.SPLASH)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            captureScreenshot("21-splash")
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.SPLASH)
                    .fetchSemanticsNodes().isEmpty()
            }
            composeRule.waitUntil(timeoutMillis = 90_000) {
                composeRule.onAllNodesWithTag(TestTags.HOME_GRID)
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    @Test(timeout = 150_000)
    fun televisionHomeKeepsTheChannelDrawerOpen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ActivityScenario.launch<MainActivity>(
            Intent(context, MainActivity::class.java),
        ).use { scenario ->
            var isTv = false
            scenario.onActivity { activity -> isTv = DeviceMode.isTelevision(activity) }
            if (!isTv) return@use
            composeRule.waitUntil(timeoutMillis = 90_000) {
                composeRule.onAllNodesWithTag(TestTags.HOME_GRID)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.HOME_DRAWER)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.HOME_DRAWER).assertExists()
            composeRule.onAllNodesWithTag(TestTags.BROWSE_RAIL_LABEL).assertCountEquals(0)
            // Header strings are pinned exactly; truncation itself is measured from
            // the real onTextLayout pass in BrowseHeaderLayoutTest.
            val catalog = readCatalog(context)
            composeRule.onNodeWithTag(TestTags.BROWSE_TITLE)
                .assertTextEquals(context.getString(R.string.browse_title_short))
            composeRule.onNodeWithTag(TestTags.BROWSE_SUBTITLE)
                .assertTextEquals(compactLabel(catalog.channels.size))
            captureScreenshot("22-tv-channel-drawer")
        }
    }

    @Test(timeout = 180_000)
    fun channelListHeaderShowsTheCategoryNameOnce() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val expected = firstCategoryName(context)
        ActivityScenario.launch<MainActivity>(
            Intent(context, MainActivity::class.java),
        ).use {
            composeRule.waitUntil(timeoutMillis = 90_000) {
                composeRule.onAllNodesWithTag(TestTags.HOME_GRID)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.HOME_GRID)
                .performScrollToNode(hasTestTag(TestTags.CATEGORY_TILE))
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.CATEGORY_TILE)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onAllNodesWithTag(TestTags.CATEGORY_TILE)[0]
                .performSemanticsAction(SemanticsActions.OnClick)
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.CHANNEL_GRID)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            // Wait for the navigation crossfade to finish so only one header exists.
            composeRule.waitUntil(timeoutMillis = 20_000) {
                composeRule.onAllNodesWithTag(TestTags.BROWSE_TITLE)
                    .fetchSemanticsNodes().size == 1
            }
            composeRule.onAllNodesWithTag(TestTags.BROWSE_TITLE).assertCountEquals(1)
            if (expected.isNotBlank()) {
                composeRule.onNodeWithTag(TestTags.BROWSE_TITLE).assertTextEquals(expected)
            }
            captureScreenshot("24-channel-list-header")
        }
    }

    @Test(timeout = 180_000)
    fun playerKeepsTopAndBottomBarsAndTheBroadcastBadge() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        for (name in SAMPLE_FILES) {
            instrumentation.context.assets.open(name).use { input ->
                File(context.cacheDir, name).outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
        val playlist = File(context.cacheDir, "sample.m3u8")
        val intent = Intent(context, PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_STREAM_URL, Uri.fromFile(playlist).toString())
            putExtra(PlayerActivity.EXTRA_TITLE, "Uji Tata Letak")
        }
        ActivityScenario.launch<PlayerActivity>(intent).use {
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.PLAYER_SURFACE)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            if (composeRule.onAllNodesWithTag(TestTags.PLAYER_CONTROLS)
                    .fetchSemanticsNodes().isEmpty()
            ) {
                instrumentation.uiAutomation.executeShellCommand("input keyevent 23").close()
            }
            composeRule.waitUntil(timeoutMillis = 20_000) {
                composeRule.onAllNodesWithTag(TestTags.PLAYER_TOP_BAR)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.PLAYER_BOTTOM_BAR).assertExists()
            composeRule.onNodeWithTag(TestTags.PLAYER_BADGE).assertExists()
            captureScreenshot("23-player-bars")
        }
    }

    private fun readCatalog(context: android.content.Context): CatalogFile = runCatching {
        val raw = context.assets.open("channels.json.gzip").use { input ->
            GZIPInputStream(input).bufferedReader().use { it.readText() }
        }
        Json { ignoreUnknownKeys = true }.decodeFromString(CatalogFile.serializer(), raw)
    }.getOrDefault(CatalogFile())

    private fun firstCategoryName(context: android.content.Context): String =
        readCatalog(context).stats.categories.firstOrNull()?.name.orEmpty()

    private fun compactLabel(count: Int): String {
        if (count < 1_000) return "$count channel"
        val tenths = count / 100
        return "${tenths / 10},${tenths % 10} rb channel"
    }

    private fun captureScreenshot(name: String) = ScreenshotSupport.capture(name)

    private companion object {
        val SAMPLE_FILES = listOf("sample.m3u8", "sample0.ts", "sample1.ts")
    }
}
