package dev.kubister11.tabsync.command

import dev.kubister11.tabsync.TabSyncPlugin
import dev.rollczi.litecommands.annotations.command.Command
import dev.rollczi.litecommands.annotations.context.Sender
import dev.rollczi.litecommands.annotations.execute.Execute
import dev.rollczi.litecommands.annotations.permission.Permission
import org.bukkit.command.CommandSender

@Command(name = "tabsync")
@Permission("tabsync.admin")
class TabSyncCommand(private val plugin: TabSyncPlugin) {

    @Execute(name = "status")
    fun status(@Sender sender: CommandSender) {
        sender.sendMessage("§a[TAB-Sync] ${this.plugin.statusLine()}")
    }

    @Execute(name = "reload")
    fun reload(@Sender sender: CommandSender) {
        this.plugin.performReload(sender)
    }
}
