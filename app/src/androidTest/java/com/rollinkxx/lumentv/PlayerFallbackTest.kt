package com.rollinkxx.lumentv

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rollinkxx.lumentv.core.TestTags
import java.io.File
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerFallbackTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test(timeout = 180_000)
    fun fallbackTriesNextStreamShowsIndicatorAndRemembersTheGoodOne() {
        copySamples()
        val playlist = Uri.fromFile(File(cacheDir(), "sample.m3u8")).toString()
        val server = slowServer()
        val title = "Fallback ${System.nanoTime()}"
        val urls = arrayListOf(
            "http://127.0.0.1:${server.localPort}/slow-1.m3u8",
            "http://127.0.0.1:${server.localPort}/slow-2.m3u8",
            playlist,
        )
        try {
            ActivityScenario.launch<PlayerActivity>(playerIntent(urls, title)).use { scenario ->
                composeRule.waitUntil(timeoutMillis = 25_000) {
                    composeRule.onAllNodesWithTag(TestTags.PLAYER_TRYING_STREAM)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                Thread.sleep(500)
                captureScreenshot("16-player-fallback")
                waitForReady(scenario, READY_TIMEOUT_MS)
                val memory = (InstrumentationRegistry.getInstrumentation().targetContext
                    .applicationContext as LumenTvApp).container.playbackMemory
                val stored = awaitStoredStream(memory, "direct:$title", playlist)
                assertTrue("stream terakhir yang berhasil tidak diingat", stored == playlist)
            }

            val started = SystemClock.elapsedRealtime()
            ActivityScenario.launch<PlayerActivity>(playerIntent(urls, title)).use { scenario ->
                waitForReady(scenario, LAST_GOOD_TIMEOUT_MS)
            }
            val elapsed = SystemClock.elapsedRealtime() - started
            assertTrue(
                "stream terakhir yang berhasil tidak dipakai lebih dulu (${elapsed}ms)",
                elapsed < LAST_GOOD_TIMEOUT_MS,
            )
        } finally {
            runCatching { server.close() }
        }
    }

    @Test(timeout = 180_000)
    fun allStreamsFailedShowsFriendlyMessageAndRetry() {
        val title = "Gagal ${System.nanoTime()}"
        val urls = arrayListOf(
            "http://127.0.0.1:9/missing-1.m3u8",
            "http://127.0.0.1:9/missing-2.m3u8",
        )
        ActivityScenario.launch<PlayerActivity>(playerIntent(urls, title)).use { scenario ->
            composeRule.waitUntil(timeoutMillis = 40_000) {
                composeRule.onAllNodesWithTag(TestTags.PLAYER_ERROR)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.PLAYER_RETRY).assertExists()
            composeRule.onNodeWithText(
                appContext().getString(R.string.player_all_streams_failed),
            ).assertExists()
            Thread.sleep(500)
            captureScreenshot("17-player-all-failed")
            assertTrue(scenario.state != Lifecycle.State.DESTROYED)
        }
    }

    private fun playerIntent(urls: ArrayList<String>, title: String): Intent =
        Intent(appContext(), PlayerActivity::class.java).apply {
            putStringArrayListExtra(PlayerActivity.EXTRA_STREAM_URLS, urls)
            putExtra(PlayerActivity.EXTRA_TITLE, title)
        }

    private fun awaitStoredStream(
        memory: com.rollinkxx.lumentv.data.PlaybackMemory,
        key: String,
        expected: String,
    ): String? {
        val deadline = SystemClock.elapsedRealtime() + 5_000
        var stored: String? = null
        while (SystemClock.elapsedRealtime() < deadline) {
            stored = runBlocking { memory.lastStream(key) }
            if (stored == expected) return stored
            Thread.sleep(100)
        }
        return stored
    }

    private fun waitForReady(scenario: ActivityScenario<PlayerActivity>, timeoutMs: Long) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (scenario.state == Lifecycle.State.DESTROYED) {
                throw AssertionError("PlayerActivity selesai sebelum media siap")
            }
            var ready = false
            scenario.onActivity { activity ->
                ready = activity.viewModel.state.value.isReady
            }
            if (ready) return
            Thread.sleep(150)
        }
        throw AssertionError("Player tidak siap dalam $timeoutMs ms")
    }

    private fun slowServer(): ServerSocket {
        val server = ServerSocket(0)
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) {
                    runCatching { Thread.sleep(20_000) }
                    runCatching { socket.close() }
                }
            }
        }
        return server
    }

    private fun copySamples() {
        val cache = cacheDir()
        for (name in SAMPLE_FILES) {
            InstrumentationRegistry.getInstrumentation().context.assets.open(name).use { input ->
                File(cache, name).outputStream().use { output -> input.copyTo(output) }
            }
        }
    }

    private fun cacheDir(): File =
        InstrumentationRegistry.getInstrumentation().targetContext.cacheDir

    private fun appContext() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun captureScreenshot(name: String) = ScreenshotSupport.capture(name)

    private companion object {
        val SAMPLE_FILES = listOf("sample.m3u8", "sample0.ts", "sample1.ts")
        const val READY_TIMEOUT_MS = 60_000L
        const val LAST_GOOD_TIMEOUT_MS = 12_000L
    }
}
