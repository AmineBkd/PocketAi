package com.example.pocketaichat.inference

import android.content.Context

actual class LlmEngineFactory(private val context: Context) {
    actual fun create(): LlmInferenceEngine = AndroidLlmEngine(context)
}
