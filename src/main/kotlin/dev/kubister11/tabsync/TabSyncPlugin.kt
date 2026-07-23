package dev.kubister11.tabsync

import com.github.retrooper.packetevents.PacketEvents
import dev.kubister11.tabsync.command.TabSyncCommand
import dev.kubister11.tabsync.config.PluginConfig
import dev.kubister11.tabsync.listener.PlayerListener
import dev.kubister11.tabsync.nats.MessengerTransport
import dev.kubister11.tabsync.sync.RosterManager
import dev.kubister11.tabsync.tablist.DisplayCapture
import dev.kubister11.tabsync.tablist.PlayerEntryFactory
import dev.kubister11.tabsync.tablist.TablistInjector
import dev.rollczi.litecommands.LiteCommands
import dev.rollczi.litecommands.bukkit.LiteBukkitFactory
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder
import org.bukkit.command.CommandSender
import org.bukkit.plugin.java.JavaPlugin

class TabSyncPlugin : JavaPlugin() {

    private lateinit var settings: PluginConfig
    private lateinit var transport: MessengerTransport
    private lateinit var roster: RosterManager
    private var liteCommands: LiteCommands<CommandSender>? = null
    private var capture: DisplayCapture? = null
    private var enabledOk = false

    override fun onLoad() {
        PacketEvents.setAPI(SpigotPacketEventsBuilder.build(this))
        PacketEvents.getAPI().settings.checkForUpdates(false)
        PacketEvents.getAPI().load()
    }

    override fun onEnable() {
        PacketEvents.getAPI().init()
        this.saveDefaultConfig()
        if (!this.start()) {
            this.logger.severe("TAB-Sync failed to start; disabling.")
            this.server.pluginManager.disablePlugin(this)
        }
    }

    private fun start(): Boolean {
        this.reloadConfig()
        this.settings = PluginConfig(this.config, defaultServerId = "sector-${this.server.port}")

        val injector = TablistInjector(this.settings, this.logger)
        val capture = DisplayCapture().also {
            this.capture = it
            PacketEvents.getAPI().eventManager.registerListener(it)
        }
        val factory = PlayerEntryFactory(this.settings, capture)

        this.transport = MessengerTransport(this.settings, this.logger) { msg ->
            this.server.scheduler.runTask(this, Runnable {
                if (this.enabledOk) this.roster.handleMessage(msg)
            })
        }
        this.roster = RosterManager(this.settings, this.transport, injector, factory, capture, this.logger)

        if (!this.transport.start()) {
            return false
        }

        this.server.pluginManager.registerEvents(PlayerListener(this, this.roster), this)

        this.liteCommands = LiteBukkitFactory.builder("tabsync", this)
            .commands(TabSyncCommand(this))
            .build()

        val heartbeatTicks = this.settings.heartbeatSeconds * 20
        this.server.scheduler.runTaskTimer(this, Runnable { this.roster.broadcastFull() }, heartbeatTicks, heartbeatTicks)
        this.server.scheduler.runTaskTimer(this, Runnable { this.roster.pruneStale() }, 20L, 20L)

        this.enabledOk = true
        this.logger.info("TAB-Sync enabled: sector='${this.settings.serverId}' group='${this.settings.group}'.")

        this.server.scheduler.runTaskLater(this, Runnable { this.roster.announce() }, 20L)
        return true
    }

    private fun teardown() {
        if (!this.enabledOk) return
        this.enabledOk = false
        this.liteCommands?.unregister()
        this.liteCommands = null
        this.capture?.let { runCatching { PacketEvents.getAPI().eventManager.unregisterListener(it) } }
        this.capture = null
        try {
            this.roster.shutdown()
        } finally {
            this.transport.stop()
        }
    }

    override fun onDisable() {
        this.teardown()
        runCatching { PacketEvents.getAPI()?.terminate() }
    }

    fun statusLine(): String = if (this.enabledOk) this.roster.status() else "disabled"

    fun performReload(sender: CommandSender) {
        this.teardown()
        this.server.scheduler.runTaskLater(this, Runnable {
            if (this.start()) sender.sendMessage("§a[TAB-Sync] reloaded.")
            else sender.sendMessage("§c[TAB-Sync] reload failed, see console.")
        }, 5L)
    }
}
