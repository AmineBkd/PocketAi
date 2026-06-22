package com.example.pocketaichat.data.model

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

@Serializable
enum class MessageRole {
    USER,
    AI,
    SYSTEM
}

@Serializable
data class ChatMessage(
    val id: String,
    val role: MessageRole,
    val content: String,
    val timestamp: Instant = Clock.System.now(),
    val isStreaming: Boolean = false,
    val isError: Boolean = false
) {
    companion object {
        fun user(content: String): ChatMessage = ChatMessage(
            id = generateId(),
            role = MessageRole.USER,
            content = content
        )

        fun ai(content: String = "", isStreaming: Boolean = false): ChatMessage = ChatMessage(
            id = generateId(),
            role = MessageRole.AI,
            content = content,
            isStreaming = isStreaming
        )

        fun error(message: String): ChatMessage = ChatMessage(
            id = generateId(),
            role = MessageRole.AI,
            content = message,
            isError = true
        )

        private fun generateId(): String {
            return Clock.System.now().toEpochMilliseconds().toString() +
                    "_" + (0..99999).random().toString()
        }
    }
}
