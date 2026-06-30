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
    
    // State tracking for safe cancellation
    @Volatile private var hasWarmedUp = false
    
    private class GenerationState {
        @Volatile var hasEmittedFirstToken = false
        @Volatile var isStopRequested = false
    }
    
    @Volatile private var currentGenerationState: GenerationState? = null

    init {
        loadConversations()
    }

    private fun loadConversations() {
        try {
            val savedJson = preferencesRepository.savedConversationsJson
            if (!savedJson.isNullOrBlank()) {
                val parsed = json.decodeFromString<List<Conversation>>(savedJson)
                
                // Clean up stranded empty AI bubbles and their dangling user prompts from previous sessions
                val cleaned = parsed.map { convo ->
                    convo.copy(
                        messages = cleanupStrandedMessages(convo.messages)
                    )
                }
                
                _conversations.value = cleaned
                _activeConversation.value = cleaned.maxByOrNull { it.updatedAt } ?: cleaned.firstOrNull()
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

    fun importChatFromMarkdown(markdownContent: String, activeModelId: String): String? {
        try {
            val lines = markdownContent.lines()
            var title = "Imported Chat"
            if (lines.isNotEmpty() && lines.first().startsWith("# ")) {
                title = lines.first().substring(2).trim()
            }
            
            val messages = mutableListOf<ChatMessage>()
            var currentRole: com.example.pocketaichat.data.model.MessageRole? = null
            var currentContent = StringBuilder()
            
            for (i in 1 until lines.size) {
                val line = lines[i]
                if (line.startsWith("**User**:")) {
                    if (currentRole != null) {
                        messages.add(
                            if (currentRole == com.example.pocketaichat.data.model.MessageRole.USER) 
                                ChatMessage.user(content = currentContent.toString().trim())
                            else 
                                ChatMessage.ai(content = currentContent.toString().trim())
                        )
                    }
                    currentRole = com.example.pocketaichat.data.model.MessageRole.USER
                    currentContent = StringBuilder()
                } else if (line.startsWith("**AI**:")) {
                    if (currentRole != null) {
                        messages.add(
                            if (currentRole == com.example.pocketaichat.data.model.MessageRole.USER) 
                                ChatMessage.user(content = currentContent.toString().trim())
                            else 
                                ChatMessage.ai(content = currentContent.toString().trim())
                        )
                    }
                    currentRole = com.example.pocketaichat.data.model.MessageRole.AI
                    currentContent = StringBuilder()
                } else {
                    if (currentRole != null) {
                        currentContent.append(line).append("\n")
                    }
                }
            }
            if (currentRole != null) {
                messages.add(
                    if (currentRole == com.example.pocketaichat.data.model.MessageRole.USER) 
                        ChatMessage.user(content = currentContent.toString().trim())
                    else 
                        ChatMessage.ai(content = currentContent.toString().trim())
                )
            }
            
            val conversation = Conversation.create(activeModelId).copy(
                title = title,
                messages = messages
            )
            
            _conversations.update { it + conversation }
            _activeConversation.value = conversation
            requestSaveConversations()
            return conversation.id
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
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

    fun rewindToMessage(
        conversationId: String, 
        aiMessageId: String, 
        inferenceEngine: LlmInferenceEngine? = null,
        clearHistoryNatively: Boolean = true
    ): String? {
        val currentConvos = _conversations.value
        val convo = currentConvos.find { it.id == conversationId } ?: return null
        val messages = convo.messages
        
        val aiMsgIndex = messages.indexOfFirst { it.id == aiMessageId }
        if (aiMsgIndex == -1) return null
        
        // Find the user message immediately preceding it
        val userMsgIndex = aiMsgIndex - 1
        if (userMsgIndex < 0 || messages[userMsgIndex].role != com.example.pocketaichat.data.model.MessageRole.USER) return null
        
        val userText = messages[userMsgIndex].content
        
        // Remove only the specific user message and its corresponding AI message
        val newMessages = messages.filterIndexed { index, _ -> 
            index != userMsgIndex && index != aiMsgIndex 
        }
        
        _conversations.update { list ->
            list.map { c ->
                if (c.id == conversationId) c.copy(messages = newMessages) else c
            }
        }
        if (_activeConversation.value?.id == conversationId) {
            _activeConversation.value = _conversations.value.find { it.id == conversationId }
        }
        requestSaveConversations()
        
        if (clearHistoryNatively) {
            inferenceEngine?.clearHistory(conversationId)
        }
        
        return userText
    }

    fun generateResponse(
        conversationId: String,
        text: String,
        inferenceEngine: LlmInferenceEngine,
        model: AiModel?,
        preferencesRepository: PreferencesRepository,
        onRewind: ((String) -> Unit)? = null
    ) {
        if (_isGenerating.value) return
        _isGenerating.value = true
        
        val state = GenerationState()
        currentGenerationState = state

        // Add user message
        val userMessage = ChatMessage.user(text)
        addMessage(conversationId, userMessage)

        // Add placeholder AI message
        val aiMessage = ChatMessage.ai(isStreaming = true)
        addMessage(conversationId, aiMessage)

        val oldJob = generationJob
        
        generationJob = repositoryScope.launch {
            // Synchronize: Wait for any previous background cancellation to completely finish!
            // This prevents concurrent JNI overlap if the user spams Send -> Stop -> Send.
            oldJob?.join()
            
            if (state.isStopRequested) {
                // User aggressively hit Stop while we were waiting in join(). Abort cleanly.
                return@launch
            }
            
            val fullResponse = StringBuilder()
            try {
                if (!inferenceEngine.isModelLoaded) {
                    val path = model?.localPath
                    if (path != null) {
                        inferenceEngine.loadModel(path, preferencesRepository.inferenceConfig)
                    } else {
                        throw IllegalStateException("No model loaded. Please download a model first.")
                    }
                }

                val currentMessages = _conversations.value.find { it.id == conversationId }?.messages ?: emptyList()
                
                var safeCancelTriggered = false
                inferenceEngine.generateResponse(conversationId, currentMessages).collect { token ->
                    state.hasEmittedFirstToken = true
                    hasWarmedUp = true
                    
                    if (state.isStopRequested) {
                        if (!safeCancelTriggered) {
                            safeCancelTriggered = true
                            inferenceEngine.cancelGeneration()
                        }
                        // Ignore this token and subsequent tokens while the C++ engine winds down natively!
                        // Do NOT throw CancellationException here because detaching the flow causes a SIGSEGV.
                        return@collect 
                    }
                    
                    fullResponse.append(token)
                    val updatedMsg = aiMessage.copy(
                        content = fullResponse.toString(),
                        isStreaming = true
                    )
                    updateLastMessage(conversationId, updatedMsg)
                }

                if (!state.isStopRequested) {
                    val finalMsg = aiMessage.copy(
                        content = fullResponse.toString(),
                        isStreaming = false
                    )
                    updateLastMessage(conversationId, finalMsg)
                }

            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) {
                    throw e // Propagate normal cancellation
                }
                
                if (!state.isStopRequested) {
                    val errorMsg = ChatMessage.error(
                        e.message ?: "Failed to generate response"
                    )
                    updateLastMessage(conversationId, errorMsg)
                }
            } finally {
                val isCurrentJob = (currentGenerationState === state)
                
                if (isCurrentJob) {
                    if (_isGenerating.value) {
                        _isGenerating.value = false
                    }
                }
                
                if (state.isStopRequested) {
                    // Safe to clear history now because the JNI loop is completely dead.
                    // Doing this in the background IO thread prevents Main Thread deadlocks.
                    inferenceEngine.clearHistory(conversationId)
                }
                
                // Only clean up stranded messages if no new generation has started!
                // Otherwise, we might accidentally nuke the new generation's placeholder bubble!
                if (isCurrentJob) {
                    _conversations.update { convos ->
                        convos.map { c ->
                            if (c.id == conversationId) {
                                c.copy(messages = cleanupStrandedMessages(c.messages))
                            } else c
                        }
                    }
                    if (_activeConversation.value?.id == conversationId) {
                        _activeConversation.value = _conversations.value.find { it.id == conversationId }
                    }
                }
                
                requestSaveConversations()
            }
        }
    }
    fun stopGeneration(
        conversationId: String,
        inferenceEngine: LlmInferenceEngine,
        onRewind: ((String) -> Unit)? = null
    ) {
        if (!_isGenerating.value) return
        
        // 1. EAGER UI UPDATE (Main Thread)
        _isGenerating.value = false 
        
        val currentConvos = _conversations.value
        val convo = currentConvos.find { it.id == conversationId }
        val aiMessage = convo?.messages?.lastOrNull { it.role == com.example.pocketaichat.data.model.MessageRole.AI }
        
        if (aiMessage != null) {
            val currentText = aiMessage.content
            if (currentText.isEmpty()) {
                val userText = rewindToMessage(
                    conversationId = conversationId, 
                    aiMessageId = aiMessage.id, 
                    inferenceEngine = inferenceEngine, 
                    clearHistoryNatively = false
                )
                if (userText != null) {
                    onRewind?.invoke(userText)
                }
            } else {
                val finalMsg = aiMessage.copy(
                    isStreaming = false
                )
                updateLastMessage(conversationId, finalMsg)
            }
        }
        
        // Set the stop flag so the Coroutine knows to safely abort the native engine and wind down.
        // We MUST NOT cancel the Kotlin Coroutine (generationJob?.cancel())! If we kill the Kotlin job,
        // it cannot `.join()` properly in the next generation, which leaves the native C++ engine 
        // running rampant in the background and causes a native deadlock (dead chat) when the user hits Send again.
        val state = currentGenerationState
        if (state != null) {
            state.isStopRequested = true
            
            // If the model is fully warmed up or already past its delicate initialization phase,
            // we can safely pull the plug on the native C++ engine immediately in the background.
            // Otherwise, we leave the C++ engine alone and let the Coroutine safely trigger the 
            // cancellation as soon as the first token arrives (to prevent SIGSEGV).
            if (hasWarmedUp || state.hasEmittedFirstToken) {
                repositoryScope.launch {
                    inferenceEngine.cancelGeneration()
                }
            }
        }
    }

    private fun cleanupStrandedMessages(messages: List<ChatMessage>): List<ChatMessage> {
        val result = mutableListOf<ChatMessage>()
        var i = 0
        while (i < messages.size) {
            val msg = messages[i]
            
            if (msg.role == com.example.pocketaichat.data.model.MessageRole.USER) {
                // Find if it has a valid, non-blank AI response directly following it
                var hasValidAiResponse = false
                if (i + 1 < messages.size) {
                    val nextMsg = messages[i + 1]
                    if (nextMsg.role == com.example.pocketaichat.data.model.MessageRole.AI && nextMsg.content.isNotBlank()) {
                        hasValidAiResponse = true
                    }
                }
                
                // If the user prompt is completely dangling or followed by a ghost/empty AI bubble, nuke it!
                if (!hasValidAiResponse) {
                    i++
                    continue
                }
            }
            
            // If it is an empty AI bubble (it shouldn't be added anyway based on above, but just to be fully safe), nuke it!
            if (msg.role == com.example.pocketaichat.data.model.MessageRole.AI && msg.content.isBlank()) {
                i++
                continue
            }
            
            result.add(msg)
            i++
        }
        return result
    }
}
