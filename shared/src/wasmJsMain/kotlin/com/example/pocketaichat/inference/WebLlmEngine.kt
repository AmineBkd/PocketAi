package com.example.pocketaichat.inference

import com.example.pocketaichat.data.model.InferenceConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class WebLlmEngine : LlmInferenceEngine {
    private var modelLoaded = false

    override val isModelLoaded: Boolean
        get() = modelLoaded

    override suspend fun loadModel(modelPath: String, config: InferenceConfig) {
        modelLoaded = true
    }

    override fun generateResponse(prompt: String): Flow<String> = flow {
        emit("WasmJs inference is not yet implemented.")
    }

    override suspend fun generateResponseComplete(prompt: String): String {
        return "WasmJs inference is not yet implemented."
    }

    override fun cancelGeneration() {}

    override suspend fun unloadModel() {
        modelLoaded = false
    }
}
