package dev.kubister11.tabsync.model

import java.util.UUID


data class PlayerEntry(
    val uuid: UUID,
    val name: String,
    val displayJson: String?,
    val skinValue: String?,
    val skinSignature: String?,
    val latency: Int,
    val gameMode: String,
    val teamName: String? = null,
) {
    fun visualFingerprint(): String =
        "$name|$displayJson|$skinValue|$latency|$gameMode|$teamName"
}

enum class MessageType {
    FULL,
    ADD,
    REMOVE,
    HELLO,
    BYE,
}

data class SyncMessage(
    val type: MessageType,
    val serverId: String,
    val group: String,
    val timestamp: Long,
    val players: List<PlayerEntry> = emptyList(),
)
