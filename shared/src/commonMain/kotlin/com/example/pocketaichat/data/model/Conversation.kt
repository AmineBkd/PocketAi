package com.example.pocketaichat.data.model

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

@Serializable
data class Conversation(
    val id: String,
    val title: String = "New Chat",
    val messages: List<ChatMessage> = emptyList(),
    val modelId: String = "",
    val createdAt: Instant = Clock.System.now(),
    val updatedAt: Instant = Clock.System.now()
) {
    val lastMessage: ChatMessage?
        get() = messages.lastOrNull()

    val messageCount: Int
        get() = messages.size

    companion object {
        fun create(modelId: String): Conversation = Conversation(
            id = Clock.System.now().toEpochMilliseconds().toString() +
                    "_" + (0..99999).random().toString(),
            modelId = modelId
        )
    }
}
