package dev.kubister11.tabsync.nats

import dev.kubister11.tabsync.config.PluginConfig
import dev.kubister11.tabsync.model.MessageType
import dev.kubister11.tabsync.model.PlayerEntry
import dev.kubister11.tabsync.model.SyncMessage
import dev.kubister11.messenger.MessagingService
import dev.kubister11.messenger.config.NatsConfiguration
import dev.kubister11.messenger.listener.MessageListener
import dev.kubister11.messenger.scope.MessageScope
import dev.kubister11.messenger.serialization.MessengerFory
import dev.kubister11.messenger.type.MessagingType
import java.util.UUID
import java.util.logging.Logger

class MessengerTransport(
    private val config: PluginConfig,
    private val logger: Logger,
    private val onMessage: (SyncMessage) -> Unit,
) {
    private companion object {
        const val CHANNEL = "roster"
    }

    private var service: MessagingService? = null

    fun start(): Boolean {
        val fory = MessengerFory.create(
            requireClassRegistration = false,
            classLoader = this.javaClass.classLoader,
        ) { f ->
            f.register(SyncMessage::class.java)
            f.register(PlayerEntry::class.java)
            f.register(MessageType::class.java)
            f.register(UUID::class.java)
        }

        val natsConfig = NatsConfiguration(
            url = this.config.natsUrl,
            username = this.config.natsUsername,
            password = this.config.natsPassword,
            channel = this.config.serverId,
            globalChannel = this.config.group,
            prefix = "tabsync",
        )

        val svc = MessagingService.create(MessagingType.NATS, fory, nats = natsConfig)
        if (!svc.connect()) {
            this.logger.severe("Could not connect to NATS at '${this.config.natsUrl}'.")
            return false
        }

        svc.registerMessageListener(
            CHANNEL,
            SyncMessage::class,
            object : MessageListener<SyncMessage> {
                override fun onMessage(packet: SyncMessage) {
                    if (packet.serverId == this@MessengerTransport.config.serverId) return
                    if (packet.group != this@MessengerTransport.config.group) return
                    this@MessengerTransport.onMessage(packet)
                }
            },
            MessageScope.GLOBAL,
        )

        this.service = svc
        this.logger.info("Connected to NATS on subject 'tabsync.${this.config.group}.$CHANNEL'.")
        return true
    }

    fun publish(message: SyncMessage) {
        try {
            this.service?.publish(CHANNEL, message, MessageScope.GLOBAL)
        } catch (t: Throwable) {
            this.logger.warning("Failed to publish message: ${t.message}")
        }
    }

    fun stop() {
        try {
            this.service?.close()
        } catch (_: Throwable) {
            // ignore during shutdown
        } finally {
            this.service = null
        }
    }
}
