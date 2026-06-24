package com.example.pocketaichat.inference

import com.example.pocketaichat.data.model.InferenceConfig
import com.example.pocketaichat.data.model.ChatMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class WebLlmEngine : LlmInferenceEngine {
    private var modelLoaded = false

    override val isModelLoaded: Boolean
        get() = modelLoaded

    override suspend fun loadModel(modelPath: String, config: InferenceConfig) {
        modelLoaded = true
    }

    override fun generateResponse(conversationId: String, messages: List<ChatMessage>): Flow<String> = flow {
        emit("WasmJs inference is not yet implemented.")
    }

    override suspend fun generateResponseComplete(conversationId: String, messages: List<ChatMessage>): String {
        return "WasmJs inference is not yet implemented."
    }

    override fun clearHistory(conversationId: String) {}

    override fun cancelGeneration() {}

    override suspend fun unloadModel() {
        modelLoaded = false
    }
}
