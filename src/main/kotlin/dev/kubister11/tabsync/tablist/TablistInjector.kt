package dev.kubister11.tabsync.tablist

import com.github.retrooper.packetevents.PacketEvents
import com.github.retrooper.packetevents.protocol.player.GameMode
import com.github.retrooper.packetevents.protocol.player.TextureProperty
import com.github.retrooper.packetevents.protocol.player.UserProfile
import com.github.retrooper.packetevents.wrapper.PacketWrapper
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoRemove
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate.Action
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate.PlayerInfo
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams.CollisionRule
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams.NameTagVisibility
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams.OptionData
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams.ScoreBoardTeamInfo
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams.TeamMode
import dev.kubister11.tabsync.config.PluginConfig
import dev.kubister11.tabsync.model.PlayerEntry
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer
import org.bukkit.entity.Player
import java.util.EnumSet
import java.util.Optional
import java.util.UUID
import java.util.logging.Logger

class TablistInjector(
    private val config: PluginConfig,
    private val logger: Logger,
) {

    private companion object {
        val UPDATE_ACTIONS: EnumSet<Action> = EnumSet.of(
            Action.ADD_PLAYER,
            Action.UPDATE_LISTED,
            Action.UPDATE_LATENCY,
            Action.UPDATE_DISPLAY_NAME,
            Action.UPDATE_GAME_MODE,
        )
    }

    fun infosOf(entries: Collection<PlayerEntry>): List<PlayerInfo> =
        entries.map { this.toPlayerInfo(it) }

    fun sendInfos(viewer: Player, infos: List<PlayerInfo>) {
        if (infos.isEmpty()) return
        this.send(viewer, WrapperPlayServerPlayerInfoUpdate(UPDATE_ACTIONS, infos))
    }

    fun sendInfo(viewer: Player, entries: Collection<PlayerEntry>) {
        if (entries.isEmpty()) return
        this.sendInfos(viewer, this.infosOf(entries))
    }

    fun removeInfo(viewer: Player, uuids: Collection<UUID>) {
        if (uuids.isEmpty()) return
        this.send(viewer, WrapperPlayServerPlayerInfoRemove(uuids.toList()))
    }

    fun createTeam(viewer: Player, teamName: String, entryName: String) {
        val info = ScoreBoardTeamInfo(
            Component.empty(),
            Component.empty(),
            Component.empty(),
            NameTagVisibility.ALWAYS,
            CollisionRule.ALWAYS,
            NamedTextColor.WHITE,
            OptionData.NONE,
        )
        this.send(viewer, WrapperPlayServerTeams(teamName, TeamMode.CREATE, info, listOf(entryName)))
    }

    fun removeTeam(viewer: Player, teamName: String) {
        this.send(
            viewer,
            WrapperPlayServerTeams(teamName, TeamMode.REMOVE, Optional.empty(), emptyList<String>()),
        )
    }

    private fun toPlayerInfo(entry: PlayerEntry): PlayerInfo {
        val profile = UserProfile(entry.uuid, entry.name)
        if (this.config.showSkins && entry.skinValue != null) {
            profile.textureProperties = listOf(
                TextureProperty("textures", entry.skinValue, entry.skinSignature),
            )
        }

        val display: Component? =
            if (this.config.useDisplayName && entry.displayJson != null) {
                runCatching { GsonComponentSerializer.gson().deserialize(entry.displayJson) }.getOrNull()
            } else null

        val gameMode = runCatching { GameMode.valueOf(entry.gameMode) }.getOrDefault(GameMode.SURVIVAL)
        val latency = if (this.config.syncLatency) entry.latency else 0

        return PlayerInfo(profile, true, latency, gameMode, display, null)
    }

    private fun send(viewer: Player, wrapper: PacketWrapper<*>) {
        try {
            PacketEvents.getAPI().playerManager.sendPacket(viewer, wrapper)
        } catch (t: Throwable) {
            this.logger.warning("Failed to send tablist packet to ${viewer.name}: ${t.message}")
        }
    }
}
