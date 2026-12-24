package com.rollinkxx.lumentv

import android.graphics.Color
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue

/**
 * Samples the middle of the display and fails when the video area is pure
 * black, which catches an opaque Compose overlay covering the PlayerView.
 */
object VideoVisibility {
    private const val SAMPLES = 5
    private const val BRIGHT_THRESHOLD = 24.0
    private const val RENDER_TIMEOUT_MS = 4_000L
    private const val RETRY_INTERVAL_MS = 200L

    fun assertVideoVisible(label: String) {
        val deadline = SystemClock.elapsedRealtime() + RENDER_TIMEOUT_MS
        while (true) {
            val maxLuminance = sampleMaxLuminance()
            if (maxLuminance > BRIGHT_THRESHOLD) return
            if (SystemClock.elapsedRealtime() >= deadline) {
                assertTrue(
                    "$label: area video hitam pekat " +
                        "(max luminance ${"%.1f".format(maxLuminance)} setelah " +
                        "${RENDER_TIMEOUT_MS}ms)",
                    false,
                )
            }
            Thread.sleep(RETRY_INTERVAL_MS)
        }
    }

    private fun sampleMaxLuminance(): Double {
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val width = bitmap.width
        val height = bitmap.height
        var maxLuminance = 0.0
        for (column in 0 until SAMPLES) {
            for (row in 0 until SAMPLES) {
                val x = (width * (0.40 + 0.20 * column / (SAMPLES - 1))).toInt()
                    .coerceIn(0, width - 1)
                val y = (height * (0.40 + 0.20 * row / (SAMPLES - 1))).toInt()
                    .coerceIn(0, height - 1)
                val pixel = bitmap.getPixel(x, y)
                val luminance = 0.299 * Color.red(pixel) +
                    0.587 * Color.green(pixel) +
                    0.114 * Color.blue(pixel)
                if (luminance > maxLuminance) maxLuminance = luminance
            }
        }
        return maxLuminance
    }
}
