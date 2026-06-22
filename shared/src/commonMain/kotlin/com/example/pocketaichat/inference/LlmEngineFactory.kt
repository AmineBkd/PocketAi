package com.example.pocketaichat.inference

/**
 * Factory for creating platform-specific LlmInferenceEngine instances.
 * Implemented via expect/actual for each target platform.
 */
expect class LlmEngineFactory {
    fun create(): LlmInferenceEngine
}
