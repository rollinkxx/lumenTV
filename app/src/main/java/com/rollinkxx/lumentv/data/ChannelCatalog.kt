package com.rollinkxx.lumentv.data

import com.rollinkxx.lumentv.data.model.CategoryInfo
import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.model.CountryInfo

class ChannelCatalog(
    val channels: List<Channel>,
    val categories: List<CategoryInfo>,
    val countries: List<CountryInfo>,
) {
    private val byId: Map<String, Channel> = channels.associateBy { it.id }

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

    fun channel(id: String): Channel? = byId[id]

    fun inCategory(categoryId: String): List<Channel> = byCategory[categoryId].orEmpty()

    fun inCountry(code: String): List<Channel> = byCountry[code].orEmpty()

    fun categoryName(categoryId: String): String =
        categoryNames[categoryId] ?: if (categoryId == OTHER_CATEGORY) DEFAULT_OTHER_NAME else categoryId

    fun countryName(code: String): String = countryNames[code] ?: code

    fun channelsForIds(ids: Set<String>): List<Channel> = channels.filter { it.id in ids }

    fun channelsInOrder(ids: List<String>): List<Channel> = ids.mapNotNull { byId[it] }

    val verifiedChannels: List<Channel> by lazy { ChannelFilters.apply(channels, verifiedOnly = true) }

    fun verifiedCount(candidates: List<Channel>): Int = candidates.count { it.isVerified }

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

/** Filters shared by every channel list so the verified toggle behaves the same way. */
object ChannelFilters {
    fun apply(channels: List<Channel>, verifiedOnly: Boolean): List<Channel> =
        if (verifiedOnly) channels.filter { it.isVerified } else channels
}
