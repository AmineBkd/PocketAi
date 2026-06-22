package com.example.pocketaichat.ui.viewmodel

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.example.pocketaichat.data.model.ChatMessage
import com.example.pocketaichat.data.model.AiModel
import com.example.pocketaichat.data.repository.ChatRepository
import com.example.pocketaichat.data.repository.ModelRepository
import com.example.pocketaichat.data.repository.PreferencesRepository
import com.example.pocketaichat.inference.LlmInferenceEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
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
    private val inferenceEngine: LlmInferenceEngine
) : ScreenModel {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var generationJob: Job? = null
    private var conversationId: String? = null

    init {
        // Load active model info
        val activeModelId = preferencesRepository.activeModelId
        if (activeModelId != null) {
            val model = modelRepository.getModelById(activeModelId)
            _uiState.update { it.copy(currentModel = model) }
            if (model?.isDownloaded == true && model.localPath != null) {
                loadModel(model)
            }
        }

        // Create or restore conversation
        val activeConversation = chatRepository.activeConversation.value
        if (activeConversation != null) {
            conversationId = activeConversation.id
            _uiState.update { it.copy(messages = activeConversation.messages) }
        } else {
            val convo = chatRepository.createConversation(activeModelId ?: "")
            conversationId = convo.id
        }

        // Observe conversation updates
        screenModelScope.launch {
            chatRepository.activeConversation.collect { convo ->
                if (convo != null && convo.id == conversationId) {
                    _uiState.update { it.copy(messages = convo.messages) }
                }
            }
        }
    }

    fun onInputChanged(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun sendMessage() {
        val text = _uiState.value.inputText.trim()
        if (text.isEmpty() || _uiState.value.isGenerating) return

        val convId = conversationId ?: return

        // Add user message
        val userMessage = ChatMessage.user(text)
        chatRepository.addMessage(convId, userMessage)
        _uiState.update { it.copy(inputText = "", isGenerating = true, error = null) }

        // Add placeholder AI message
        val aiMessage = ChatMessage.ai(isStreaming = true)
        chatRepository.addMessage(convId, aiMessage)

        // Generate response
        generationJob = screenModelScope.launch {
            try {
                if (!inferenceEngine.isModelLoaded) {
                    val model = _uiState.value.currentModel
                    if (model?.localPath != null) {
                        inferenceEngine.loadModel(model.localPath!!, preferencesRepository.inferenceConfig)
                    } else {
                        throw IllegalStateException("No model loaded. Please download a model first.")
                    }
                }

                val fullResponse = StringBuilder()
                inferenceEngine.generateResponse(text).collect { token ->
                    fullResponse.append(token)
                    val updatedMsg = aiMessage.copy(
                        content = fullResponse.toString(),
                        isStreaming = true
                    )
                    chatRepository.updateLastMessage(convId, updatedMsg)
                }

                // Mark streaming complete
                val finalMsg = aiMessage.copy(
                    content = fullResponse.toString(),
                    isStreaming = false
                )
                chatRepository.updateLastMessage(convId, finalMsg)

            } catch (e: Exception) {
                val errorMsg = ChatMessage.error(
                    e.message ?: "Failed to generate response"
                )
                chatRepository.updateLastMessage(convId, errorMsg)
            } finally {
                _uiState.update { it.copy(isGenerating = false) }
            }
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        inferenceEngine.cancelGeneration()
        _uiState.update { it.copy(isGenerating = false) }
    }

    fun clearChat() {
        conversationId?.let { chatRepository.clearConversation(it) }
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
                    preferencesRepository.inferenceConfig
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
        generationJob?.cancel()
    }
}
