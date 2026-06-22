package com.example.pocketaichat.data.repository

import com.example.pocketaichat.data.model.AiModel
import com.example.pocketaichat.data.model.DownloadState
import com.example.pocketaichat.data.local.PlatformStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

class ModelRepository(
    private val platformStorage: PlatformStorage
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val _catalogModels = MutableStateFlow<List<AiModel>>(emptyList())
    val catalogModels: StateFlow<List<AiModel>> = _catalogModels.asStateFlow()

    private val _downloadedModels = MutableStateFlow<List<AiModel>>(emptyList())
    val downloadedModels: StateFlow<List<AiModel>> = _downloadedModels.asStateFlow()

    private val _downloadStates = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, DownloadState>> = _downloadStates.asStateFlow()

    init {
        loadBuiltInCatalog()
        refreshDownloadedModels()
    }

    private fun loadBuiltInCatalog() {
        // Built-in catalog of MediaPipe-compatible models
        val catalog = listOf(
            AiModel(
                id = "gemma-2b-it-gpu-int4",
                name = "Gemma 2B",
                description = "Google's lightweight 2B parameter model, optimized for instruction following. Great balance of speed and quality.",
                sizeBytes = 1_350_000_000L,
                downloadUrl = "https://huggingface.co/alexdlov/gemma-2b-it-gpu-int4.bin/resolve/main/gemma-2b-it-gpu-int4.bin",
                quantization = "INT4",
                recommended = true,
                minRamGb = 4,
                architecture = "gemma"
            ),
            AiModel(
                id = "gemma-2b-it-gpu-int8",
                name = "Gemma 2B (HQ)",
                description = "Higher precision Gemma variant. (Note: Official URL is gated. Please manually download from Kaggle or HuggingFace)",
                sizeBytes = 2_500_000_000L,
                downloadUrl = "https://storage.googleapis.com/mediapipe-models/llm_inference/gemma_2b_it_gpu_int8/float32/latest/gemma-2b-it-gpu-int8.bin",
                quantization = "INT8",
                recommended = false,
                minRamGb = 6,
                architecture = "gemma"
            ),
            AiModel(
                id = "gemma-3-1b-it-int4",
                name = "Gemma 3 1B",
                description = "Newest Gemma 3 generation, ultra-compact 1B model. (Note: Official URL is gated. Please manually download from Kaggle or HuggingFace)",
                sizeBytes = 780_000_000L,
                downloadUrl = "https://storage.googleapis.com/mediapipe-models/llm_inference/gemma3_1b_it_int4/float32/latest/gemma3-1b-it-int4.task",
                quantization = "INT4",
                recommended = false,
                minRamGb = 3,
                architecture = "gemma3"
            )
        )
        _catalogModels.value = catalog
    }

    fun refreshDownloadedModels() {
        val modelsDir = platformStorage.getModelsDirectory()
        val downloaded = _catalogModels.value.map { model ->
            val expectedPath = "$modelsDir/${model.id}.task"
            if (platformStorage.fileExists(expectedPath)) {
                model.copy(
                    isDownloaded = true,
                    localPath = expectedPath,
                    downloadedSizeBytes = platformStorage.getFileSize(expectedPath)
                )
            } else {
                model.copy(isDownloaded = false, localPath = null)
            }
        }.filter { it.isDownloaded }

        _downloadedModels.value = downloaded

        // Update catalog models with download status
        _catalogModels.value = _catalogModels.value.map { catalogModel ->
            val downloaded2 = downloaded.find { it.id == catalogModel.id }
            if (downloaded2 != null) {
                catalogModel.copy(
                    isDownloaded = true,
                    localPath = downloaded2.localPath,
                    downloadedSizeBytes = downloaded2.downloadedSizeBytes
                )
            } else {
                catalogModel.copy(isDownloaded = false, localPath = null)
            }
        }
    }

    fun updateDownloadState(modelId: String, state: DownloadState) {
        _downloadStates.value = _downloadStates.value + (modelId to state)
        if (state is DownloadState.Completed) {
            refreshDownloadedModels()
        }
    }

    fun getModelById(id: String): AiModel? {
        return _catalogModels.value.find { it.id == id }
            ?: _downloadedModels.value.find { it.id == id }
    }

    fun deleteModel(modelId: String): Boolean {
        val model = _downloadedModels.value.find { it.id == modelId } ?: return false
        val path = model.localPath ?: return false
        val deleted = platformStorage.deleteFile(path)
        if (deleted) {
            refreshDownloadedModels()
        }
        return deleted
    }

    fun searchCatalog(query: String): List<AiModel> {
        if (query.isBlank()) return _catalogModels.value
        val lowerQuery = query.lowercase()
        return _catalogModels.value.filter {
            it.name.lowercase().contains(lowerQuery) ||
            it.description.lowercase().contains(lowerQuery) ||
            it.architecture.lowercase().contains(lowerQuery)
        }
    }

    fun getAvailableSpace(): Long = platformStorage.getAvailableSpaceBytes()
}
