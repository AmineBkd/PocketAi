package com.example.pocketaichat.data.model

import kotlinx.serialization.Serializable

@Serializable
data class AiModel(
    val id: String,
    val name: String,
    val description: String,
    val sizeBytes: Long,
    val downloadUrl: String,
    val quantization: String = "INT4",
    val recommended: Boolean = false,
    val minRamGb: Int = 4,
    val architecture: String = "gemma",
    val fileExtension: String = "task",
    // Local state (not from catalog)
    val isDownloaded: Boolean = false,
    val localPath: String? = null,
    val downloadedSizeBytes: Long = 0L
) {
    val formattedSize: String
        get() {
            val gb = sizeBytes / 1_000_000_000.0
            return if (gb >= 1.0) {
                "%.1f GB".format(gb)
            } else {
                val mb = sizeBytes / 1_000_000.0
                "%.0f MB".format(mb)
            }
        }

    val displayQuantization: String
        get() = when (quantization.uppercase()) {
            "INT4" -> "4-bit"
            "INT8" -> "8-bit"
            "FP16" -> "16-bit"
            else -> quantization
        }
}
