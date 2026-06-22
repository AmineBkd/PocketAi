package com.example.pocketaichat.data.repository

import com.example.pocketaichat.data.model.ChatMessage
import com.example.pocketaichat.data.model.Conversation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class ChatRepository {

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _activeConversation = MutableStateFlow<Conversation?>(null)
    val activeConversation: StateFlow<Conversation?> = _activeConversation.asStateFlow()

    fun createConversation(modelId: String): Conversation {
        val conversation = Conversation.create(modelId)
        _conversations.update { it + conversation }
        _activeConversation.value = conversation
        return conversation
    }

    fun setActiveConversation(conversationId: String) {
        _activeConversation.value = _conversations.value.find { it.id == conversationId }
    }

    fun addMessage(conversationId: String, message: ChatMessage) {
        _conversations.update { convos ->
            convos.map { convo ->
                if (convo.id == conversationId) {
                    val updatedConvo = convo.copy(
                        messages = convo.messages + message,
                        title = if (convo.messages.isEmpty() && message.role == com.example.pocketaichat.data.model.MessageRole.USER) {
                            message.content.take(40) + if (message.content.length > 40) "..." else ""
                        } else {
                            convo.title
                        }
                    )
                    // Also update active conversation if it matches
                    if (_activeConversation.value?.id == conversationId) {
                        _activeConversation.value = updatedConvo
                    }
                    updatedConvo
                } else {
                    convo
                }
            }
        }
    }

    fun updateLastMessage(conversationId: String, updatedMessage: ChatMessage) {
        _conversations.update { convos ->
            convos.map { convo ->
                if (convo.id == conversationId) {
                    val messages = convo.messages.toMutableList()
                    if (messages.isNotEmpty()) {
                        messages[messages.lastIndex] = updatedMessage
                    }
                    val updatedConvo = convo.copy(messages = messages)
                    if (_activeConversation.value?.id == conversationId) {
                        _activeConversation.value = updatedConvo
                    }
                    updatedConvo
                } else {
                    convo
                }
            }
        }
    }

    fun clearConversation(conversationId: String) {
        _conversations.update { convos ->
            convos.map { convo ->
                if (convo.id == conversationId) {
                    val cleared = convo.copy(messages = emptyList(), title = "New Chat")
                    if (_activeConversation.value?.id == conversationId) {
                        _activeConversation.value = cleared
                    }
                    cleared
                } else {
                    convo
                }
            }
        }
    }

    fun deleteConversation(conversationId: String) {
        _conversations.update { it.filter { c -> c.id != conversationId } }
        if (_activeConversation.value?.id == conversationId) {
            _activeConversation.value = _conversations.value.firstOrNull()
        }
    }
}
