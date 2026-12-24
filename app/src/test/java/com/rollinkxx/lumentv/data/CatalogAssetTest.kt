package com.rollinkxx.lumentv.data

import com.rollinkxx.lumentv.data.model.CatalogFile
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogAssetTest {

    private val catalog: CatalogFile by lazy {
        val stream = javaClass.classLoader?.getResourceAsStream("channels.json")
            ?: error("channels.json tidak ditemukan di classpath test")
        stream.use {
            Json { ignoreUnknownKeys = true }
                .decodeFromString(CatalogFile.serializer(), it.readBytes().decodeToString())
        }
    }

    @Test
    fun channelCountMatchesSummary() {
        assertTrue("katalog terlalu kecil: ${catalog.channels.size}", catalog.channels.size >= 5_000)
        assertEquals(catalog.stats.channelCount, catalog.channels.size)
        assertTrue(catalog.stats.streamCount >= catalog.channels.size)
    }

    @Test
    fun everyChannelHasPlayableStreams() {
        for (channel in catalog.channels) {
            assertTrue("${channel.id} tanpa stream", channel.streams.isNotEmpty())
            assertTrue("${channel.id} stream > 3", channel.streams.size <= 3)
            for (stream in channel.streams) {
                assertTrue("${channel.id} url invalid: ${stream.url}", isSupportedUrl(stream.url))
                assertFalse("${channel.id} quality kosong", stream.quality == "")
                assertFalse("${channel.id} label kosong", stream.label == "")
            }
        }
    }

    @Test
    fun categoryAndCountrySummariesCoverTheCatalog() {
        val categoryIds = catalog.stats.categories.map { it.id }.toSet()
        assertEquals(
            "id kategori duplikat",
            catalog.stats.categories.size,
            categoryIds.size,
        )
        for (channel in catalog.channels) {
            assertTrue("${channel.id} tanpa kategori", channel.categories.isNotEmpty())
            for (category in channel.categories) {
                assertTrue("kategori $category tidak ada di ringkasan", category in categoryIds)
            }
        }

        val countryCodes = catalog.stats.countries.map { it.code }.toSet()
        for (channel in catalog.channels) {
            val country = channel.country ?: continue
            assertTrue("negara $country tidak ada di ringkasan", country in countryCodes)
        }
        assertTrue("ringkasan negara kosong", catalog.stats.countries.size > 100)
    }

    @Test
    fun channelsAreSortedStably() {
        val sorted = catalog.channels.sortedWith(
            compareBy({ it.name.lowercase() }, { it.id }),
        )
        assertEquals(
            "urutan katalog tidak stabil",
            sorted.take(200).map { it.id },
            catalog.channels.take(200).map { it.id },
        )
    }

    @Test
    fun channelIdsAreUnique() {
        val ids = catalog.channels.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    private fun isSupportedUrl(url: String): Boolean {
        if (!url.startsWith("https://") && !url.startsWith("http://")) return false
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        if (path.endsWith(".m3u8") || path.endsWith(".mpd") || path.endsWith(".ts")) return true
        // URL path parameters such as master.m3u8;session=... are still HLS.
        val fileName = path.substringAfterLast('/').substringBefore(';')
        return fileName.endsWith(".m3u8") ||
            fileName.endsWith(".mpd") ||
            fileName.endsWith(".ts")
    }
}
