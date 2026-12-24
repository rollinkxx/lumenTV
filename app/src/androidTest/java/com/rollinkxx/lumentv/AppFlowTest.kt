package com.rollinkxx.lumentv

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rollinkxx.lumentv.core.TestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class AppFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeCategoriesOpenChannelListAndBackToHome() {
        composeRule.waitUntil(timeoutMillis = 90_000) {
            composeRule.onAllNodesWithTag(TestTags.HOME_GRID).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(timeoutMillis = 30_000) {
            composeRule.onAllNodesWithTag(TestTags.CATEGORY_TILE).fetchSemanticsNodes().isNotEmpty()
        }
        captureScreenshot("01-home")

        composeRule.onAllNodesWithTag(TestTags.CATEGORY_TILE)[0].performClick()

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

    private fun captureScreenshot(name: String) {
        runCatching {
            val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val directory = File(context.getExternalFilesDir(null), "screenshots")
            directory.mkdirs()
            FileOutputStream(File(directory, "$name.png")).use { output ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 90, output)
            }
        }
    }
}
