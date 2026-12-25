package com.rollinkxx.lumentv

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.ui.browse.BrowseHeader
import com.rollinkxx.lumentv.ui.browse.BrowseRail
import com.rollinkxx.lumentv.ui.theme.LumenAppTheme
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pins the drawer header and rail: the real layout pass (onTextLayout, not the
 * semantics snapshot) must not report visual overflow at the widths the app runs
 * at (330 dp drawer, 360/411 dp phones, 960 dp wide TV), and the TV rail keeps
 * icons without labels. A deliberately long title proves the detection works.
 */
@RunWith(AndroidJUnit4::class)
class BrowseHeaderLayoutTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var width by mutableStateOf(330.dp)
    private var title by mutableStateOf("Daftar")
    private var subtitle by mutableStateOf("13,5 rb channel")
    private var subtitleSize by mutableStateOf(10.sp)

    private val titleLayout = AtomicReference<TextLayoutResult?>(null)
    private val subtitleLayout = AtomicReference<TextLayoutResult?>(null)

    @Test(timeout = 120_000)
    fun headerTextNeverOverflowsAtSupportedWidths() {
        composeRule.setContent {
            LumenAppTheme(isTv = true) {
                Box(modifier = Modifier.width(width)) {
                    BrowseHeader(
                        title = title,
                        subtitle = subtitle,
                        subtitleSize = subtitleSize,
                        onSearch = {},
                        onCategories = {},
                        onFavorites = {},
                        onSettings = {},
                        onPower = {},
                        onBack = {},
                        onTitleLayout = { titleLayout.set(it) },
                        onSubtitleLayout = { subtitleLayout.set(it) },
                    )
                }
            }
        }

        assertHeaderFits(330.dp, "Daftar", "13,5 rb channel", 10.sp)
        // Longest country name at the TV drawer width.
        assertHeaderFits(330.dp, "Republik Dominika", "13,5 rb channel", 10.sp)
        assertHeaderFits(360.dp, "Umum", "2833 channel · 2513 terverifikasi", 9.sp)
        assertHeaderFits(411.dp, "Dokumenter", "13562 channel · 9421 terverifikasi", 9.sp)
        assertHeaderFits(960.dp, "Umum", "13562 channel · 9421 terverifikasi", 10.sp)
    }

    @Test(timeout = 120_000)
    fun aDeliberatelyLongTitleIsReportedAsOverflowing() {
        composeRule.setContent {
            LumenAppTheme(isTv = true) {
                Box(modifier = Modifier.width(330.dp)) {
                    BrowseHeader(
                        title = LONG_TITLE,
                        subtitle = "13,5 rb channel",
                        onSearch = {},
                        onCategories = {},
                        onFavorites = {},
                        onSettings = {},
                        onPower = {},
                        onBack = {},
                        onTitleLayout = { titleLayout.set(it) },
                        onSubtitleLayout = { subtitleLayout.set(it) },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val layout = titleLayout.get()
        assertNotNull("tidak ada hasil onTextLayout untuk judul", layout)
        assertTrue(
            "deteksi overflow tidak menandai judul 200 karakter",
            layout!!.hasVisualOverflow,
        )
    }

    @Test(timeout = 60_000)
    fun titleIsRenderedExactlyOnceWithoutDuplicatedLetters() {
        composeRule.setContent {
            LumenAppTheme(isTv = true) {
                Box(modifier = Modifier.width(330.dp)) {
                    BrowseHeader(
                        title = "Umum",
                        subtitle = "2833 channel · 2513 terverifikasi",
                        onSearch = {},
                        onCategories = {},
                        onFavorites = {},
                        onSettings = {},
                        onPower = {},
                        onBack = {},
                        onTitleLayout = { titleLayout.set(it) },
                        onSubtitleLayout = { subtitleLayout.set(it) },
                    )
                }
            }
        }
        composeRule.onAllNodesWithTag(TestTags.BROWSE_TITLE).assertCountEquals(1)
        composeRule.onNodeWithTag(TestTags.BROWSE_TITLE).assertTextEquals("Umum")
        composeRule.onNodeWithTag(TestTags.BROWSE_SUBTITLE)
            .assertTextEquals("2833 channel · 2513 terverifikasi")
        composeRule.waitForIdle()
        assertTitleAndSubtitleFit()
    }

    @Test(timeout = 60_000)
    fun televisionRailShowsIconsOnlyWithContentDescriptions() {
        composeRule.setContent {
            LumenAppTheme(isTv = true) {
                BrowseRail(
                    onSearch = {},
                    onReload = {},
                    onCategories = {},
                    onFavorites = {},
                    onSettings = {},
                    onInfo = {},
                    onExit = {},
                )
            }
        }
        composeRule.onAllNodesWithTag(TestTags.BROWSE_RAIL_ITEM).assertCountEquals(RAIL_ITEMS.size)
        composeRule.onAllNodesWithTag(TestTags.BROWSE_RAIL_LABEL).assertCountEquals(0)
        RAIL_ITEMS.forEach { description ->
            composeRule.onNodeWithContentDescription(description).assertExists()
        }
    }

    private fun assertHeaderFits(widthDp: Dp, text: String, sub: String, size: TextUnit) {
        composeRule.runOnUiThread {
            width = widthDp
            title = text
            subtitle = sub
            subtitleSize = size
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TestTags.BROWSE_TITLE).assertTextEquals(text)
        composeRule.onNodeWithTag(TestTags.BROWSE_SUBTITLE).assertTextEquals(sub)
        assertTitleAndSubtitleFit()
    }

    private fun assertTitleAndSubtitleFit() {
        val titleResult = titleLayout.get()
        assertNotNull("tidak ada hasil onTextLayout untuk judul", titleResult)
        assertFalse(describe(TestTags.BROWSE_TITLE, titleResult!!), titleResult.hasVisualOverflow)
        val subtitleResult = subtitleLayout.get()
        assertNotNull("tidak ada hasil onTextLayout untuk subjudul", subtitleResult)
        assertFalse(
            describe(TestTags.BROWSE_SUBTITLE, subtitleResult!!),
            subtitleResult.hasVisualOverflow,
        )
    }

    private fun describe(tag: String, layout: TextLayoutResult): String = buildString {
        append("teks $tag terpotong: \"${layout.layoutInput.text.text}\"")
        append(" size=${layout.size}")
        append(" constraints=${layout.layoutInput.constraints}")
        append(" maxLines=${layout.layoutInput.maxLines}")
    }

    private companion object {
        val LONG_TITLE = "Judul channel yang sengaja dibuat sangat panjang ".repeat(5)

        val RAIL_ITEMS = listOf(
            "Cari",
            "Muat ulang",
            "Kategori",
            "Favorit",
            "Pengaturan",
            "Info",
            "Keluar",
        )
    }
}
