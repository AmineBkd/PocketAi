package com.example.pocketaichat.data.repository

import com.example.pocketaichat.data.model.ChatMessage
import com.example.pocketaichat.data.model.Conversation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.example.pocketaichat.inference.LlmInferenceEngine
import com.example.pocketaichat.data.model.AiModel

class ChatRepository {

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _activeConversation = MutableStateFlow<Conversation?>(null)
    val activeConversation: StateFlow<Conversation?> = _activeConversation.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var generationJob: Job? = null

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

    fun clearConversation(conversationId: String, inferenceEngine: LlmInferenceEngine? = null) {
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
        inferenceEngine?.clearHistory(conversationId)
    }

    fun deleteConversation(conversationId: String, inferenceEngine: LlmInferenceEngine? = null) {
        _conversations.update { it.filter { c -> c.id != conversationId } }
        if (_activeConversation.value?.id == conversationId) {
            _activeConversation.value = _conversations.value.firstOrNull()
        }
        inferenceEngine?.clearHistory(conversationId)
    }

    fun generateResponse(
        conversationId: String,
        text: String,
        inferenceEngine: LlmInferenceEngine,
        model: AiModel?,
        preferencesRepository: PreferencesRepository
    ) {
        if (_isGenerating.value) return
        _isGenerating.value = true

        // Add user message
        val userMessage = ChatMessage.user(text)
        addMessage(conversationId, userMessage)

        // Add placeholder AI message
        val aiMessage = ChatMessage.ai(isStreaming = true)
        addMessage(conversationId, aiMessage)

        generationJob = repositoryScope.launch {
            try {
                if (!inferenceEngine.isModelLoaded) {
                    if (model?.localPath != null) {
                        inferenceEngine.loadModel(model.localPath!!, preferencesRepository.inferenceConfig)
                    } else {
                        throw IllegalStateException("No model loaded. Please download a model first.")
                    }
                }

                val fullResponse = StringBuilder()
                val currentMessages = _conversations.value.find { it.id == conversationId }?.messages ?: emptyList()
                
                inferenceEngine.generateResponse(conversationId, currentMessages).collect { token ->
                    fullResponse.append(token)
                    val updatedMsg = aiMessage.copy(
                        content = fullResponse.toString(),
                        isStreaming = true
                    )
                    updateLastMessage(conversationId, updatedMsg)
                }

                // Mark streaming complete
                val finalMsg = aiMessage.copy(
                    content = fullResponse.toString(),
                    isStreaming = false
                )
                updateLastMessage(conversationId, finalMsg)

            } catch (e: Exception) {
                val errorMsg = ChatMessage.error(
                    e.message ?: "Failed to generate response"
                )
                updateLastMessage(conversationId, errorMsg)
            } finally {
                _isGenerating.value = false
            }
        }
    }

    fun stopGeneration(inferenceEngine: LlmInferenceEngine) {
        generationJob?.cancel()
        inferenceEngine.cancelGeneration()
        _isGenerating.value = false
    }
}
