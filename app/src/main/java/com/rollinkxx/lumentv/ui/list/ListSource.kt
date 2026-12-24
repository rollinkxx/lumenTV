package com.rollinkxx.lumentv.ui.list

sealed interface ListSource {
    data object All : ListSource
    data class Category(val id: String) : ListSource
    data class Country(val code: String) : ListSource
    data object Favorites : ListSource
    data object History : ListSource
}
