package com.rollinkxx.lumentv

import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rollinkxx.lumentv.data.model.CatalogFile
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.ui.player.PlayerFailure
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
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

    @Test(timeout = 600_000)
    fun verifiedChannelsPlayWithRealInternet() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val catalog = readCatalog(context)
        val candidates = catalog.channels
            .filter { it.isVerified && it.streams.firstOrNull()?.url.isNullOrBlank().not() }
            .sortedWith(compareBy({ it.latencyMs ?: Int.MAX_VALUE }, { it.id }))
            .take(MAX_CHANNELS)

        assertTrue("tidak ada channel terverifikasi di katalog", candidates.isNotEmpty())

        val results = candidates.map { channel -> play(channel, context) }
        val report = buildReport(context, results)
        writeReport(instrumentation, report)

        val played = results.count { it.ready }
        Log.i(TAG, "real-stream summary device=${Build.MODEL} sdk=${Build.VERSION.SDK_INT} " +
            "played=$played/${results.size}")
        results.forEach { result ->
            Log.i(
                TAG,
                "real-stream ${result.id} ready=${result.ready} failure=${result.failure} " +
                    "elapsedMs=${result.elapsedMs} url=${result.url}",
            )
        }

        assertEquals("jumlah hasil tidak sesuai kandidat", candidates.size, results.size)
        assertTrue(
            "tidak ada channel yang berhasil diputar di emulator dengan internet nyata",
            played >= 1,
        )
    }

    private fun readCatalog(context: android.content.Context): CatalogFile {
        val raw = context.assets.open("channels.json").bufferedReader().use { it.readText() }
        return Json { ignoreUnknownKeys = true }.decodeFromString(CatalogFile.serializer(), raw)
    }

    private fun play(channel: Channel, context: android.content.Context): Result {
        val started = SystemClock.elapsedRealtime()
        var ready = false
        var failure: PlayerFailure? = null
        val intent = Intent(context, PlayerActivity::class.java)
            .putExtra(PlayerActivity.EXTRA_CHANNEL_ID, channel.id)
            .putExtra(PlayerActivity.EXTRA_TITLE, channel.name)
        ActivityScenario.launch<PlayerActivity>(intent).use { scenario ->
            val deadline = started + PLAY_TIMEOUT_MS
            while (SystemClock.elapsedRealtime() < deadline) {
                scenario.onActivity { activity ->
                    val state = activity.viewModel.state.value
                    ready = state.isReady
                    failure = state.failure
                }
                if (ready || failure != null) break
                Thread.sleep(POLL_INTERVAL_MS)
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
                append("\"failure\": ").append(result.failure?.let { "\"$it\"" } ?: "null").append(", ")
                append("\"elapsedMs\": ").append(result.elapsedMs)
                append("}").append(if (index == results.lastIndex) "" else ",")
                append("\n")
            }
            append("  ]\n")
            append("}\n")
        }
    }

    private fun writeReport(instrumentation: android.app.Instrumentation, report: String) {
        val context = instrumentation.targetContext
        runCatching {
            val directory = File(context.getExternalFilesDir(null), "evidence")
            directory.mkdirs()
            File(directory, "real-stream.json").writeText(report)
        }
        runCatching {
            val encoded = Base64.encodeToString(report.toByteArray(), Base64.NO_WRAP)
            val command = "sh -c 'mkdir -p $SHARED_DIR && echo $encoded | base64 -d > $SHARED_DIR/real-stream.json'"
            instrumentation.uiAutomation.executeShellCommand(command).close()
        }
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
        val failure: String?,
        val elapsedMs: Long,
    )

    private companion object {
        const val TAG = "LumenTVRealStream"
        const val MAX_CHANNELS = 8
        const val PLAY_TIMEOUT_MS = 35_000L
        const val POLL_INTERVAL_MS = 250L
        const val SHARED_DIR = "/sdcard/Download/lumentv"
    }
}
