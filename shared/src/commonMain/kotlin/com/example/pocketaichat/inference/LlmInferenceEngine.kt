package com.example.pocketaichat.inference

import com.example.pocketaichat.data.model.InferenceConfig
import kotlinx.coroutines.flow.Flow

/**
 * Platform-agnostic interface for LLM inference operations.
 * Each platform provides its own actual implementation using the
 * appropriate native SDK (LiteRT-LM on Android, etc.).
 */
interface LlmInferenceEngine {

    /** Whether a model is currently loaded and ready for inference. */
    val isModelLoaded: Boolean

    /** Load a model from the given file path. Suspends until ready. */
    suspend fun loadModel(modelPath: String, config: InferenceConfig = InferenceConfig())

    /**
     * Generate a response to the given prompt within a specific conversation context.
     * Returns a Flow that emits partial tokens as they're generated (streaming).
     */
    fun generateResponse(conversationId: String, prompt: String): Flow<String>

    /**
     * Generate a complete response (non-streaming) within a specific conversation context.
     * Useful for simpler use cases.
     */
    suspend fun generateResponseComplete(conversationId: String, prompt: String): String

    /** Clear the chat history for the given conversation ID. */
    fun clearHistory(conversationId: String)

    /** Cancel any in-progress generation. */
    fun cancelGeneration()

    /** Unload the current model and free resources. */
    suspend fun unloadModel()
}
