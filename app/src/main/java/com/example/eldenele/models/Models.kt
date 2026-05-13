package com.example.eldenele.models

import java.util.UUID

enum class ConnectionStatus { CONNECTING, CONNECTED, DISCONNECTED }

data class MessageData(
    val messageId: String = UUID.randomUUID().toString(),
    val type: String,
    val targetId: String,
    val senderId: String,
    val senderName: String,
    val content: String,
    var isSent: Boolean = true,
    var isRead: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class DeviceInfo(
    val id: String,
    val name: String
)