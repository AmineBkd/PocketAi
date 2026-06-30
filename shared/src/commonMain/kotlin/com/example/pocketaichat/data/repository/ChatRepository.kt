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
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString

class ChatRepository(
    private val preferencesRepository: PreferencesRepository,
    private val json: Json
) {

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _activeConversation = MutableStateFlow<Conversation?>(null)
    val activeConversation: StateFlow<Conversation?> = _activeConversation.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var generationJob: Job? = null
    private var saveJob: Job? = null

    init {
        loadConversations()
    }

    private fun loadConversations() {
        try {
            val savedJson = preferencesRepository.savedConversationsJson
            if (!savedJson.isNullOrBlank()) {
                val parsed = json.decodeFromString<List<Conversation>>(savedJson)
                _conversations.value = parsed
                _activeConversation.value = parsed.maxByOrNull { it.updatedAt } ?: parsed.firstOrNull()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // If parsing fails, reset
            preferencesRepository.savedConversationsJson = null
        }
    }

    private fun requestSaveConversations() {
        saveJob?.cancel()
        saveJob = repositoryScope.launch {
            kotlinx.coroutines.delay(500) // Debounce for 500ms
            saveConversations()
        }
    }

    private fun saveConversations() {
        try {
            val currentConvos = _conversations.value
            if (currentConvos.isEmpty()) {
                preferencesRepository.savedConversationsJson = null
            } else {
                val encoded = json.encodeToString(currentConvos)
                preferencesRepository.savedConversationsJson = encoded
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun createConversation(modelId: String): Conversation {
        val conversation = Conversation.create(modelId)
        _conversations.update { it + conversation }
        _activeConversation.value = conversation
        requestSaveConversations()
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
        requestSaveConversations()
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
        requestSaveConversations()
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
        requestSaveConversations()
        inferenceEngine?.clearHistory(conversationId)
    }

    fun deleteConversation(conversationId: String, inferenceEngine: LlmInferenceEngine? = null) {
        _conversations.update { it.filter { c -> c.id != conversationId } }
        if (_activeConversation.value?.id == conversationId) {
            _activeConversation.value = _conversations.value.firstOrNull()
        }
        requestSaveConversations()
        inferenceEngine?.clearHistory(conversationId)
    }

    fun rewindToMessage(conversationId: String, aiMessageId: String, inferenceEngine: LlmInferenceEngine? = null): String? {
        val currentConvos = _conversations.value
        val convo = currentConvos.find { it.id == conversationId } ?: return null
        val messages = convo.messages
        
        val aiMsgIndex = messages.indexOfFirst { it.id == aiMessageId }
        if (aiMsgIndex == -1) return null
        
        // Find the user message immediately preceding it
        val userMsgIndex = aiMsgIndex - 1
        if (userMsgIndex < 0 || messages[userMsgIndex].role != com.example.pocketaichat.data.model.MessageRole.USER) return null
        
        val userText = messages[userMsgIndex].content
        
        // Keep everything before the user message
        val newMessages = messages.take(userMsgIndex)
        
        _conversations.update { list ->
            list.map { c ->
                if (c.id == conversationId) c.copy(messages = newMessages) else c
            }
        }
        if (_activeConversation.value?.id == conversationId) {
            _activeConversation.value = _conversations.value.find { it.id == conversationId }
        }
        requestSaveConversations()
        
        inferenceEngine?.clearHistory(conversationId)
        
        return userText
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
                    val path = model?.localPath
                    if (path != null) {
                        inferenceEngine.loadModel(path, preferencesRepository.inferenceConfig)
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
                requestSaveConversations()
            }
        }
    }

    fun stopGeneration(inferenceEngine: LlmInferenceEngine) {
        generationJob?.cancel()
        inferenceEngine.cancelGeneration()
        _isGenerating.value = false
    }
}
