package dev.kubister11.tabsync.sync

import dev.kubister11.tabsync.config.PluginConfig
import dev.kubister11.tabsync.model.MessageType
import dev.kubister11.tabsync.model.PlayerEntry
import dev.kubister11.tabsync.model.SyncMessage
import dev.kubister11.tabsync.nats.MessengerTransport
import dev.kubister11.tabsync.tablist.DisplayCapture
import dev.kubister11.tabsync.tablist.PlayerEntryFactory
import dev.kubister11.tabsync.tablist.TablistInjector
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import java.util.UUID
import java.util.logging.Logger

class RosterManager(
    private val config: PluginConfig,
    private val transport: MessengerTransport,
    private val injector: TablistInjector,
    private val factory: PlayerEntryFactory,
    private val capture: DisplayCapture,
    private val logger: Logger,
) {
    private class RemoteServer {
        var lastSeen: Long = System.currentTimeMillis()
        val players: MutableMap<UUID, PlayerEntry> = HashMap()
    }

    private val remote: MutableMap<String, RemoteServer> = HashMap()
    private val active: MutableMap<UUID, PlayerEntry> = HashMap()

    fun announce() {
        this.transport.publish(SyncMessage(MessageType.HELLO, this.config.serverId, this.config.group, now()))
        this.broadcastFull()
    }

    fun shutdown() {
        this.transport.publish(SyncMessage(MessageType.BYE, this.config.serverId, this.config.group, now()))
    }

    fun handleMessage(msg: SyncMessage) {
        when (msg.type) {
            MessageType.HELLO -> this.broadcastFull()
            MessageType.BYE -> {
                this.remote.remove(msg.serverId)
                this.reconcile()
            }
            MessageType.FULL -> {
                val server = this.remote.getOrPut(msg.serverId) { RemoteServer() }
                server.lastSeen = now()
                server.players.clear()
                msg.players.forEach { server.players[it.uuid] = it }
                this.reconcile()
            }
            MessageType.ADD -> {
                val server = this.remote.getOrPut(msg.serverId) { RemoteServer() }
                server.lastSeen = now()
                msg.players.forEach { server.players[it.uuid] = it }
                this.reconcile()
            }
            MessageType.REMOVE -> {
                val server = this.remote[msg.serverId] ?: return
                server.lastSeen = now()
                msg.players.forEach { server.players.remove(it.uuid) }
                this.reconcile()
            }
        }
    }

    fun onLocalJoin(player: Player) {
        this.reconcile()
        val forNewcomer = this.active.values.filter { it.uuid != player.uniqueId }
        this.injector.sendInfo(player, forNewcomer)
        forNewcomer.forEach { e -> e.teamName?.let { this.injector.createTeam(player, it, e.name) } }

        val entry = this.factory.of(player)
        this.transport.publish(SyncMessage(MessageType.ADD, this.config.serverId, this.config.group, now(), listOf(entry)))
    }

    fun onLocalQuit(player: Player) {
        this.capture.evict(player.uniqueId)
        val entry = PlayerEntry(player.uniqueId, player.name, null, null, null, 0, "SURVIVAL")
        this.transport.publish(SyncMessage(MessageType.REMOVE, this.config.serverId, this.config.group, now(), listOf(entry)))
    }

    fun broadcastFull() {
        val players = Bukkit.getOnlinePlayers().map { this.factory.of(it) }
        this.transport.publish(SyncMessage(MessageType.FULL, this.config.serverId, this.config.group, now(), players))
    }

    fun pruneStale() {
        val cutoff = now() - this.config.timeoutSeconds * 1000
        val dead = this.remote.filterValues { it.lastSeen < cutoff }.keys.toList()
        if (dead.isEmpty()) return
        dead.forEach {
            this.logger.info("Sector '$it' timed out; removing its players.")
            this.remote.remove(it)
        }
        this.reconcile()
    }

    private fun reconcile() {
        val desired: MutableMap<UUID, PlayerEntry> = HashMap()
        for (server in this.remote.values) {
            for ((uuid, entry) in server.players) {
                if (Bukkit.getPlayer(uuid) != null) continue
                desired[uuid] = entry
            }
        }

        val removed = this.active.filterKeys { it !in desired }.values.toList()
        val upserts = desired.values.filter { new ->
            val old = this.active[new.uuid]
            old == null || old.visualFingerprint() != new.visualFingerprint()
        }

        val teamChanges = desired.values.mapNotNull { new ->
            val old = this.active[new.uuid]
            if (old?.teamName != new.teamName) Triple(old?.teamName, new.teamName, new.name) else null
        }

        if (removed.isNotEmpty() || upserts.isNotEmpty() || teamChanges.isNotEmpty()) {
            val removedUuids = removed.map { it.uuid }
            val infos = if (upserts.isNotEmpty()) this.injector.infosOf(upserts) else emptyList()

            for (viewer in Bukkit.getOnlinePlayers()) {
                this.injector.removeInfo(viewer, removedUuids)
                removed.forEach { e -> e.teamName?.let { this.injector.removeTeam(viewer, it) } }
                this.injector.sendInfos(viewer, infos)
                for ((oldTeam, newTeam, entryName) in teamChanges) {
                    oldTeam?.let { this.injector.removeTeam(viewer, it) }
                    newTeam?.let { this.injector.createTeam(viewer, it, entryName) }
                }
            }
        }

        this.active.keys.retainAll(desired.keys)
        desired.forEach { (uuid, entry) -> this.active[uuid] = entry }
    }

    fun status(): String {
        val sectors = this.remote.size
        val players = this.remote.values.sumOf { it.players.size }
        return "sectors=$sectors syncedPlayers=$players injected=${this.active.size}"
    }

    private fun now() = System.currentTimeMillis()
}
