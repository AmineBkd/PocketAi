package com.example.pocketaichat.data.model

import kotlinx.serialization.Serializable

@Serializable
data class InferenceConfig(
    val maxTokens: Int = 1024,
    val temperature: Float = 0.8f,
    val topK: Int = 40,
    val topP: Float = 0.95f,
    val randomSeed: Int = 0,
    val architecture: String = "gemma2"
)
