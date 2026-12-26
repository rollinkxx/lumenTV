package com.rollinkxx.lumentv

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rollinkxx.lumentv.core.DeviceMode
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.ChannelCatalog
import com.rollinkxx.lumentv.data.model.CatalogFile
import com.rollinkxx.lumentv.ui.browse.BrowseMetrics
import java.io.File
import java.util.zip.GZIPInputStream
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Evidence for the 2.1.0 layout: the splash, the floating TV drawer on the left,
 * the variant pills, the phone list with its reload button, the category dialog
 * and the two player bars. Functional behaviour stays covered by the other test
 * classes.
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
            composeRule.onNodeWithTag(TestTags.BROWSE_HEADER).assertExists()
            // The rail is icon-only in 2.1.0, so its labels never reach the tree.
            composeRule.onAllNodesWithText("Cari").assertCountEquals(0)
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
        ).use { scenario ->
            var isTv = false
            scenario.onActivity { activity -> isTv = DeviceMode.isTelevision(activity) }
            composeRule.waitUntil(timeoutMillis = 90_000) {
                composeRule.onAllNodesWithTag(TestTags.HOME_GRID)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            if (isTv) {
                composeRule.onNodeWithTag(TestTags.HOME_GRID)
                    .performScrollToNode(hasTestTag(TestTags.CATEGORY_TILE))
                composeRule.waitUntil(timeoutMillis = 30_000) {
                    composeRule.onAllNodesWithTag(TestTags.CATEGORY_TILE)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                composeRule.onAllNodesWithTag(TestTags.CATEGORY_TILE)[0]
                    .performSemanticsAction(SemanticsActions.OnClick)
            } else {
                // The phone home has no category strip: the picker opens the list.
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
                composeRule.onAllNodesWithTag(TestTags.CATEGORY_PILL, useUnmergedTree = true)
                    .assertCountEquals(composeRule.onAllNodesWithTag(TestTags.CATEGORY_DIALOG_ROW)
                        .fetchSemanticsNodes().size)
                composeRule.onAllNodesWithTag(TestTags.CATEGORY_DIALOG_ROW)[0]
                    .performSemanticsAction(SemanticsActions.OnClick)
            }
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

    @Test(timeout = 150_000)
    fun televisionDrawerFloatsOnTheLeftWithOneSelectedRow() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ActivityScenario.launch<MainActivity>(
            Intent(context, MainActivity::class.java),
        ).use { scenario ->
            var isTv = false
            scenario.onActivity { activity -> isTv = DeviceMode.isTelevision(activity) }
            if (!isTv) return@use
            composeRule.waitUntil(timeoutMillis = 90_000) {
                composeRule.onAllNodesWithTag(TestTags.HOME_DRAWER)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.CHANNEL_TILE)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            // The preselected row is the first channel with feed variants, which can
            // sit below the fold on a 540 dp tall TV screen.
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.HOME_DRAWER_LIST)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onAllNodesWithTag(TestTags.HOME_DRAWER_LIST)[0].performScrollToNode(
                hasTestTag(TestTags.CHANNEL_TILE) and isSelected(),
            )
            val root = composeRule.onRoot().getUnclippedBoundsInRoot()
            val drawer = composeRule.onNodeWithTag(TestTags.HOME_DRAWER)
                .getUnclippedBoundsInRoot()
            assertEquals(
                "drawer tidak berjarak 16 dp dari tepi kiri",
                BrowseMetrics.DrawerMargin.value,
                drawer.left.value,
                1.5f,
            )
            assertEquals(
                "drawer tidak menyisakan 16 dp di atas",
                BrowseMetrics.DrawerMargin.value,
                drawer.top.value,
                1.5f,
            )
            val expectedWidth = (root.width.value - 2 * BrowseMetrics.DrawerMargin.value) *
                BrowseMetrics.DRAWER_WIDTH_FRACTION
            assertEquals(
                "lebar drawer bukan 47 persen layar",
                expectedWidth,
                drawer.width.value,
                4f,
            )
            assertTrue(
                "drawer tidak berada di paruh kiri: kanan ${drawer.right.value} " +
                    "dari lebar ${root.width.value}",
                drawer.right.value < root.width.value * 0.6f,
            )
            val selectedRows = composeRule.onAllNodes(
                hasTestTag(TestTags.CHANNEL_TILE) and isSelected(),
            ).fetchSemanticsNodes()
            assertTrue("tidak ada baris terpilih di drawer", selectedRows.isNotEmpty())
            assertTrue(
                "baris terpilih lebih dari satu di satu drawer",
                selectedRows.size == 1,
            )
            captureScreenshot("25-tv-drawer-left")
        }
    }

    @Test(timeout = 150_000)
    fun televisionDrawerShowsTheChannelVariantPills() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ActivityScenario.launch<MainActivity>(
            Intent(context, MainActivity::class.java),
        ).use { scenario ->
            var isTv = false
            scenario.onActivity { activity -> isTv = DeviceMode.isTelevision(activity) }
            if (!isTv) return@use
            composeRule.waitUntil(timeoutMillis = 90_000) {
                composeRule.onAllNodesWithTag(TestTags.VARIANT_ROW)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.VARIANT_PILL_ACTIVE)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            val active = composeRule.onAllNodesWithTag(TestTags.VARIANT_PILL_ACTIVE)
                .fetchSemanticsNodes().size
            val inactive = composeRule.onAllNodesWithTag(TestTags.VARIANT_PILL)
                .fetchSemanticsNodes().size
            assertEquals("pil varian aktif harus tunggal", 1, active)
            assertTrue(
                "baris pil varian hanya berisi satu feed ($active aktif, $inactive lain)",
                active + inactive >= 2,
            )
            captureScreenshot("26-tv-variant-pills")
        }
    }

    @Test(timeout = 180_000)
    fun phoneChannelListFillsTheScreenWithTheReloadButton() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ActivityScenario.launch<MainActivity>(
            Intent(context, MainActivity::class.java),
        ).use { scenario ->
            var isTv = true
            scenario.onActivity { activity -> isTv = DeviceMode.isTelevision(activity) }
            if (isTv) return@use
            composeRule.waitUntil(timeoutMillis = 90_000) {
                composeRule.onAllNodesWithTag(TestTags.HOME_GRID)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            val root = composeRule.onRoot().getUnclippedBoundsInRoot()
            val list = composeRule.onNodeWithTag(TestTags.HOME_GRID)
                .getUnclippedBoundsInRoot()
            assertTrue(
                "daftar channel tidak memakai layar penuh: ${list.height.value} dari " +
                    "${root.height.value}",
                list.height.value > root.height.value * 0.5f,
            )
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.RELOAD_PLAYLIST)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            val reload = composeRule.onNodeWithTag(TestTags.RELOAD_PLAYLIST)
                .getUnclippedBoundsInRoot()
            assertTrue(
                "tombol muat ulang tidak di bawah layar: ${reload.bottom.value}",
                reload.bottom.value > root.height.value * 0.75f,
            )
            captureScreenshot("27-phone-channel-list")
        }
    }

    @Test(timeout = 180_000)
    fun phoneCategoryDialogUsesTheDrawerPanel() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ActivityScenario.launch<MainActivity>(
            Intent(context, MainActivity::class.java),
        ).use { scenario ->
            var isTv = true
            scenario.onActivity { activity -> isTv = DeviceMode.isTelevision(activity) }
            if (isTv) return@use
            composeRule.waitUntil(timeoutMillis = 90_000) {
                composeRule.onAllNodesWithTag(TestTags.HOME_GRID)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.HOME_ACTION_CATEGORIES)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.HOME_ACTION_CATEGORIES)
                .performSemanticsAction(SemanticsActions.OnClick)
            composeRule.waitUntil(timeoutMillis = 30_000) {
                composeRule.onAllNodesWithTag(TestTags.CATEGORY_DIALOG)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.CATEGORY_DIALOG_TITLE)
                .assertTextEquals(context.getString(R.string.dialog_categories_title))
            assertTrue(
                "dialog kategori tanpa baris",
                composeRule.onAllNodesWithTag(TestTags.CATEGORY_DIALOG_ROW)
                    .fetchSemanticsNodes().isNotEmpty(),
            )
            captureScreenshot("28-phone-category-dialog")
            composeRule.onNodeWithTag(TestTags.DIALOG_CANCEL)
                .performSemanticsAction(SemanticsActions.OnClick)
            composeRule.waitUntil(timeoutMillis = 20_000) {
                composeRule.onAllNodesWithTag(TestTags.CATEGORY_DIALOG)
                    .fetchSemanticsNodes().isEmpty()
            }
        }
    }

    private fun readCatalog(context: android.content.Context): CatalogFile = runCatching {
        val raw = context.assets.open("channels.json.gzip").use { input ->
            GZIPInputStream(input).bufferedReader().use { it.readText() }
        }
        Json { ignoreUnknownKeys = true }.decodeFromString(CatalogFile.serializer(), raw)
    }.getOrDefault(CatalogFile())

    private fun firstCategoryName(context: android.content.Context): String {
        val file = readCatalog(context)
        // The screen uses the catalog order, which puts the Aura groups first.
        return ChannelCatalog(file.channels, file.stats.categories, file.stats.countries)
            .categories.firstOrNull()?.name.orEmpty()
    }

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
