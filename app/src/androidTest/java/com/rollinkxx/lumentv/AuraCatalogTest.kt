package com.rollinkxx.lumentv

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rollinkxx.lumentv.core.DeviceMode
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.CatalogGroups
import com.rollinkxx.lumentv.data.model.CatalogFile
import java.util.zip.GZIPInputStream
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Evidence for the 2.3.0 catalog: every shipped channel comes from the Aura TV
 * list, no name is repeated, the category picker follows the Aura group order
 * and a row keeps its merged server count.
 */
@RunWith(AndroidJUnit4::class)
class AuraCatalogTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test(timeout = 60_000)
    fun shippedCatalogOnlyContainsChannelsFromTheAuraGroups() {
        val catalog = readCatalog()
        assertTrue("katalog terlalu kecil: ${catalog.channels.size}", catalog.channels.size >= 100)
        for (channel in catalog.channels) {
            assertTrue(
                "${channel.id} tanpa kategori Aura: ${channel.categories}",
                CatalogGroups.isAura(channel.categories.firstOrNull()),
            )
            assertEquals(
                "${channel.id} punya lebih dari satu kategori Aura: ${channel.categories}",
                1,
                channel.categories.count { CatalogGroups.isAura(it) },
            )
        }
    }

    @Test(timeout = 60_000)
    fun shippedCatalogHasNoRepeatedName() {
        val catalog = readCatalog()
        val duplicates = catalog.channels
            .groupBy { nameKey(it.name) }
            .filterValues { members -> members.size > 1 }
        assertTrue(
            "daftar masih memuat nama ganda: " +
                duplicates.mapValues { (_, members) -> members.map { it.name } },
            duplicates.isEmpty(),
        )
    }

    @Test(timeout = 150_000)
    fun categoryPickerListsTheFiveAuraGroupsFirst() {
        if (isTelevision()) return
        composeRule.waitUntil(timeoutMillis = 90_000) {
            composeRule.onAllNodesWithTag(TestTags.HOME_GRID).fetchSemanticsNodes().isNotEmpty()
        }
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
        val rows = composeRule.onAllNodesWithTag(TestTags.CATEGORY_DIALOG_ROW)
        assertTrue(
            "dialog kategori kurang dari lima grup Aura",
            rows.fetchSemanticsNodes().size >= CatalogGroups.AURA.size,
        )
        CatalogGroups.AURA.forEachIndexed { index, group ->
            rows[index].assertTextContains(group.name, substring = true)
        }
        captureScreenshot("29-aura-category-order")
    }

    @Test(timeout = 180_000)
    fun channelListShowsTheAuraGroupAndTheServerCount() {
        val isTv = isTelevision()
        composeRule.waitUntil(timeoutMillis = 90_000) {
            composeRule.onAllNodesWithTag(TestTags.HOME_GRID).fetchSemanticsNodes().isNotEmpty()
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
        composeRule.waitUntil(timeoutMillis = 30_000) {
            composeRule.onAllNodesWithTag(TestTags.CHANNEL_TILE).fetchSemanticsNodes().isNotEmpty()
        }

        val catalog = readCatalog()
        val visible = composeRule.onAllNodesWithTag(TestTags.CHANNEL_TILE).fetchSemanticsNodes().size
        assertTrue("daftar channel kosong", visible > 0)
        val expectedGroup = CatalogGroups.AURA.first().name
        assertTrue(
            "tidak ada baris dengan grup $expectedGroup",
            composeRule.onAllNodesWithText(expectedGroup, substring = true)
                .fetchSemanticsNodes().isNotEmpty(),
        )
        // Every row prints "<n> server"; n must be a stream count the catalog has.
        val counts = catalog.channels.map { it.streams.size }.toSet()
        val pills = composeRule.onAllNodes(hasText(" server", substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .mapNotNull { node -> node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") }
            .mapNotNull { text -> Regex("(\\d+) server").find(text)?.groupValues?.get(1)?.toInt() }
        assertTrue("baris tanpa pil jumlah server", pills.isNotEmpty())
        assertTrue(
            "pil jumlah server tidak cocok dengan stream katalog: ${pills.filterNot { it in counts }}",
            pills.all { it in counts },
        )
        captureScreenshot("31-aura-channel-list")
    }

    private fun isTelevision(): Boolean {
        var isTv = false
        composeRule.activityRule.scenario.onActivity { activity ->
            isTv = DeviceMode.isTelevision(activity)
        }
        return isTv
    }

    private fun readCatalog(): CatalogFile {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val raw = context.assets.open("channels.json.gzip").use { stream ->
            GZIPInputStream(stream).bufferedReader().use { it.readText() }
        }
        return Json { ignoreUnknownKeys = true }
            .decodeFromString(CatalogFile.serializer(), raw)
    }

    private fun nameKey(name: String): String {
        val withoutBrackets = Regex("[\\[(].*?[\\])]").replace(name, " ")
        val withoutQuality = Regex(
            "(?i)(?<![0-9a-z])(?:fhd|uhd|hevc|h265|h\\.265|x265|x264|hd|sd|4k|8k)(?![0-9a-z])",
        ).replace(withoutBrackets, " ")
        return withoutQuality.lowercase().filter { it.isLetterOrDigit() }
    }

    private fun captureScreenshot(name: String) = ScreenshotSupport.capture(name)
}
