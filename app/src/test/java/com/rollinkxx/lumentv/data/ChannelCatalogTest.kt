package com.rollinkxx.lumentv.data

import com.rollinkxx.lumentv.data.model.CategoryInfo
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.model.CountryInfo
import com.rollinkxx.lumentv.data.model.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelCatalogTest {

    private fun channel(
        id: String,
        name: String,
        categories: List<String>,
        country: String? = "ID",
        altNames: List<String> = emptyList(),
    ) = Channel(
        id = id,
        name = name,
        country = country,
        categories = categories,
        altNames = altNames,
        streams = listOf(StreamSource(url = "https://example.com/$id.m3u8", quality = "720p")),
    )

    private val catalog = ChannelCatalog(
        channels = listOf(
            channel("a", "Alpha TV", listOf("news", "general"), altNames = listOf("Alfa")),
            channel("b", "Beta Sports", listOf("sports")),
            channel("c", "Gamma", listOf("other"), country = "MY"),
        ),
        categories = listOf(
            CategoryInfo("news", "Berita", 1),
            CategoryInfo("general", "Umum", 1),
            CategoryInfo("sports", "Olahraga", 1),
            CategoryInfo("other", "Lainnya", 1),
        ),
        countries = listOf(
            CountryInfo("ID", "Indonesia", 2),
            CountryInfo("MY", "Malaysia", 1),
        ),
    )

    @Test
    fun categoryIndexIncludesChannelsInEveryCategory() {
        assertEquals(listOf("a"), catalog.inCategory("news").map { it.id })
        assertEquals(listOf("a"), catalog.inCategory("general").map { it.id })
        assertEquals(listOf("b"), catalog.inCategory("sports").map { it.id })
        assertEquals(listOf("c"), catalog.inCategory("other").map { it.id })
        assertTrue(catalog.inCategory("missing").isEmpty())
    }

    @Test
    fun countryIndexGroupsByCode() {
        assertEquals(listOf("a", "b"), catalog.inCountry("ID").map { it.id })
        assertEquals(listOf("c"), catalog.inCountry("MY").map { it.id })
        assertEquals("Indonesia", catalog.countryName("ID"))
        assertEquals("XX", catalog.countryName("XX"))
    }

    @Test
    fun categoryNamesFallBackToOtherLabel() {
        assertEquals("Berita", catalog.categoryName("news"))
        assertEquals("Lainnya", catalog.categoryName("other"))
        assertEquals("unknown", catalog.categoryName("unknown"))
    }

    @Test
    fun searchMatchesNameAndAltNames() {
        assertEquals(listOf("a"), catalog.search("alph").map { it.id })
        assertEquals(listOf("a"), catalog.search("alfa").map { it.id })
        assertEquals(listOf("b"), catalog.search("sports").map { it.id })
        assertEquals(listOf("c"), catalog.search("GAMMA").map { it.id })
        assertTrue(catalog.search("a").isEmpty())
        assertTrue(catalog.search("zzz").isEmpty())
    }

    @Test
    fun favoritesKeepCatalogOrderAndHistoryKeepsTimestamps() {
        assertEquals(listOf("a", "c"), catalog.channelsForIds(setOf("c", "a")).map { it.id })
        assertEquals(listOf("b", "a"), catalog.channelsInOrder(listOf("b", "a", "missing")).map { it.id })
    }

    @Test
    fun verifiedFilterKeepsOkAndGeoChannelsWithDifferentBadges() {
        val mixed = catalog.channels.mapIndexed { index, channel ->
            when (index) {
                1 -> channel.copy(health = "ok")
                2 -> channel.copy(health = "geo")
                else -> channel
            }
        }
        val visible = ChannelFilters.apply(mixed, ChannelFilter.VERIFIED)
        assertEquals(listOf("b", "c"), visible.map { it.id })
        assertTrue(visible[0].isVerified)
        assertTrue(visible[1].isGeo)
        assertEquals(3, ChannelFilters.apply(mixed, ChannelFilter.ALL).size)
        val geoId = mixed.map { if (it.id == "a") it.copy(health = "geo") else it }
        assertEquals(listOf("a", "b"), ChannelFilters.apply(geoId, ChannelFilter.INDONESIA).map { it.id })
        assertEquals(1, catalog.verifiedCount(mixed))
    }

    @Test
    fun streamFallbackAdvancesUntilTheListIsExhausted() {
        assertEquals(1, StreamPlaylist.nextIndex(0, 3))
        assertEquals(2, StreamPlaylist.nextIndex(1, 3))
        assertNull(StreamPlaylist.nextIndex(2, 3))
        assertNull(StreamPlaylist.nextIndex(0, 1))
        assertNull(StreamPlaylist.nextIndex(0, 0))
    }

    @Test
    fun legacySourceIdsResolveToTheMergedChannel() {
        val merged = Channel(
            id = "id:tvri-bali",
            name = "TVRI Bali",
            country = "ID",
            categories = listOf("general"),
            legacyIds = listOf("dhanytv:auto.tvri.bali", "indoiptv:TVRIBali.id"),
            streams = listOf(StreamSource(url = "https://example.com/bali.m3u8")),
        )
        val mergedCatalog = ChannelCatalog(
            channels = listOf(channel("other", "Other TV", listOf("news")), merged),
            categories = emptyList(),
            countries = emptyList(),
        )
        assertEquals("id:tvri-bali", mergedCatalog.channel("indoiptv:TVRIBali.id")?.id)
        assertEquals("id:tvri-bali", mergedCatalog.channel("dhanytv:auto.tvri.bali")?.id)
        assertEquals(listOf("id:tvri-bali"), mergedCatalog.channelsForIds(
            setOf("indoiptv:TVRIBali.id"),
        ).map { it.id })
        assertEquals(listOf("id:tvri-bali"), mergedCatalog.channelsInOrder(
            listOf("dhanytv:auto.tvri.bali"),
        ).map { it.id })
        assertNull(mergedCatalog.channel("missing:id"))
    }
}
