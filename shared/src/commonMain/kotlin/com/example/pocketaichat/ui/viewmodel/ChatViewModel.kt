package com.example.pocketaichat.ui.viewmodel

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.example.pocketaichat.data.model.ChatMessage
import com.example.pocketaichat.data.model.AiModel
import com.example.pocketaichat.data.repository.ChatRepository
import com.example.pocketaichat.data.repository.ModelRepository
import com.example.pocketaichat.data.repository.PreferencesRepository
import com.example.pocketaichat.inference.LlmInferenceEngine
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val conversations: List<com.example.pocketaichat.data.model.Conversation> = emptyList(),
    val activeConversationId: String? = null,
    val exportMessage: String? = null,
    val isGenerating: Boolean = false,
    val inputText: String = "",
    val currentModel: AiModel? = null,
    val isModelLoaded: Boolean = false,
    val isLoadingModel: Boolean = false,
    val error: String? = null,
    val showModelSwitcher: Boolean = false
)

class ChatViewModel(
    private val chatRepository: ChatRepository,
    private val modelRepository: ModelRepository,
    private val preferencesRepository: PreferencesRepository,
    private val inferenceEngine: LlmInferenceEngine,
    private val fileExporter: com.example.pocketaichat.data.local.FileExporter
) : ScreenModel {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var conversationId: String? = null

    init {
        // Observe active model changes
        screenModelScope.launch {
            preferencesRepository.activeModelIdFlow.collectLatest { activeModelId ->
                val currentModel = _uiState.value.currentModel
                if (activeModelId != currentModel?.id) {
                    val newModel = activeModelId?.let { modelRepository.getModelById(it) }
                    _uiState.update { it.copy(currentModel = newModel) }
                    
                    if (newModel?.isDownloaded == true && newModel.localPath != null) {
                        // Load if engine is empty OR if we actually switched to a different model
                        if (!inferenceEngine.isModelLoaded || currentModel != null) {
                            loadModel(newModel)
                        }
                    }
                }
            }
        }

        // Create or restore conversation
        val activeConversation = chatRepository.activeConversation.value
        if (activeConversation != null) {
            conversationId = activeConversation.id
            _uiState.update { 
                it.copy(
                    messages = activeConversation.messages,
                    activeConversationId = activeConversation.id
                ) 
            }
        } else {
            val convo = chatRepository.createConversation(preferencesRepository.activeModelId ?: "")
            conversationId = convo.id
            _uiState.update { 
                it.copy(
                    activeConversationId = convo.id
                ) 
            }
        }

        // Observe conversations list
        screenModelScope.launch {
            chatRepository.conversations.collect { convos ->
                _uiState.update { it.copy(conversations = convos) }
            }
        }

        // Observe active conversation updates
        screenModelScope.launch {
            chatRepository.activeConversation.collect { convo ->
                if (convo != null) {
                    conversationId = convo.id
                    _uiState.update { 
                        it.copy(
                            messages = convo.messages,
                            activeConversationId = convo.id,
                            inputText = ""
                        ) 
                    }
                } else {
                    conversationId = null
                    _uiState.update { 
                        it.copy(
                            messages = emptyList(),
                            activeConversationId = null
                        ) 
                    }
                }
            }
        }
        
        // Observe generation state
        screenModelScope.launch {
            chatRepository.isGenerating.collect { isGen ->
                _uiState.update { it.copy(isGenerating = isGen) }
            }
        }
    }

    fun onInputChanged(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun sendMessage() {
        val text = _uiState.value.inputText.trim()
        if (text.isEmpty() || _uiState.value.isGenerating) return

        var convId = conversationId
        if (convId == null) {
            val activeModelId = preferencesRepository.activeModelId
            val newConvo = chatRepository.createConversation(activeModelId ?: "")
            convId = newConvo.id
            conversationId = convId
        }
        
        _uiState.update { it.copy(inputText = "", error = null) }
        
        chatRepository.generateResponse(
            conversationId = convId,
            text = text,
            inferenceEngine = inferenceEngine,
            model = _uiState.value.currentModel,
            preferencesRepository = preferencesRepository,
            onRewind = { userText ->
                _uiState.update { it.copy(inputText = userText) }
            }
        )
    }

    fun stopGeneration() {
        val currentConvoId = conversationId ?: return
        chatRepository.stopGeneration(
            conversationId = currentConvoId, 
            inferenceEngine = inferenceEngine,
            onRewind = { userText ->
                _uiState.update { it.copy(inputText = userText) }
            }
        )
    }

    fun clearChat() {
        conversationId?.let { chatRepository.clearConversation(it, inferenceEngine) }
    }

    fun createNewChat() {
        val activeModelId = preferencesRepository.activeModelId
        chatRepository.createConversation(activeModelId ?: "")
    }

    fun switchChat(newConversationId: String) {
        if (newConversationId != conversationId) {
            chatRepository.setActiveConversation(newConversationId)
        }
    }

    fun deleteChat(targetConversationId: String) {
        chatRepository.deleteConversation(targetConversationId, inferenceEngine)
    }

    fun modifyMessage(aiMessageId: String) {
        val currentConvoId = conversationId ?: return
        
        val isCurrentlyGenerating = chatRepository.isGenerating.value
        if (isCurrentlyGenerating) {
            stopGeneration()
        }
        
        // If we were generating, stopGeneration() already scheduled a safe background native clearHistory.
        // Doing it synchronously here would cause a SIGSEGV race condition!
        val shouldClearNatively = !isCurrentlyGenerating
        
        val userText = chatRepository.rewindToMessage(
            conversationId = currentConvoId, 
            aiMessageId = aiMessageId, 
            inferenceEngine = inferenceEngine,
            clearHistoryNatively = shouldClearNatively
        )
        
        if (userText != null) {
            _uiState.update { it.copy(inputText = userText) }
        }
    }

    fun exportCurrentChat() {
        val convoId = conversationId ?: return
        val currentConvo = _uiState.value.conversations.find { it.id == convoId } ?: return
        
        val markdownContent = buildString {
            append("# ${currentConvo.title}\n\n")
            for (msg in currentConvo.messages) {
                if (msg.role == com.example.pocketaichat.data.model.MessageRole.AI && msg.content.isBlank()) continue
                
                val roleName = if (msg.role == com.example.pocketaichat.data.model.MessageRole.USER) "User" else "AI"
                append("**$roleName**:\n${msg.content}\n\n")
            }
        }
        
        val timestamp = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        val filename = "PocketAiChat_${timestamp}.md"
        
        val success = fileExporter.exportMarkdown(filename, markdownContent)
        if (success) {
            showSnackbarMessage("Chat exported as $filename successfully")
        } else {
            showSnackbarMessage("Failed to export chat")
        }
    }

    fun importChat(markdownContent: String) {
        screenModelScope.launch {
            kotlinx.coroutines.delay(100)
            val currentModelId = _uiState.value.currentModel?.id ?: preferencesRepository.activeModelId ?: "unknown"
            val importedConvoId = chatRepository.importChatFromMarkdown(markdownContent, currentModelId)
            if (importedConvoId != null) {
                val convo = chatRepository.conversations.value.find { it.id == importedConvoId }
                if (convo != null) {
                    conversationId = convo.id
                    _uiState.update { 
                        it.copy(
                            messages = convo.messages,
                            activeConversationId = convo.id,
                            inputText = ""
                        ) 
                    }
                }
                switchChat(importedConvoId)
            }
        }
    }

    fun showSnackbarMessage(message: String) {
        _uiState.update { it.copy(exportMessage = message) }
        screenModelScope.launch {
            kotlinx.coroutines.delay(3000)
            dismissSnackbarMessage()
        }
    }

    fun dismissSnackbarMessage() {
        _uiState.update { it.copy(exportMessage = null) }
    }

    fun toggleModelSwitcher() {
        _uiState.update { it.copy(showModelSwitcher = !it.showModelSwitcher) }
    }

    fun switchModel(model: AiModel) {
        _uiState.update {
            it.copy(
                currentModel = model,
                showModelSwitcher = false,
                isModelLoaded = false
            )
        }
        preferencesRepository.activeModelId = model.id

        if (model.isDownloaded && model.localPath != null) {
            loadModel(model)
        }
    }

    private fun loadModel(model: AiModel) {
        screenModelScope.launch {
            _uiState.update { it.copy(isLoadingModel = true, error = null) }
            try {
                inferenceEngine.unloadModel()
                inferenceEngine.loadModel(
                    model.localPath!!,
                    preferencesRepository.inferenceConfig.copy(
                        architecture = model.architecture
                    )
                )
                _uiState.update { it.copy(isModelLoaded = true, isLoadingModel = false) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingModel = false,
                        error = "Failed to load model: ${e.message}"
                    )
                }
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }

    override fun onDispose() {
        // Generation is now managed by ChatRepository so it survives screen changes
    }
}
