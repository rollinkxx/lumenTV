package com.rollinkxx.lumentv

import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.model.StreamSource
import com.rollinkxx.lumentv.ui.components.ChannelRow
import com.rollinkxx.lumentv.ui.theme.LumenAppTheme
import com.rollinkxx.lumentv.ui.theme.LumenColors
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Proves the channel row geometry and the selected-row colours by reading the
 * rendered pixels, so a palette change cannot pass unnoticed.
 */
@RunWith(AndroidJUnit4::class)
class ChannelRowStyleTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test(timeout = 60_000)
    fun selectedRowIsFilledWithSelectionBlueAndKeepsTheBrightBorder() {
        composeRule.setContent {
            LumenAppTheme(isTv = false) {
                Column(Modifier.width(360.dp).background(LumenColors.Background)) {
                    ChannelRow(
                        channel = CHANNEL,
                        isTv = false,
                        isFavorite = false,
                        selected = true,
                        onClick = {},
                        modifier = Modifier.testTag(SELECTED_ROW_TAG),
                    )
                    Spacer(Modifier.height(8.dp))
                    ChannelRow(
                        channel = CHANNEL,
                        isTv = false,
                        isFavorite = false,
                        onClick = {},
                        modifier = Modifier.testTag(PLAIN_ROW_TAG),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val bounds = composeRule.onNodeWithTag(SELECTED_ROW_TAG).getUnclippedBoundsInRoot()
        assertEquals("tinggi baris channel", 88f, bounds.height.value, 1.5f)

        val selected = composeRule.onNodeWithTag(SELECTED_ROW_TAG).captureToImage().asAndroidBitmap()
        val plain = composeRule.onNodeWithTag(PLAIN_ROW_TAG).captureToImage().asAndroidBitmap()

        val selectedShare = colourShare(selected, SELECTION_BLUE)
        assertTrue(
            "baris terpilih tidak memakai #1D4ED8 (share ${"%.3f".format(selectedShare)})",
            selectedShare > 0.4f,
        )
        assertTrue(
            "garis tepi #3B82F6 tidak ditemukan pada baris terpilih",
            contains(selected, SELECTION_BORDER),
        )
        assertFalse(
            "baris tidak terpilih ikut memakai #1D4ED8",
            contains(plain, SELECTION_BLUE),
        )
        assertTrue(
            "baris tidak terpilih tidak memakai latar #122131",
            colourShare(plain, ROW_BACKGROUND) > 0.4f,
        )
    }

    @Test(timeout = 60_000)
    fun rowShowsServerCountAndMetadata() {
        composeRule.setContent {
            LumenAppTheme(isTv = false) {
                ChannelRow(
                    channel = CHANNEL,
                    isTv = false,
                    isFavorite = false,
                    onClick = {},
                    modifier = Modifier.width(360.dp).testTag(PLAIN_ROW_TAG),
                )
            }
        }
        composeRule.onNodeWithText("Trans 7").assertExists()
        composeRule.onNodeWithText("3 server").assertExists()
    }

    private fun colourShare(bitmap: Bitmap, expected: Int, step: Int = 3): Float {
        var matches = 0
        var total = 0
        for (x in 0 until bitmap.width step step) {
            for (y in 0 until bitmap.height step step) {
                total++
                if (close(bitmap.getPixel(x, y), expected)) matches++
            }
        }
        return if (total == 0) 0f else matches.toFloat() / total
    }

    private fun contains(bitmap: Bitmap, expected: Int): Boolean {
        for (x in 0 until bitmap.width) {
            for (y in 0 until bitmap.height) {
                if (close(bitmap.getPixel(x, y), expected)) return true
            }
        }
        return false
    }

    private fun close(pixel: Int, expected: Int, tolerance: Int = 8): Boolean =
        abs(Color.red(pixel) - Color.red(expected)) <= tolerance &&
            abs(Color.green(pixel) - Color.green(expected)) <= tolerance &&
            abs(Color.blue(pixel) - Color.blue(expected)) <= tolerance

    private companion object {
        const val SELECTED_ROW_TAG = "row_selected"
        const val PLAIN_ROW_TAG = "row_plain"
        val SELECTION_BLUE = 0xFF1D4ED8.toInt()
        val SELECTION_BORDER = 0xFF3B82F6.toInt()
        val ROW_BACKGROUND = 0xFF122131.toInt()

        val CHANNEL = Channel(
            id = "test:trans7",
            name = "Trans 7",
            country = "ID",
            countryName = "Indonesia",
            categories = listOf("general"),
            streams = listOf(
                StreamSource(url = "https://example.test/trans7-1.m3u8", quality = "720p"),
                StreamSource(url = "https://example.test/trans7-2.m3u8"),
                StreamSource(url = "https://example.test/trans7-3.m3u8"),
            ),
        )
    }
}
