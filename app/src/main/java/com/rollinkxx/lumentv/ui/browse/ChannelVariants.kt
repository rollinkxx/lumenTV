package com.rollinkxx.lumentv.ui.browse

import com.rollinkxx.lumentv.data.model.Channel
import com.rollinkxx.lumentv.data.model.StreamSource

/** One selectable feed of a channel, shown as a pill above the channel list. */
data class ChannelVariant(
    val index: Int,
    val label: String,
    val stream: StreamSource,
)

/**
 * Feed variants of a channel. The catalog only stores differences at stream
 * level, so the first feed keeps the plain channel name and later feeds are
 * tagged with their quality label or a feed number.
 */
fun channelVariants(channel: Channel?): List<ChannelVariant> {
    if (channel == null || channel.streams.isEmpty()) return emptyList()
    val labels = mutableSetOf<String>()
    return channel.streams.mapIndexed { index, stream ->
        val base = when {
            index == 0 -> channel.name
            !stream.quality.isNullOrBlank() -> "${channel.name} ${stream.quality.uppercase()}"
            else -> "${channel.name} V${index + 1}"
        }
        val label = if (labels.add(base)) base else "$base ${index + 1}"
        ChannelVariant(index = index, label = label, stream = stream)
    }
}
