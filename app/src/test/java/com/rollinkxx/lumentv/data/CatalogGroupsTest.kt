package com.rollinkxx.lumentv.data

import com.rollinkxx.lumentv.data.model.CategoryInfo
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.model.StreamSource
import java.util.zip.GZIPInputStream
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogGroupsTest {

    @Test
    fun auraGroupsLeadTheCategoryListInTheAuraOrder() {
        val ordered = CatalogGroups.ordered(
            listOf(
                CategoryInfo("general", "Umum", 40),
                CategoryInfo("aura-malaysia", "Malaysia", 25),
                CategoryInfo("news", "Berita", 12),
                CategoryInfo("aura-indonesia", "Indonesia", 30),
                CategoryInfo("aura-kids", "Kids", 32),
                CategoryInfo("movies", "Film", 5),
                CategoryInfo("aura-sports", "Sports", 61),
                CategoryInfo("aura-movies", "Movies", 41),
            ),
        )
        assertEquals(
            listOf(
                "aura-indonesia", "aura-sports", "aura-movies", "aura-kids", "aura-malaysia",
                "general", "news", "movies",
            ),
            ordered.map { it.id },
        )
    }

    @Test
    fun labelsResolveAuraIdsAndLeaveOtherIdsAlone() {
        assertEquals("Indonesia", CatalogGroups.label("aura-indonesia"))
        assertEquals("Sports", CatalogGroups.label("aura-sports"))
        assertEquals("Movies", CatalogGroups.label("aura-movies"))
        assertEquals("Kids", CatalogGroups.label("aura-kids"))
        assertEquals("Malaysia", CatalogGroups.label("aura-malaysia"))
        assertEquals("general", CatalogGroups.label("general"))
        assertNull(CatalogGroups.label(null))
    }

    @Test
    fun subtitleSkipsAGroupThatRepeatsTheCountry() {
        assertEquals("Indonesia", CatalogGroups.subtitle("Indonesia", "aura-indonesia"))
        assertEquals("Malaysia", CatalogGroups.subtitle("Malaysia", "aura-malaysia"))
        assertEquals("Amerika Serikat · Movies", CatalogGroups.subtitle("Amerika Serikat", "aura-movies"))
        assertEquals("Indonesia · general", CatalogGroups.subtitle("Indonesia", "general"))
        assertEquals("Sports", CatalogGroups.subtitle(null, "aura-sports"))
    }

    @Test
    fun auraGroupsHaveDistinctIdsAndNames() {
        val ids = CatalogGroups.AURA.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(5, ids.size)
        for (group in CatalogGroups.AURA) {
            assertTrue("id grup kosong", group.id.isNotBlank())
            assertTrue("nama grup kosong", group.name.isNotBlank())
            assertTrue("id bukan kategori Aura: ${group.id}", CatalogGroups.isAura(group.id))
        }
        assertFalse(CatalogGroups.isAura("general"))
        assertFalse(CatalogGroups.isAura(null))
    }

    @Test
    fun channelCatalogOrdersItsCategories() {
        val catalog = ChannelCatalog(
            channels = listOf(
                Channel(
                    id = "id:rcti",
                    name = "RCTI",
                    country = "ID",
                    categories = listOf("aura-indonesia", "general"),
                    streams = listOf(StreamSource(url = "https://example.test/rcti.m3u8")),
                ),
            ),
            categories = listOf(
                CategoryInfo("general", "Umum", 1),
                CategoryInfo("aura-indonesia", "Indonesia", 1),
            ),
            countries = emptyList(),
        )
        assertEquals(
            listOf("aura-indonesia", "general"),
            catalog.categories.map { it.id },
        )
    }

    @Test
    fun shippedCatalogKeepsTheFiveAuraGroupsFirstAndEveryPrimaryCategoryInAList() {
        val raw = javaClass.classLoader?.getResourceAsStream("channels.json.gzip")
            ?: error("channels.json.gzip tidak ditemukan di classpath test")
        val file = raw.use {
            val text = GZIPInputStream(it).bufferedReader().use { reader -> reader.readText() }
            Json { ignoreUnknownKeys = true }
                .decodeFromString(com.rollinkxx.lumentv.data.model.CatalogFile.serializer(), text)
        }
        val catalog = ChannelCatalog(file.channels, file.stats.categories, file.stats.countries)
        assertEquals(
            CatalogGroups.AURA.map { it.id },
            catalog.categories.take(CatalogGroups.AURA.size).map { it.id },
        )
        for (channel in catalog.channels) {
            assertTrue("${channel.id} tanpa kategori", channel.categories.isNotEmpty())
            assertTrue(
                "${channel.id} kategori utama bukan grup Aura: ${channel.categories.first()}",
                CatalogGroups.isAura(channel.categories.first()),
            )
        }
    }
}
