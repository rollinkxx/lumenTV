package com.rollinkxx.lumentv

import android.app.Activity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.height
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rollinkxx.lumentv.core.DeviceMode
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.rollinkxx.lumentv.core.TestTags
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test(timeout = 120_000)
    fun homeHeroLeavesRoomForTheChannelGrid() {
        composeRule.waitUntil(timeoutMillis = 90_000) {
            composeRule.onAllNodesWithTag(TestTags.HOME_GRID).fetchSemanticsNodes().isNotEmpty()
        }
        val rootHeight = composeRule.onRoot().getUnclippedBoundsInRoot().height.value
        val heroHeight = composeRule.onNodeWithTag(TestTags.HOME_HERO)
            .getUnclippedBoundsInRoot().height.value
        val gridHeight = composeRule.onNodeWithTag(TestTags.HOME_GRID)
            .getUnclippedBoundsInRoot().height.value
        assertTrue("hero memakan layar: ${heroHeight}dp dari ${rootHeight}dp", heroHeight < rootHeight * 0.6f)
        assertTrue("grid channel tidak punya ruang: ${gridHeight}dp", gridHeight > rootHeight * 0.2f)
    }

    @Test(timeout = 180_000)
    fun homeCategoriesOpenChannelListAndBackToHome() {
        val isTv = isTelevision()
        composeRule.waitUntil(timeoutMillis = 90_000) {
            composeRule.onAllNodesWithTag(TestTags.HOME_GRID).fetchSemanticsNodes().isNotEmpty()
        }
        if (isTv) {
            // The TV home keeps the section strips behind the drawer.
            composeRule.onNodeWithTag(TestTags.HOME_GRID)
                .performScrollToNode(hasTestTag(TestTags.HOME_INDONESIA))
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.HOME_INDONESIA).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithText("RCTI").fetchSemanticsNodes().isNotEmpty()
            }
            val badgeCount = composeRule.onAllNodesWithTag(
                TestTags.GEO_BADGE,
                useUnmergedTree = true,
            ).fetchSemanticsNodes().size +
                composeRule.onAllNodesWithTag(
                    TestTags.VERIFIED_BADGE,
                    useUnmergedTree = true,
                ).fetchSemanticsNodes().size
            assertTrue("section Indonesia tanpa badge status", badgeCount > 0)
        }
        captureScreenshot("01-home")
        if (isTv) {
            composeRule.onNodeWithTag(TestTags.HOME_GRID)
                .performScrollToNode(hasTestTag(TestTags.CATEGORY_TILE))
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.CATEGORY_TILE).fetchSemanticsNodes().isNotEmpty()
            }
            // Semantics click works on TV remotes as well as touch screens.
            composeRule.onAllNodesWithTag(TestTags.CATEGORY_TILE)[0]
                .performSemanticsAction(SemanticsActions.OnClick)
        } else {
            openFirstCategoryFromThePicker()
        }

        composeRule.waitUntil(timeoutMillis = 30_000) {
            composeRule.onAllNodesWithTag(TestTags.CHANNEL_GRID).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 30_000) {
            composeRule.onAllNodesWithTag(TestTags.CHANNEL_TILE).fetchSemanticsNodes().isNotEmpty()
        }
        captureScreenshot("02-channel-list")

        composeRule.activityRule.scenario.onActivity { activity ->
            activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithTag(TestTags.HOME_GRID).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(TestTags.HOME_GRID).assertExists()
    }

    @Test(timeout = 180_000)
    fun indonesiaFilterShowsPriorityChannels() {
        val isTv = isTelevision()
        composeRule.waitUntil(timeoutMillis = 90_000) {
            composeRule.onAllNodesWithTag(TestTags.HOME_GRID).fetchSemanticsNodes().isNotEmpty()
        }
        // TV keeps the rows in the drawer, the phone lists them on the home screen.
        val listTag = if (isTv) TestTags.HOME_DRAWER_LIST else TestTags.HOME_GRID
        composeRule.waitUntil(timeoutMillis = 30_000) {
            composeRule.onAllNodesWithTag(TestTags.FILTER_INDONESIA)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(TestTags.FILTER_INDONESIA)
            .performSemanticsAction(SemanticsActions.OnClick)
        // Wait for the filter to reach the rows, not just for any row to exist.
        composeRule.waitUntil(timeoutMillis = 30_000) { visibleRowsAreIndonesian() }
        val rowCount = composeRule.onAllNodesWithTag(TestTags.CHANNEL_TILE)
            .fetchSemanticsNodes().size
        assertTrue("daftar filter Indonesia kosong", rowCount > 1)
        // Every visible row must belong to Indonesia: the subtitle carries the country.
        assertTrue("baris non-Indonesia masih tampil setelah filter", visibleRowsAreIndonesian())
        // A priority channel from the disclaimer list is present in the same list.
        assertTrue(
            "RCTI tidak muncul di daftar filter Indonesia",
            scrollUntilText(listTag, "RCTI"),
        )
        captureScreenshot("00-home-indonesia-filter")
    }

    @Test(timeout = 180_000)
    fun channelTileOpensThePlayer() {
        val isTv = isTelevision()
        composeRule.waitUntil(timeoutMillis = 90_000) {
            composeRule.onAllNodesWithTag(TestTags.HOME_GRID).fetchSemanticsNodes().isNotEmpty()
        }
        if (isTv) {
            composeRule.onNodeWithTag(TestTags.HOME_GRID)
                .performScrollToNode(hasTestTag(TestTags.CATEGORY_TILE))
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.CATEGORY_TILE).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onAllNodesWithTag(TestTags.CATEGORY_TILE)[0]
                .performSemanticsAction(SemanticsActions.OnClick)
        } else {
            openFirstCategoryFromThePicker()
        }
        composeRule.waitUntil(timeoutMillis = 30_000) {
            composeRule.onAllNodesWithTag(TestTags.CHANNEL_TILE).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithTag(TestTags.CHANNEL_TILE)[0]
            .performSemanticsAction(SemanticsActions.OnClick)

        var player: Activity? = null
        val deadline = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < deadline && player == null) {
            player = currentActivity()
            if (player !is PlayerActivity) {
                player = null
                Thread.sleep(200)
            }
        }
        assertTrue("PlayerActivity tidak terbuka dari daftar channel", player is PlayerActivity)
        captureScreenshot("07-player-from-home")

        InstrumentationRegistry.getInstrumentation().runOnMainSync { player?.finish() }
    }

    /** True when every composed channel row carries the Indonesian country line. */
    private fun visibleRowsAreIndonesian(): Boolean {
        val nodes = composeRule.onAllNodesWithTag(TestTags.CHANNEL_TILE).fetchSemanticsNodes()
        if (nodes.isEmpty()) return false
        return nodes.all { node ->
            node.config.getOrNull(SemanticsProperties.Text)
                ?.any { text -> text.text.contains("Indonesia") } == true
        }
    }

    /**
     * Scrolls the channel list until [text] shows up. ScrollBy is used directly so a
     * missing node fails this assertion instead of printing the semantics tree.
     */
    private fun scrollUntilText(listTag: String, text: String, maxSteps: Int = 80): Boolean {
        repeat(maxSteps) {
            if (composeRule.onAllNodesWithText(text, substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            ) {
                return true
            }
            composeRule.onAllNodesWithTag(listTag)[0].performSemanticsAction(
                SemanticsActions.ScrollBy,
            ) { scrollBy -> scrollBy(0f, 900f) }
        }
        return composeRule.onAllNodesWithText(text, substring = true)
            .fetchSemanticsNodes().isNotEmpty()
    }

    /** Phone home has no section strips, so categories open from the picker dialog. */
    private fun openFirstCategoryFromThePicker() {
        composeRule.waitUntil(timeoutMillis = 30_000) {
            composeRule.onAllNodesWithTag(TestTags.HOME_ACTION_CATEGORIES)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(TestTags.HOME_ACTION_CATEGORIES)
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitUntil(timeoutMillis = 30_000) {
            composeRule.onAllNodesWithTag(TestTags.CATEGORY_DIALOG_ROW)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithTag(TestTags.CATEGORY_DIALOG_ROW)[0]
            .performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun isTelevision(): Boolean {
        var isTv = false
        composeRule.activityRule.scenario.onActivity { activity ->
            isTv = DeviceMode.isTelevision(activity)
        }
        return isTv
    }

    private fun currentActivity(): Activity? {
        var activity: Activity? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            activity = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
                .firstOrNull()
        }
        return activity
    }

    private fun captureScreenshot(name: String) = ScreenshotSupport.capture(name)
}
