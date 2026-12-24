package com.rollinkxx.lumentv.data

import android.content.Context
import com.rollinkxx.lumentv.data.model.CatalogFile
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
        val raw = context.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
        val file = json.decodeFromString(CatalogFile.serializer(), raw)
        return ChannelCatalog(
            channels = file.channels,
            categories = file.stats.categories,
            countries = file.stats.countries,
        )
    }

    companion object {
        const val ASSET_NAME = "channels.json"
    }
}
