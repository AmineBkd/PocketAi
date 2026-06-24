package com.example.pocketaichat.inference

import com.example.pocketaichat.data.model.InferenceConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Web LLM inference engine.
 * TODO: Integrate with @mediapipe/tasks-genai via JS interop.
 * Requires WebGPU-capable browser (Chrome 113+).
 */
class WebLlmEngine : LlmInferenceEngine {

    private var modelLoaded = false

    override val isModelLoaded: Boolean
        get() = modelLoaded

    override suspend fun loadModel(modelPath: String, config: InferenceConfig) {
        // TODO: Call JS bridge to initialize MediaPipe web LLM
        // js("mediaPipeBridge.loadModel(modelPath)")
        modelLoaded = true
    }

    override fun generateResponse(conversationId: String, prompt: String): Flow<String> = flow {
        if (!modelLoaded) {
            throw IllegalStateException("Model not loaded. Call loadModel() first.")
        }
        // TODO: Replace with actual JS interop to MediaPipe web inference
        emit("Web inference requires WebGPU. Implementation pending.")
    }

    override suspend fun generateResponseComplete(conversationId: String, prompt: String): String {
        if (!modelLoaded) {
            throw IllegalStateException("Model not loaded. Call loadModel() first.")
        }
        return "Web inference requires WebGPU. Implementation pending."
    }

    override fun clearHistory(conversationId: String) {
        // TODO: Clear via JS bridge
    }

    override fun cancelGeneration() {
        // TODO: Cancel via JS bridge
    }

    override suspend fun unloadModel() {
        modelLoaded = false
    }
}
