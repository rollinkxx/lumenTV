package com.rollinkxx.lumentv

import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rollinkxx.lumentv.data.model.CatalogFile
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.ui.player.PlayerFailure
import com.rollinkxx.lumentv.ui.player.PlayerViewModel
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Plays catalog channels that the health probe marked ok, over the emulator's real
 * network. The per-channel result is written to /sdcard/Download/lumentv/real-stream.json
 * so the CI artifact shows which channels actually played.
 */
@RunWith(AndroidJUnit4::class)
class RealStreamPlaybackTest {

    @Test(timeout = TEST_TIMEOUT_MS)
    fun verifiedChannelsPlayWithRealInternet() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val catalog = readCatalog(context)
        val candidates = catalog.channels
            .filter { it.isVerified && it.streams.firstOrNull()?.url.isNullOrBlank().not() }
            .sortedWith(compareBy({ it.latencyMs ?: Int.MAX_VALUE }, { it.id }))
            .take(MAX_CHANNELS)

        assertTrue("tidak ada channel terverifikasi di katalog", candidates.isNotEmpty())

        val budgetDeadline = SystemClock.elapsedRealtime() + BUDGET_MS
        val results = ArrayList<Result>()
        // Stop as soon as one channel proves itself; every step is bounded so a
        // stalled host can never hold the emulator job open.
        for (channel in candidates) {
            if (SystemClock.elapsedRealtime() >= budgetDeadline) break
            val result = play(channel, context, budgetDeadline)
            results.add(result)
            if (result.deviceVerified) break
        }
        val report = buildReport(context, results)
        writeReport(report)

        val played = results.count { it.ready }
        val deviceVerified = results.count { it.deviceVerified }
        Log.i(TAG, "real-stream summary device=${Build.MODEL} sdk=${Build.VERSION.SDK_INT} " +
            "played=$played/${results.size} deviceVerified=$deviceVerified")
        results.forEach { result ->
            Log.i(
                TAG,
                "real-stream ${result.id} ready=${result.ready} failure=${result.failure} " +
                    "deviceVerified=${result.deviceVerified} elapsedMs=${result.elapsedMs} " +
                    "url=${result.url}",
            )
        }

        assertTrue("tidak ada percobaan pemutaran yang selesai", results.isNotEmpty())
        assertTrue(
            "tidak ada channel yang berhasil diputar di emulator dengan internet nyata",
            played >= 1,
        )
        assertTrue(
            "playback siap tidak meninggalkan penanda lokal di perangkat",
            deviceVerified >= 1,
        )
    }

    private fun readCatalog(context: android.content.Context): CatalogFile {
        val raw = context.assets.open("channels.json.gzip").use { input ->
            GZIPInputStream(input).bufferedReader().use { it.readText() }
        }
        return Json { ignoreUnknownKeys = true }.decodeFromString(CatalogFile.serializer(), raw)
    }

    private fun play(
        channel: Channel,
        context: android.content.Context,
        budgetDeadline: Long,
    ): Result {
        val started = SystemClock.elapsedRealtime()
        val deadline = minOf(started + PLAY_TIMEOUT_MS, budgetDeadline)
        val container = (context.applicationContext as LumenTvApp).container
        var ready = false
        var failure: PlayerFailure? = null
        var deviceVerified = false
        val intent = Intent(context, PlayerActivity::class.java)
            .putExtra(PlayerActivity.EXTRA_CHANNEL_ID, channel.id)
            .putExtra(PlayerActivity.EXTRA_TITLE, channel.name)
        ActivityScenario.launch<PlayerActivity>(intent).use { scenario ->
            // Read the StateFlow directly instead of bouncing every poll through the
            // main thread; a stalled decoder cannot block the test that way.
            var viewModel: PlayerViewModel? = null
            scenario.onActivity { activity -> viewModel = activity.viewModel }
            while (SystemClock.elapsedRealtime() < deadline) {
                val state = viewModel?.state?.value
                ready = state?.isReady == true
                failure = state?.failure
                if (ready || failure != null) break
                Thread.sleep(POLL_INTERVAL_MS)
            }
            if (ready) {
                // The marker is only written after five seconds of error-free playback.
                val markerDeadline = minOf(
                    SystemClock.elapsedRealtime() + MARKER_TIMEOUT_MS,
                    budgetDeadline,
                )
                while (SystemClock.elapsedRealtime() < markerDeadline) {
                    deviceVerified = runBlocking {
                        container.playbackMemory.isDeviceVerified(channel.id)
                    }
                    if (deviceVerified) break
                    Thread.sleep(POLL_INTERVAL_MS)
                }
            }
        }
        return Result(
            id = channel.id,
            name = channel.name,
            source = channel.source,
            url = channel.streams.firstOrNull()?.url,
            quality = channel.primaryStream?.quality,
            latencyMs = channel.latencyMs,
            ready = ready,
            deviceVerified = deviceVerified,
            failure = failure?.let { it::class.simpleName },
            elapsedMs = SystemClock.elapsedRealtime() - started,
        )
    }

    private fun buildReport(context: android.content.Context, results: List<Result>): String {
        val played = results.count { it.ready }
        return buildString {
            append("{\n")
            append("  \"device\": \"").append(escape(Build.MODEL)).append("\",\n")
            append("  \"sdk\": ").append(Build.VERSION.SDK_INT).append(",\n")
            append("  \"played\": ").append(played).append(",\n")
            append("  \"deviceVerified\": ")
                .append(results.count { it.deviceVerified }).append(",\n")
            append("  \"total\": ").append(results.size).append(",\n")
            append("  \"channels\": [\n")
            results.forEachIndexed { index, result ->
                append("    {")
                append("\"id\": \"").append(escape(result.id)).append("\", ")
                append("\"name\": \"").append(escape(result.name)).append("\", ")
                append("\"source\": \"").append(escape(result.source.orEmpty())).append("\", ")
                append("\"url\": \"").append(escape(result.url.orEmpty())).append("\", ")
                append("\"quality\": \"").append(escape(result.quality.orEmpty())).append("\", ")
                append("\"probeLatencyMs\": ").append(result.latencyMs ?: -1).append(", ")
                append("\"ready\": ").append(result.ready).append(", ")
                append("\"deviceVerified\": ").append(result.deviceVerified).append(", ")
                append("\"failure\": ").append(result.failure?.let { "\"$it\"" } ?: "null").append(", ")
                append("\"elapsedMs\": ").append(result.elapsedMs)
                append("}").append(if (index == results.lastIndex) "" else ",")
                append("\n")
            }
            append("  ]\n")
            append("}\n")
        }
    }

    private fun writeReport(report: String) {
        EvidenceStore.writeText("real-stream.json", report)
        // Also log a single line so the report survives even if MediaStore fails.
        Log.i(TAG, "REALSTREAM_JSON ${report.replace("\n", " ")}")
    }

    private fun escape(value: String): String = value.replace("\\", "\\\\").replace("\"", "\\\"")

    private data class Result(
        val id: String,
        val name: String,
        val source: String?,
        val url: String?,
        val quality: String?,
        val latencyMs: Int?,
        val ready: Boolean,
        val deviceVerified: Boolean,
        val failure: String?,
        val elapsedMs: Long,
    )

    private companion object {
        const val TAG = "LumenTVRealStream"
        const val MAX_CHANNELS = 4
        const val TEST_TIMEOUT_MS = 60_000L
        const val BUDGET_MS = 45_000L
        const val PLAY_TIMEOUT_MS = 15_000L
        const val MARKER_TIMEOUT_MS = 7_000L
        const val POLL_INTERVAL_MS = 250L
    }
}
