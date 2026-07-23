package dev.kubister11.tabsync.tablist

import dev.kubister11.tabsync.config.PluginConfig
import dev.kubister11.tabsync.model.PlayerEntry
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer
import org.bukkit.entity.Player

class PlayerEntryFactory(
    private val config: PluginConfig,
    private val capture: DisplayCapture,
) {

    fun of(player: Player): PlayerEntry {
        var skinValue: String? = null
        var skinSignature: String? = null
        if (this.config.showSkins) {
            runCatching {
                // Paper's PlayerProfile exposes the signed "textures" property.
                player.playerProfile.properties
                    .firstOrNull { it.name == "textures" }
                    ?.let {
                        skinValue = it.value
                        skinSignature = it.signature
                    }
            }
        }

        val displayJson: String? =
            if (this.config.useDisplayName) {
                this.capture.json(player.uniqueId)
                    ?: runCatching { GsonComponentSerializer.gson().serialize(player.playerListName()) }.getOrNull()
            } else null

        return PlayerEntry(
            uuid = player.uniqueId,
            name = player.name,
            displayJson = displayJson,
            skinValue = skinValue,
            skinSignature = skinSignature,
            latency = runCatching { player.ping }.getOrDefault(0),
            gameMode = player.gameMode.name,
            teamName = if (this.config.syncSorting) TabHook.teamName(player) else null,
        )
    }
}
