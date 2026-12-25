package com.rollinkxx.lumentv.data.model

import kotlinx.serialization.Serializable

object Health {
    const val OK = "ok"
    const val GEO = "geo"
    const val DEAD = "dead"
    const val FAIL = "fail"
    const val UNKNOWN = "unknown"

    fun isVisible(value: String?): Boolean = value == OK || value == GEO
    fun isDead(value: String?): Boolean = value == DEAD || value == FAIL
}

@Serializable
data class StreamSource(
    val url: String,
    val quality: String? = null,
    val label: String? = null,
    val userAgent: String? = null,
    val referrer: String? = null,
    val source: String? = null,
    val health: String? = null,
    val latencyMs: Int? = null,
    val verifiedAt: String? = null,
) {
    val isVerified: Boolean get() = health == Health.OK
    val isGeo: Boolean get() = health == Health.GEO
    val isDead: Boolean get() = Health.isDead(health)
    val isVisible: Boolean get() = Health.isVisible(health)
}

@Serializable
data class Channel(
    val id: String,
    val name: String,
    val country: String? = null,
    val countryName: String? = null,
    val language: String? = null,
    val languageName: String? = null,
    val categories: List<String> = emptyList(),
    val logo: String? = null,
    val source: String? = null,
    val health: String? = null,
    val latencyMs: Int? = null,
    val verifiedAt: String? = null,
    val streams: List<StreamSource> = emptyList(),
    val altNames: List<String> = emptyList(),
    /**
     * Source-specific ids this channel used before the catalog merged duplicates.
     * Favourites and history saved with an old id still resolve through them.
     */
    val legacyIds: List<String> = emptyList(),
) {
    val primaryStream: StreamSource? get() = streams.firstOrNull()

    val isVerified: Boolean get() = health == Health.OK
    val isGeo: Boolean get() = health == Health.GEO
    val isDead: Boolean get() = Health.isDead(health)
    val isVisible: Boolean get() = Health.isVisible(health)
}

@Serializable
data class CategoryInfo(
    val id: String,
    val name: String,
    val count: Int = 0,
)

@Serializable
data class CountryInfo(
    val code: String,
    val name: String,
    val count: Int = 0,
)

@Serializable
data class CatalogStats(
    val channelCount: Int = 0,
    val streamCount: Int = 0,
    val uniqueUrls: Int = 0,
    val duplicateUrls: Int = 0,
    val verifiedChannels: Int = 0,
    val geoChannels: Int = 0,
    val deadChannels: Int = 0,
    val unknownChannels: Int = 0,
    val visibleChannels: Int = 0,
    val categories: List<CategoryInfo> = emptyList(),
    val countries: List<CountryInfo> = emptyList(),
)

@Serializable
data class CatalogFile(
    val version: Int = 1,
    val generatedAt: String = "",
    val stats: CatalogStats = CatalogStats(),
    val channels: List<Channel> = emptyList(),
)
