package com.rollinkxx.lumentv

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rollinkxx.lumentv.core.TestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class PlayerLocalMediaTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test
    fun localHlsPlaysUntilReadyThenCloses() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val targetContext = instrumentation.targetContext
        val cacheDir = targetContext.cacheDir
        for (name in SAMPLE_FILES) {
            instrumentation.context.assets.open(name).use { input ->
                File(cacheDir, name).outputStream().use { output -> input.copyTo(output) }
            }
        }
        val playlist = File(cacheDir, "sample.m3u8")

        val intent = Intent(targetContext, PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_STREAM_URL, Uri.fromFile(playlist).toString())
            putExtra(PlayerActivity.EXTRA_TITLE, "Uji Lokal")
        }

        ActivityScenario.launch<PlayerActivity>(intent).use { scenario ->
            composeRule.waitUntil(timeoutMillis = 60_000) {
                composeRule.onAllNodesWithTag(TestTags.PLAYER_READY, useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.PLAYER_SURFACE).assertExists()
            captureScreenshot("03-player")

            scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
            }
            composeRule.waitUntil(timeoutMillis = 15_000) {
                composeRule.onAllNodesWithTag(TestTags.PLAYER_READY, useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isEmpty()
            }
        }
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

    private companion object {
        val SAMPLE_FILES = listOf("sample.m3u8", "sample0.ts", "sample1.ts")
    }
}
