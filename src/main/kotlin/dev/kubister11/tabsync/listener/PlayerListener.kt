package dev.kubister11.tabsync.listener

import dev.kubister11.tabsync.sync.RosterManager
import org.bukkit.plugin.Plugin
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent

class PlayerListener(
    private val plugin: Plugin,
    private val roster: RosterManager,
) : Listener {

    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        this.plugin.server.scheduler.runTask(this.plugin, Runnable {
            if (event.player.isOnline) this.roster.onLocalJoin(event.player)
        })
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        this.roster.onLocalQuit(event.player)
    }
}
