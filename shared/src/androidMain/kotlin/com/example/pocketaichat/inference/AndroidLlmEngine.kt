package com.example.pocketaichat.inference

import android.content.Context
import com.example.pocketaichat.data.model.InferenceConfig
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AndroidLlmEngine(private val context: Context) : LlmInferenceEngine {

    private var llmInference: LlmInference? = null
    private var isGenerating = false

    override val isModelLoaded: Boolean
        get() = llmInference != null

    override suspend fun loadModel(modelPath: String, config: InferenceConfig) {
        withContext(Dispatchers.IO) {
            // Unload existing model first
            llmInference?.close()
            llmInference = null

            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(modelPath)
                .setMaxTokens(config.maxTokens)
                .setMaxTopK(config.topK)
                .build()

            llmInference = LlmInference.createFromOptions(context, options)
        }
    }

    override fun generateResponse(prompt: String): Flow<String> = callbackFlow {
        val engine = llmInference
            ?: throw IllegalStateException("Model not loaded. Call loadModel() first.")

        isGenerating = true

        val future = engine.generateResponseAsync(prompt) { partialResult, done ->
            if (isGenerating) {
                partialResult?.let { trySend(it) }
                if (done) {
                    isGenerating = false
                    close()
                }
            }
        }
        
        future.addListener(
            {
                try {
                    future.get()
                } catch (e: Exception) {
                    isGenerating = false
                    close(e)
                }
            },
            { it.run() }
        )

        awaitClose {
            isGenerating = false
        }
    }

    override suspend fun generateResponseComplete(prompt: String): String {
        val engine = llmInference
            ?: throw IllegalStateException("Model not loaded. Call loadModel() first.")

        return withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                try {
                    val response = engine.generateResponse(prompt)
                    continuation.resume(response)
                } catch (e: Exception) {
                    continuation.resumeWithException(e)
                }
            }
        }
    }

    override fun cancelGeneration() {
        isGenerating = false
    }

    override suspend fun unloadModel() {
        withContext(Dispatchers.IO) {
            llmInference?.close()
            llmInference = null
        }
    }
}
