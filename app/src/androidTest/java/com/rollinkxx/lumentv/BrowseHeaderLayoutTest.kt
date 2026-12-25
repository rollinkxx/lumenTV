package com.rollinkxx.lumentv

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.ui.browse.BrowseHeader
import com.rollinkxx.lumentv.ui.browse.BrowseMetrics
import com.rollinkxx.lumentv.ui.browse.BrowseRail
import com.rollinkxx.lumentv.ui.theme.LumenAppTheme
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pins the 2.1.0 drawer header: 96 dp tall with a 56 dp country pill and a 56 dp
 * power button, text that fits the real layout pass (onTextLayout, not the
 * semantics snapshot), and the six icon-only rail buttons.
 */
@RunWith(AndroidJUnit4::class)
class BrowseHeaderLayoutTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var width by mutableStateOf(360.dp)
    private var countryLabel by mutableStateOf("Indonesia")
    private var withBack by mutableStateOf(true)

    private val countryLayout = AtomicReference<TextLayoutResult?>(null)

    @Test(timeout = 120_000)
    fun headerKeepsPillAndPowerSizedAtSupportedWidths() {
        composeRule.setContent {
            LumenAppTheme(isTv = true) {
                Box(modifier = Modifier.width(width).testTag(HOST)) {
                    BrowseHeader(
                        countryLabel = countryLabel,
                        onCountry = {},
                        onPower = {},
                        onBack = if (withBack) ({}) else null,
                        onCountryLayout = { countryLayout.set(it) },
                    )
                }
            }
        }

        composeRule.runOnUiThread { withBack = true }
        assertHeaderFits(360.dp, "Indonesia")
        assertHeaderFits(411.dp, "Indonesia")
        assertHeaderFits(960.dp, "Indonesia")
        composeRule.runOnUiThread { withBack = false }
        assertHeaderFits(360.dp, "Indonesia")
    }

    @Test(timeout = 120_000)
    fun aDeliberatelyLongCountryLabelIsReportedAsOverflowing() {
        composeRule.setContent {
            LumenAppTheme(isTv = true) {
                Box(modifier = Modifier.width(360.dp).testTag(HOST)) {
                    BrowseHeader(
                        countryLabel = LONG_LABEL,
                        onCountry = {},
                        onPower = {},
                        onCountryLayout = { countryLayout.set(it) },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val layout = countryLayout.get()
        assertNotNull("tidak ada hasil onTextLayout untuk pil negara", layout)
        assertTrue(
            "deteksi overflow tidak menandai label 200 karakter",
            layout!!.hasVisualOverflow,
        )
    }

    @Test(timeout = 60_000)
    fun railShowsSixIconButtonsWithoutLabels() {
        composeRule.setContent {
            LumenAppTheme(isTv = true) {
                BrowseRail(
                    onSearch = {},
                    onReload = {},
                    onCategories = {},
                    onFavorites = {},
                    onSettings = {},
                    onInfo = {},
                )
            }
        }
        composeRule.onAllNodesWithTag(TestTags.BROWSE_RAIL_ITEM)
            .assertCountEquals(RAIL_ITEMS.size)
        // Icon-only rail: no label text is rendered next to the buttons.
        composeRule.onAllNodesWithText("Cari").assertCountEquals(0)
        RAIL_ITEMS.forEach { description ->
            composeRule.onNodeWithContentDescription(description).assertExists()
        }
        val first = composeRule.onAllNodesWithTag(TestTags.BROWSE_RAIL_ITEM)[0]
            .getUnclippedBoundsInRoot()
        assertEquals(38f, first.width.value, 1f)
        assertEquals(38f, first.height.value, 1f)
    }

    private fun assertHeaderFits(widthDp: Dp, label: String) {
        composeRule.runOnUiThread {
            width = widthDp
            countryLabel = label
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TestTags.BROWSE_HEADER).assertExists()
        val host = composeRule.onNodeWithTag(HOST).getUnclippedBoundsInRoot()
        assertEquals(
            "tinggi header bukan ${BrowseMetrics.HeaderHeight}",
            BrowseMetrics.HeaderHeight.value,
            host.height.value,
            1.5f,
        )
        val pill = composeRule.onNodeWithTag(TestTags.COUNTRY_PILL).getUnclippedBoundsInRoot()
        assertEquals(56f, pill.height.value, 1.5f)
        val power = composeRule.onNodeWithTag(TestTags.POWER_BUTTON).getUnclippedBoundsInRoot()
        assertEquals(56f, power.height.value, 1.5f)
        assertEquals(56f, power.width.value, 1.5f)
        assertTrue(
            "tombol daya keluar layar: ${power.right.value} > ${widthDp.value}",
            power.right.value <= widthDp.value + 0.5f,
        )
        assertTrue(
            "pil negara menabrak tombol daya: ${pill.right.value} > ${power.left.value}",
            pill.right.value <= power.left.value + 0.5f,
        )
        val layout = countryLayout.get()
        assertNotNull("tidak ada hasil onTextLayout untuk pil negara", layout)
        assertFalse(
            describe(layout!!),
            layout.hasVisualOverflow,
        )
    }

    private fun describe(layout: TextLayoutResult): String = buildString {
        append("teks pil negara terpotong: \"${layout.layoutInput.text.text}\"")
        append(" size=${layout.size}")
        append(" constraints=${layout.layoutInput.constraints}")
    }

    private companion object {
        const val HOST = "header_host"
        val LONG_LABEL = "Republik Yang Sangat Panjang Sekali ".repeat(5)

        val RAIL_ITEMS = listOf(
            "Cari",
            "Muat ulang",
            "Kategori",
            "Favorit",
            "Pengaturan",
            "Info",
        )
    }
}
