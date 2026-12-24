package com.rollinkxx.lumentv.data

import com.rollinkxx.lumentv.data.model.CatalogFile
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.model.StreamSource
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelHealthTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun parsesHealthFieldsFromCatalogJson() {
        val raw = """
            {"version":1,"generatedAt":"2026-12-24","stats":{"channelCount":2,"streamCount":3,
            "verifiedChannels":1,"categories":[{"id":"news","name":"Berita","count":1}],
            "countries":[{"code":"ID","name":"Indonesia","count":2}]},
            "channels":[
              {"id":"a","name":"Alpha","country":"ID","categories":["news"],
               "health":"ok","latencyMs":420,"verifiedAt":"2026-12-24T15:30:00Z",
               "streams":[
                 {"url":"https://example.com/a.m3u8","quality":"720p","health":"ok","latencyMs":420,
                  "verifiedAt":"2026-12-24T15:30:00Z","source":"free-tv"},
                 {"url":"https://example.com/b.m3u8","health":"unknown","source":"guovin"}]},
              {"id":"b","name":"Beta","categories":["news"],
               "streams":[{"url":"https://example.com/c.m3u8","health":"fail"}]}]}
        """.trimIndent()

        val file = json.decodeFromString(CatalogFile.serializer(), raw)
        val alpha = file.channels.first { it.id == "a" }
        assertTrue(alpha.isVerified)
        assertEquals(420, alpha.latencyMs)
        assertEquals("2026-12-24T15:30:00Z", alpha.verifiedAt)
        assertTrue(alpha.streams[0].isVerified)
        assertEquals("free-tv", alpha.streams[0].source)
        assertEquals("guovin", alpha.streams[1].source)
        assertFalse(alpha.streams[1].isVerified)

        val beta = file.channels.first { it.id == "b" }
        assertFalse(beta.isVerified)
        assertEquals("fail", beta.streams[0].health)
        assertNull(beta.streams[0].latencyMs)
        assertEquals(1, file.stats.verifiedChannels)
    }

    @Test
    fun missingHealthFieldsDefaultToUnknownAndUnverified() {
        val channel = Channel(id = "x", name = "X", streams = listOf(StreamSource("https://e/x.ts")))
        assertFalse(channel.isVerified)
        assertNull(channel.streams[0].health)
        assertFalse(channel.streams[0].isVerified)
    }

    @Test
    fun verifiedStreamsComeFirst() {
        val verified = StreamSource("https://e/ok.m3u8", health = "ok")
        val unknown = StreamSource("https://e/unknown.m3u8", health = "unknown")
        val channel = Channel(
            id = "ordered",
            name = "Ordered",
            health = "ok",
            streams = listOf(verified, unknown),
        )
        assertTrue(channel.primaryStream?.isVerified == true)
        assertEquals(listOf("ok", "unknown"), channel.streams.map { it.health })
    }
}
