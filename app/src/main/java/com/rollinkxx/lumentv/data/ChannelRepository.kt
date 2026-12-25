package com.rollinkxx.lumentv.data

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.rollinkxx.lumentv.data.model.CatalogFile
import java.io.File
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class ChannelRepository(
    private val context: Context,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    private val loadMutex = Mutex()

    @Volatile
    private var cached: ChannelCatalog? = null

    suspend fun catalog(): ChannelCatalog {
        cached?.let { return it }
        return loadMutex.withLock {
            cached ?: withContext(Dispatchers.IO) { load() }.also { cached = it }
        }
    }

    suspend fun channel(id: String): com.rollinkxx.lumentv.data.model.Channel? =
        catalog().channel(id)

    private fun load(): ChannelCatalog {
        val started = SystemClock.elapsedRealtime()
        val cache = cacheFile()
        val firstOpen = !cache.exists()
        if (firstOpen) {
            extractAsset(cache)
            Log.i(
                TAG,
                "catalog extracted first open in ${SystemClock.elapsedRealtime() - started} ms " +
                    "(${cache.length()} bytes)",
            )
        }
        val readStarted = SystemClock.elapsedRealtime()
        val raw = cache.readText()
        val parseStarted = SystemClock.elapsedRealtime()
        val file = json.decodeFromString(CatalogFile.serializer(), raw)
        Log.i(
            TAG,
            "catalog open firstOpen=$firstOpen " +
                "readMs=${parseStarted - readStarted} parseMs=${SystemClock.elapsedRealtime() - parseStarted} " +
                "totalMs=${SystemClock.elapsedRealtime() - started} chars=${raw.length}",
        )
        return ChannelCatalog(
            channels = file.channels,
            categories = file.stats.categories,
            countries = file.stats.countries,
        )
    }

    /** Cache name is version-scoped so an app update never reuses an old catalog. */
    private fun cacheFile(): File {
        val packageInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0).versionCode.toLong()
            }
        }.getOrDefault(0L)
        return File(context.cacheDir, "channels-v$packageInfo.json")
    }

    private fun extractAsset(target: File) {
        val temp = File(target.parentFile, "${target.name}.tmp")
        try {
            context.assets.open(ASSET_NAME).use { input ->
                GZIPInputStream(input).use { archive ->
                    temp.outputStream().use { output -> archive.copyTo(output) }
                }
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    companion object {
        const val ASSET_NAME = "channels.json.gzip"
        private const val TAG = "LumenTV"
    }
}
