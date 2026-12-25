package com.rollinkxx.lumentv

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.data.model.CatalogFile
import com.rollinkxx.lumentv.ui.components.ChannelRow
import com.rollinkxx.lumentv.ui.theme.LumenAppTheme
import com.rollinkxx.lumentv.ui.theme.LumenColors
import java.util.zip.GZIPInputStream
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Proves the shipped catalog is curated: no repeated name inside one country,
 * no channel without an ok or geo stream, and the rows show the merged server
 * count plus the Indonesian network label for geo channels.
 */
@RunWith(AndroidJUnit4::class)
class ChannelCurationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test(timeout = 60_000)
    fun shippedCatalogHasNoDuplicateNames() {
        val catalog = readCatalog()
        val duplicates = catalog.channels
            .groupBy { nameKey(it.name) to (it.country ?: "") }
            .filterValues { members -> members.size > 1 }
        assertTrue(
            "daftar masih memuat nama ganda: " +
                duplicates.mapValues { (_, members) -> members.map { it.id } },
            duplicates.isEmpty(),
        )
        assertTrue("katalog terlalu kecil: ${catalog.channels.size}", catalog.channels.size > 5_000)
    }

    @Test(timeout = 60_000)
    fun shippedCatalogOnlyKeepsOkOrGeoChannels() {
        val catalog = readCatalog()
        val broken = catalog.channels.filterNot { it.isVisible }
        assertTrue("channel tanpa stream ok/geo: ${broken.map { it.id }.take(5)}", broken.isEmpty())
        assertTrue("katalog kehilangan channel geo", catalog.channels.any { it.isGeo })
    }

    @Test(timeout = 90_000)
    fun rowsShowTheMergedServerCountAndTheGeoLabel() {
        val catalog = readCatalog()
        val geo = catalog.channels.first {
            it.isGeo && it.country == "ID" && it.streams.isNotEmpty()
        }
        val geoKey = nameKey(geo.name)
        val multiFeed = catalog.channels.first {
            it.isVerified &&
                it.streams.size > 1 &&
                it.streams.size != geo.streams.size &&
                nameKey(it.name) != geoKey
        }
        composeRule.setContent {
            LumenAppTheme(isTv = false) {
                Column(
                    Modifier
                        .width(360.dp)
                        .background(LumenColors.Background),
                ) {
                    ChannelRow(
                        channel = multiFeed,
                        isTv = false,
                        isFavorite = false,
                        onClick = {},
                        modifier = Modifier.testTag(MULTI_FEED_ROW),
                    )
                    ChannelRow(
                        channel = geo,
                        isTv = false,
                        isFavorite = false,
                        onClick = {},
                        modifier = Modifier.testTag(GEO_ROW),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val multiFeedServers = "${multiFeed.streams.size} server"
        val geoServers = "${geo.streams.size} server"
        composeRule.onAllNodesWithText(multiFeedServers).assertCountEquals(1)
        composeRule.onAllNodesWithText(geoServers).assertCountEquals(1)
        composeRule.onAllNodesWithText(multiFeed.name).assertCountEquals(1)

        composeRule.onNodeWithTag(TestTags.GEO_BADGE, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Perlu jaringan Indonesia").assertExists()
        composeRule.onAllNodesWithText(geo.name).assertCountEquals(1)
        composeRule.onNodeWithTag(GEO_ROW).assertExists()

        captureScreenshot("30-curated-rows-server-and-geo")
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

    private companion object {
        const val MULTI_FEED_ROW = "curation_multi_feed_row"
        const val GEO_ROW = "curation_geo_row"
    }
}
