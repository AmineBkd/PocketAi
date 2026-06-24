package com.example.pocketaichat.data.repository

import com.example.pocketaichat.data.model.AiModel
import com.example.pocketaichat.data.model.DownloadState
import com.example.pocketaichat.data.local.PlatformStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.example.pocketaichat.data.remote.ModelDownloadService
import com.example.pocketaichat.data.repository.PreferencesRepository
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

    private val repositoryScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val downloadJobs = mutableMapOf<String, Job>()

    init {
        loadBuiltInCatalog()
        refreshDownloadedModels()
    }

    private fun loadBuiltInCatalog() {
        val catalog = listOf(
            AiModel(
                id = "gemma3-1b-it-int4",
                name = "Gemma 3 1B",
                description = "Google's newest Gemma 3 generation, ultra-compact 1B model. Fast inference, ideal for mobile devices.",
                sizeBytes = 554_661_243L,
                downloadUrl = "https://drive.google.com/file/d/118m6_WUlarBbr-5MAGCoB1qLoVlSTwlB/view?usp=share_link",
                quantization = "INT4",
                recommended = true,
                minRamGb = 3,
                architecture = "gemma3",
                fileExtension = "litertlm"
            ),
            AiModel(
                id = "gemma-4-e2b-it",
                name = "Gemma 4 E2B",
                description = "Latest Gemma 4 generation with enhanced reasoning.",
                sizeBytes = 2_588_147_712L,
                downloadUrl = "https://drive.google.com/file/d/1QJcvHLtRU6TeMzgNZEfwDrZ8wl41tGvT/view?usp=share_link",
                quantization = "INT4",
                recommended = false,
                minRamGb = 4,
                architecture = "gemma4",
                fileExtension = "litertlm"
            ),
        )
        _catalogModels.value = catalog
    }

    fun refreshDownloadedModels() {
        val modelsDir = platformStorage.getModelsDirectory()
        val downloaded = _catalogModels.value.map { model ->
            val expectedPath = "$modelsDir/${model.id}.${model.fileExtension}"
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
        if (state is DownloadState.Completed || state is DownloadState.Failed || state is DownloadState.Cancelled) {
            downloadJobs.remove(modelId)
        }
        if (state is DownloadState.Completed) {
            refreshDownloadedModels()
        }
    }

    fun startDownload(
        model: AiModel,
        downloadService: ModelDownloadService,
        onActiveModelChanged: ((String) -> Unit)? = null,
        preferencesRepository: PreferencesRepository? = null
    ) {
        if (downloadJobs.containsKey(model.id)) return // Already downloading

        val job = repositoryScope.launch {
            downloadService.downloadModel(model.id, model.downloadUrl, model.fileExtension)
                .collect { state ->
                    updateDownloadState(model.id, state)

                    // If completed and no active model, set this as active
                    if (state is DownloadState.Completed && preferencesRepository?.activeModelId == null) {
                        preferencesRepository?.activeModelId = model.id
                        onActiveModelChanged?.invoke(model.id)
                    }
                }
        }
        downloadJobs[model.id] = job
    }

    fun cancelDownload(modelId: String) {
        downloadJobs[modelId]?.cancel()
        downloadJobs.remove(modelId)
        updateDownloadState(modelId, DownloadState.Cancelled)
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
