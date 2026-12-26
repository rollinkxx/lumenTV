package com.rollinkxx.lumentv.data

import com.rollinkxx.lumentv.data.model.CategoryInfo
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.model.CountryInfo

class ChannelCatalog(
    val channels: List<Channel>,
    categories: List<CategoryInfo>,
    val countries: List<CountryInfo>,
) {
    val categories: List<CategoryInfo> = CatalogGroups.ordered(categories)

    private val byId: Map<String, Channel> = channels.associateBy { it.id }

    /** Maps a pre-2.2.0 source id to the merged channel that now owns it. */
    private val canonicalIds: Map<String, String> = buildMap {
        for (channel in channels) {
            put(channel.id, channel.id)
            for (legacyId in channel.legacyIds) {
                if (legacyId !in this) put(legacyId, channel.id)
            }
        }
    }

    private val byCategory: Map<String, List<Channel>> = buildMap<String, MutableList<Channel>> {
        for (channel in channels) {
            val keys = channel.categories.ifEmpty { listOf(OTHER_CATEGORY) }
            for (key in keys) {
                getOrPut(key) { mutableListOf() }.add(channel)
            }
        }
    }.mapValues { entry -> entry.value.toList() }

    private val byCountry: Map<String, List<Channel>> = buildMap<String, MutableList<Channel>> {
        for (channel in channels) {
            val code = channel.country ?: continue
            getOrPut(code) { mutableListOf() }.add(channel)
        }
    }.mapValues { entry -> entry.value.toList() }

    private val categoryNames: Map<String, String> = categories.associate { it.id to it.name }
    private val countryNames: Map<String, String> = countries.associate { it.code to it.name }

    fun channel(id: String): Channel? = byId[canonicalIds[id] ?: id]

    fun inCategory(categoryId: String): List<Channel> = byCategory[categoryId].orEmpty()

    fun inCountry(code: String): List<Channel> = byCountry[code].orEmpty()

    fun categoryName(categoryId: String): String =
        categoryNames[categoryId] ?: if (categoryId == OTHER_CATEGORY) DEFAULT_OTHER_NAME else categoryId

    fun countryName(code: String): String = countryNames[code] ?: code

    fun channelsForIds(ids: Set<String>): List<Channel> {
        val resolved = ids.mapNotNullTo(mutableSetOf()) { canonicalIds[it] ?: it }
        return channels.filter { it.id in resolved }
    }

    fun channelsInOrder(ids: List<String>): List<Channel> = ids.mapNotNull { channel(it) }

    val verifiedChannels: List<Channel> by lazy { channels.filter { it.isVerified } }
    val visibleChannels: List<Channel> by lazy { channels.filter { it.isVisible } }
    val geoChannels: List<Channel> by lazy { channels.filter { it.isGeo } }

    fun verifiedCount(candidates: List<Channel>): Int = candidates.count { it.isVerified }
    fun visibleCount(candidates: List<Channel>): Int = candidates.count { it.isVisible }
    fun geoCount(candidates: List<Channel>): Int = candidates.count { it.isGeo }

    fun search(query: String, limit: Int = SEARCH_LIMIT): List<Channel> {
        val needle = query.trim().lowercase()
        if (needle.length < MIN_SEARCH_LENGTH) return emptyList()
        val results = ArrayList<Channel>(limit)
        for (channel in channels) {
            val matches = channel.name.lowercase().contains(needle) ||
                channel.altNames.any { it.lowercase().contains(needle) }
            if (matches) {
                results.add(channel)
                if (results.size >= limit) break
            }
        }
        return results
    }

    companion object {
        const val OTHER_CATEGORY = "other"
        const val DEFAULT_OTHER_NAME = "Lainnya"
        const val MIN_SEARCH_LENGTH = 2
        const val SEARCH_LIMIT = 200
    }
}

enum class ChannelFilter { VERIFIED, ALL, INDONESIA }

/**
 * Filters shared by every channel list. Verified keeps reachable streams:
 * probes that only fail because of an Indonesian geo block (geo) stay visible
 * with a different badge. Channels the user already played on this device stay
 * visible too, because a local playback proof is stronger than a remote probe.
 */
object ChannelFilters {
    const val INDONESIA = "ID"

    fun apply(
        channels: List<Channel>,
        filter: ChannelFilter,
        deviceVerified: Set<String> = emptySet(),
    ): List<Channel> = when (filter) {
        ChannelFilter.ALL -> channels
        ChannelFilter.VERIFIED -> channels.filter {
            it.isVisible || it.id in deviceVerified
        }
        ChannelFilter.INDONESIA -> channels.filter {
            it.country == INDONESIA && (it.isVisible || it.id in deviceVerified)
        }
    }
}
