package com.rollinkxx.lumentv.data

import com.rollinkxx.lumentv.data.model.CategoryInfo

/**
 * The five groups of the Aura TV channel list. 2.3.0 keeps only channels from
 * that list, so these categories lead every screen in this fixed order and the
 * old topic categories stay behind them as secondary filters.
 */
object CatalogGroups {
    data class Group(val id: String, val name: String)

    val AURA: List<Group> = listOf(
        Group("aura-indonesia", "Indonesia"),
        Group("aura-sports", "Sports"),
        Group("aura-movies", "Movies"),
        Group("aura-kids", "Kids"),
        Group("aura-malaysia", "Malaysia"),
    )

    private val auraOrder: Map<String, Int> = AURA.withIndex().associate { (index, group) ->
        group.id to index
    }
    private val auraNames: Map<String, String> = AURA.associate { it.id to it.name }

    fun isAura(categoryId: String?): Boolean = categoryId != null && categoryId in auraOrder

    fun label(categoryId: String?): String? = categoryId?.let { auraNames[it] ?: it }

    /**
     * Metadata line of a channel row. A group named after the channel country
     * would repeat it ("Indonesia · Indonesia"), so it is dropped when equal.
     */
    fun subtitle(country: String?, categoryId: String?): String =
        listOfNotNull(country, label(categoryId)).distinct().joinToString(" · ")

    /** Aura groups first in their own order, everything else keeps the catalog order. */
    fun ordered(categories: List<CategoryInfo>): List<CategoryInfo> =
        categories.sortedBy { auraOrder[it.id] ?: Int.MAX_VALUE }
}
