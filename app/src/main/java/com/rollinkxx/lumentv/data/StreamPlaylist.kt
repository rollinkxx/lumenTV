package com.rollinkxx.lumentv.data

object StreamPlaylist {
    fun nextIndex(currentIndex: Int, size: Int): Int? {
        val next = currentIndex + 1
        return if (next in 0 until size) next else null
    }
}
