package com.rollinkxx.lumentv

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.ui.browse.BrowseHeader
import com.rollinkxx.lumentv.ui.browse.BrowseRail
import com.rollinkxx.lumentv.ui.theme.LumenAppTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pins the drawer header and rail: no truncated text at the widths the app runs
 * at (330 dp drawer, 360/411 dp phones, 960 dp wide TV) and no rail labels on TV.
 */
@RunWith(AndroidJUnit4::class)
class BrowseHeaderLayoutTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var width by mutableStateOf(330.dp)
    private var title by mutableStateOf("Daftar")
    private var subtitle by mutableStateOf("13,5 rb channel")
    private var subtitleSize by mutableStateOf(10.sp)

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
                    )
                }
            }
        }

        assertHeaderCase(
            widthDp = 330.dp,
            title = "Daftar",
            subtitle = "13,5 rb channel",
            size = 10.sp,
        )
        // Longest country name at the TV drawer width.
        assertHeaderCase(
            widthDp = 330.dp,
            title = "Republik Dominika",
            subtitle = "13,5 rb channel",
            size = 10.sp,
        )
        assertHeaderCase(
            widthDp = 360.dp,
            title = "Umum",
            subtitle = "2833 channel · 2513 terverifikasi",
            size = 9.sp,
        )
        assertHeaderCase(
            widthDp = 411.dp,
            title = "Dokumenter",
            subtitle = "13562 channel · 9421 terverifikasi",
            size = 9.sp,
        )
        assertHeaderCase(
            widthDp = 960.dp,
            title = "Umum",
            subtitle = "13562 channel · 9421 terverifikasi",
            size = 10.sp,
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
                    )
                }
            }
        }
        composeRule.onAllNodesWithTag(TestTags.BROWSE_TITLE).assertCountEquals(1)
        composeRule.onNodeWithTag(TestTags.BROWSE_TITLE).assertTextEquals("Umum")
        composeRule.onNodeWithTag(TestTags.BROWSE_SUBTITLE)
            .assertTextEquals("2833 channel · 2513 terverifikasi")
        assertNoVisualOverflow(TestTags.BROWSE_TITLE)
        assertNoVisualOverflow(TestTags.BROWSE_SUBTITLE)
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

    private fun assertHeaderCase(widthDp: Dp, title: String, subtitle: String, size: androidx.compose.ui.unit.TextUnit) {
        composeRule.runOnUiThread {
            width = widthDp
            this.title = title
            this.subtitle = subtitle
            subtitleSize = size
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TestTags.BROWSE_TITLE).assertTextEquals(title)
        composeRule.onNodeWithTag(TestTags.BROWSE_SUBTITLE).assertTextEquals(subtitle)
        assertNoVisualOverflow(TestTags.BROWSE_TITLE)
        assertNoVisualOverflow(TestTags.BROWSE_SUBTITLE)
    }

    private fun assertNoVisualOverflow(tag: String) {
        val results = mutableListOf<TextLayoutResult>()
        val node = composeRule.onNodeWithTag(tag).fetchSemanticsNode()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        assertTrue("tidak ada hasil layout teks untuk $tag", results.isNotEmpty())
        val layout = results.first()
        assertFalse(
            "teks $tag terpotong: \"${layout.layoutInput.text}\"",
            layout.hasVisualOverflow,
        )
    }

    private companion object {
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
