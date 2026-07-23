package dev.kubister11.tabsync.tablist

import com.github.retrooper.packetevents.event.PacketListenerAbstract
import com.github.retrooper.packetevents.event.PacketListenerPriority
import com.github.retrooper.packetevents.event.PacketSendEvent
import com.github.retrooper.packetevents.protocol.packettype.PacketType
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate.Action
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Captures the tablist display-name component that TAB (or vanilla) actually
 * sends for local players, so synced entries carry the exact same formatting —
 * gradients and RGB included. Reading the sent packet is more faithful than
 * re-serializing TAB's config strings.
 */
class DisplayCapture : PacketListenerAbstract(PacketListenerPriority.MONITOR) {
    private val cache = ConcurrentHashMap<UUID, String>()

    override fun onPacketSend(event: PacketSendEvent) {
        if (event.packetType != PacketType.Play.Server.PLAYER_INFO_UPDATE) return

        val wrapper = WrapperPlayServerPlayerInfoUpdate(event)
        if (Action.UPDATE_DISPLAY_NAME !in wrapper.actions) return

        for (info in wrapper.entries) {
            val uuid = info.profileId ?: continue
            val display = info.displayName
            if (display == null) {
                this.cache.remove(uuid) // reset to default
            } else {
                this.cache[uuid] = GsonComponentSerializer.gson().serialize(display)
            }
        }
    }

    /** JSON of the last display name sent for [uuid], or null if none/reset. */
    fun json(uuid: UUID): String? = this.cache[uuid]

    fun evict(uuid: UUID) {
        this.cache.remove(uuid)
    }
}
