package com.rollinkxx.lumentv.data.model

import kotlinx.serialization.Serializable

object Health {
    const val OK = "ok"
    const val FAIL = "fail"
    const val UNKNOWN = "unknown"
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
) {
    val primaryStream: StreamSource? get() = streams.firstOrNull()

    val isVerified: Boolean get() = health == Health.OK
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
    val verifiedChannels: Int = 0,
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
