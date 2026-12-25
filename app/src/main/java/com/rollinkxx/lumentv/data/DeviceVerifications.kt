package com.rollinkxx.lumentv.data

import com.rollinkxx.lumentv.data.model.Channel
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** A channel the user proved playable on this device, not just in the probe. */
@Serializable
data class LocalVerification(
    val channelId: String,
    val streamUrl: String,
    val verifiedAt: Long,
)

/** Immutable set of local playback proofs, keyed by channel id. */
class DeviceVerifications private constructor(
    private val entries: Map<String, LocalVerification>,
) {

    val channelIds: Set<String> get() = entries.keys

    fun contains(channelId: String): Boolean = entries.containsKey(channelId)

    fun verificationOf(channelId: String): LocalVerification? = entries[channelId]

    fun mark(verification: LocalVerification): DeviceVerifications =
        DeviceVerifications(entries + (verification.channelId to verification))

    fun forget(channelId: String): DeviceVerifications =
        if (entries.containsKey(channelId)) DeviceVerifications(entries - channelId) else this

    fun toList(): List<LocalVerification> = entries.values.toList()

    fun encode(): String = json.encodeToString(serializer, toList())

    override fun equals(other: Any?): Boolean =
        other is DeviceVerifications && other.entries == entries

    override fun hashCode(): Int = entries.hashCode()

    override fun toString(): String = "DeviceVerifications(${entries.size})"

    companion object {
        val EMPTY = DeviceVerifications(emptyMap())

        private val json = Json { ignoreUnknownKeys = true }
        private val serializer = ListSerializer(LocalVerification.serializer())

        fun of(verifications: Iterable<LocalVerification>): DeviceVerifications =
            DeviceVerifications(verifications.associateBy { it.channelId })

        fun decode(raw: String?): DeviceVerifications {
            if (raw.isNullOrBlank()) return EMPTY
            return runCatching {
                of(json.decodeFromString(serializer, raw))
            }.getOrDefault(EMPTY)
        }
    }
}

/**
 * Locally proven channels go first; every other channel keeps its previous
 * relative order because the sort is stable.
 */
fun List<Channel>.withDeviceVerifiedFirst(channelIds: Set<String>): List<Channel> {
    if (channelIds.isEmpty()) return this
    return sortedBy { channel -> if (channel.id in channelIds) 0 else 1 }
}
