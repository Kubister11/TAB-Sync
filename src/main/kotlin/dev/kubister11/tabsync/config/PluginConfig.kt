package dev.kubister11.tabsync.config

import org.bukkit.configuration.file.FileConfiguration

class PluginConfig(cfg: FileConfiguration, defaultServerId: String) {

    val natsUrl: String = cfg.getString("nats.url", "nats://127.0.0.1:4222")!!
    val natsUsername: String = cfg.getString("nats.username", "")!!
    val natsPassword: String = cfg.getString("nats.password", "")!!

    val group: String = cfg.getString("sync.group", "survival")!!
    val serverId: String =
        cfg.getString("sync.server-id", "")!!.ifBlank { defaultServerId }

    val heartbeatSeconds: Long = cfg.getLong("sync.heartbeat-seconds", 10L)
    val timeoutSeconds: Long = cfg.getLong("sync.timeout-seconds", 30L)

    val useDisplayName: Boolean = cfg.getBoolean("tablist.use-display-name", true)
    val showSkins: Boolean = cfg.getBoolean("tablist.show-skins", true)
    val syncLatency: Boolean = cfg.getBoolean("tablist.sync-latency", true)
    val syncSorting: Boolean = cfg.getBoolean("tablist.sync-sorting", true)

    val subject: String get() = "tabsync.$group"
}
