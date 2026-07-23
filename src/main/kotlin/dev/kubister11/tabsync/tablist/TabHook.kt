package dev.kubister11.tabsync.tablist

import me.neznamy.tab.api.TabAPI
import org.bukkit.Bukkit
import org.bukkit.entity.Player

object TabHook {

    private val present: Boolean by lazy {
        Bukkit.getPluginManager().getPlugin("TAB") != null
    }

    fun teamName(player: Player): String? {
        if (!this.present) return null
        return runCatching {
            val api = TabAPI.getInstance()
            val tabPlayer = api.getPlayer(player.uniqueId) ?: return null
            api.sortingManager?.getOriginalTeamName(tabPlayer)
        }.getOrNull()
    }
}
