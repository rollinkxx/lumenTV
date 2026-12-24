package com.rollinkxx.lumentv

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class PlayerLocalMediaTest {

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
            waitForReady(scenario)
            captureScreenshot("03-player")

            scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
            }
            waitForFinish(scenario)
        }
    }

    private fun waitForReady(scenario: ActivityScenario<PlayerActivity>) {
        val deadline = SystemClock.elapsedRealtime() + READY_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            if (scenario.state == Lifecycle.State.DESTROYED) {
                throw AssertionError("PlayerActivity selesai sebelum media siap")
            }
            var ready = false
            var failure: Any? = null
            scenario.onActivity { activity ->
                val state = activity.viewModel.state.value
                ready = state.isReady
                failure = state.failure
            }
            if (ready) return
            if (failure != null) {
                throw AssertionError("Player gagal memutar media lokal: $failure")
            }
            Thread.sleep(POLL_INTERVAL_MS)
        }
        throw AssertionError("Player tidak mencapai state siap dalam $READY_TIMEOUT_MS ms")
    }

    private fun waitForFinish(scenario: ActivityScenario<PlayerActivity>) {
        val deadline = SystemClock.elapsedRealtime() + FINISH_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            if (scenario.state == Lifecycle.State.DESTROYED) return
            Thread.sleep(POLL_INTERVAL_MS)
        }
        throw AssertionError("PlayerActivity tidak selesai setelah tombol kembali")
    }

    private fun captureScreenshot(name: String) {
        runCatching {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val bitmap: Bitmap = instrumentation.uiAutomation.takeScreenshot()
            val directory = File(
                instrumentation.targetContext.getExternalFilesDir(null),
                "screenshots",
            )
            directory.mkdirs()
            FileOutputStream(File(directory, "$name.png")).use { output ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 90, output)
            }
        }
    }

    private companion object {
        val SAMPLE_FILES = listOf("sample.m3u8", "sample0.ts", "sample1.ts")
        const val READY_TIMEOUT_MS = 60_000L
        const val FINISH_TIMEOUT_MS = 15_000L
        const val POLL_INTERVAL_MS = 200L
    }
}
