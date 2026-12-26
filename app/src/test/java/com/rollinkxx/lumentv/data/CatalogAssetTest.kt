package com.rollinkxx.lumentv.data

import com.rollinkxx.lumentv.data.model.CatalogFile
import java.util.zip.GZIPInputStream
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogAssetTest {

    private val catalog: CatalogFile by lazy {
        val stream = javaClass.classLoader?.getResourceAsStream("channels.json.gzip")
            ?: error("channels.json.gzip tidak ditemukan di classpath test")
        stream.use {
            val raw = GZIPInputStream(it).bufferedReader().use { reader -> reader.readText() }
            Json { ignoreUnknownKeys = true }
                .decodeFromString(CatalogFile.serializer(), raw)
        }
    }

    @Test
    fun channelCountMatchesSummary() {
        // 2.3.0 keeps only Aura TV channels that answered the probe.
        assertTrue("katalog terlalu kecil: ${catalog.channels.size}", catalog.channels.size >= 100)
        assertTrue("katalog melebihi daftar Aura: ${catalog.channels.size}", catalog.channels.size <= 189)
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
        assertTrue("ringkasan negara kosong", catalog.stats.countries.size > 10)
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
    fun streamsAreUniquePerChannelAndTrackTheirSource() {
        val sources = setOf(
            "iptv-org", "free-tv", "guovin", "iptv-org-id", "free-tv-id", "indoiptv",
            "dhanytv", "tvdigital", "iptvid", "iptv-indonesia", "indonesia-master",
        )
        var mergedChannels = 0
        for (channel in catalog.channels) {
            val urls = channel.streams.map { it.url }
            assertEquals("${channel.id} stream duplikat", urls.size, urls.toSet().size)
            for (stream in channel.streams) {
                assertTrue(
                    "${channel.id} sumber tidak dikenal: ${stream.source}",
                    stream.source == null || stream.source in sources,
                )
            }
            if (channel.source != "iptv-org") mergedChannels++
        }
        assertTrue("tidak ada channel dari sumber tambahan", mergedChannels > 0)
    }

    @Test
    fun healthFieldsAreConsistent() {
        val allowed = setOf("ok", "geo", "dead", "unknown")
        var verified = 0
        var geo = 0
        for (channel in catalog.channels) {
            for (stream in channel.streams) {
                val health = stream.health
                assertTrue(
                    "${channel.id} health tidak dikenal: $health",
                    health == null || health in allowed,
                )
                if (stream.health == "ok") {
                    assertTrue("${channel.id} stream ok tanpa verifiedAt", stream.verifiedAt != null)
                    assertTrue("${channel.id} stream ok tanpa latency", stream.latencyMs != null)
                }
            }
            if (channel.isVerified) {
                verified++
                assertTrue(
                    "${channel.id} terverifikasi tapi stream pertama bukan ok",
                    channel.streams.firstOrNull()?.isVerified == true,
                )
                assertTrue("${channel.id} terverifikasi tanpa verifiedAt", channel.verifiedAt != null)
            }
            if (channel.isGeo) {
                geo++
                assertTrue(
                    "${channel.id} geo tapi tidak punya stream geo",
                    channel.streams.any { it.isGeo },
                )
            }
        }
        assertEquals(catalog.stats.verifiedChannels, verified)
        assertEquals(catalog.stats.geoChannels, geo)
        assertEquals(catalog.stats.visibleChannels, catalog.stats.verifiedChannels + catalog.stats.geoChannels)
    }

    @Test
    fun targetIndonesianChannelsAreVisibleWithAStatus() {
        val targets = setOf(
            "RCTI", "SCTV", "INDOSIAR", "TRANS TV", "TRANS7", "MNCTV", "GTV",
            "RTV", "KOMPAS TV", "CNN INDONESIA", "NUSANTARA TV", "GARUDA TV",
            "DAAI TV", "TVONE", "ANTV", "BTV", "CNBC INDONESIA",
        )
        val indonesia = catalog.channels.filter { it.country == "ID" }
        val names = indonesia.map { it.name.uppercase() }.toSet()
        val missing = targets - names
        assertTrue("channel target tidak ada: $missing", missing.isEmpty())
        for (name in targets) {
            val channel = indonesia.first { it.name.uppercase() == name }
            assertTrue("$name tidak terlihat di filter default (${channel.health})", channel.isVisible)
        }
    }

    @Test
    fun channelNamesAreUnique() {
        // The Aura list is the only source of channels, so a name may appear
        // once even across countries.
        val duplicates = catalog.channels
            .groupBy { nameKey(it.name) }
            .filterValues { members -> members.size > 1 }
        assertTrue(
            "nama channel ganda: ${duplicates.mapValues { (_, members) -> members.map { it.id } }}",
            duplicates.isEmpty(),
        )
    }

    @Test
    fun everyChannelCarriesExactlyOneAuraCategoryFirst() {
        val categoryIds = catalog.stats.categories.map { it.id }.toSet()
        for (group in CatalogGroups.AURA) {
            assertTrue("kategori ${group.id} hilang dari ringkasan", group.id in categoryIds)
        }
        for (channel in catalog.channels) {
            assertTrue("${channel.id} tanpa kategori", channel.categories.isNotEmpty())
            assertTrue(
                "${channel.id} kategori utama bukan grup Aura: ${channel.categories.first()}",
                CatalogGroups.isAura(channel.categories.first()),
            )
            assertEquals(
                "${channel.id} kategori Aura lebih dari satu: ${channel.categories}",
                1,
                channel.categories.count { CatalogGroups.isAura(it) },
            )
        }
    }

    @Test
    fun everyChannelKeepsAnOkOrGeoStream() {
        for (channel in catalog.channels) {
            assertTrue("${channel.id} tanpa stream ok/geo (${channel.health})", channel.isVisible)
        }
        assertEquals(0, catalog.stats.deadChannels)
        assertEquals(0, catalog.stats.unknownChannels)
    }

    @Test
    fun curatedIdsComeFromTheChannelName() {
        for (channel in catalog.channels) {
            assertTrue("${channel.id} bukan id kurasi", channel.id.startsWith("id:"))
        }
    }

    @Test
    fun urlStatsMatchTheMergedStreams() {
        val urls = catalog.channels.flatMap { channel -> channel.streams.map { it.url } }
        val counts = urls.groupingBy { it }.eachCount()
        assertEquals(urls.size, catalog.stats.streamCount)
        assertEquals(urls.toSet().size, catalog.stats.uniqueUrls)
        assertEquals(counts.count { it.value > 1 }, catalog.stats.duplicateUrls)
    }

    @Test
    fun channelIdsAreUnique() {
        val ids = catalog.channels.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    private fun nameKey(name: String): String {
        val withoutBrackets = Regex("[\\[(].*?[\\])]").replace(name, " ")
        val withoutQuality = Regex(
            "(?i)(?<![0-9a-z])(?:fhd|uhd|hevc|h265|h\\.265|x265|x264|hd|sd|4k|8k)(?![0-9a-z])",
        ).replace(withoutBrackets, " ")
        return withoutQuality.lowercase().filter { it.isLetterOrDigit() }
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
