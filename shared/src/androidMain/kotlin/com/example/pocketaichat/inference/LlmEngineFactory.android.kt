package com.example.pocketaichat.inference


actual class LlmEngineFactory() {
    actual fun create(): LlmInferenceEngine = AndroidLlmEngine()
}
