package com.example.pocketaichat.ui.viewmodel

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.example.pocketaichat.data.model.AiModel
import com.example.pocketaichat.data.model.DownloadState
import com.example.pocketaichat.data.remote.ModelDownloadService
import com.example.pocketaichat.data.repository.ModelRepository
import com.example.pocketaichat.data.repository.PreferencesRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ModelManagerUiState(
    val catalogModels: List<AiModel> = emptyList(),
    val downloadedModels: List<AiModel> = emptyList(),
    val downloadStates: Map<String, DownloadState> = emptyMap(),
    val searchQuery: String = "",
    val selectedTab: Int = 0, // 0 = Available, 1 = Downloaded
    val availableSpaceBytes: Long = 0L,
    val activeModelId: String? = null
)

class ModelManagerViewModel(
    private val modelRepository: ModelRepository,
    private val downloadService: ModelDownloadService,
    private val preferencesRepository: PreferencesRepository
) : ScreenModel {

    private val _uiState = MutableStateFlow(ModelManagerUiState())
    val uiState: StateFlow<ModelManagerUiState> = _uiState.asStateFlow()

    private val downloadJobs = mutableMapOf<String, Job>()

    init {
        // Observe model repository
        screenModelScope.launch {
            modelRepository.catalogModels.collect { models ->
                _uiState.update {
                    it.copy(
                        catalogModels = if (it.searchQuery.isBlank()) models
                        else modelRepository.searchCatalog(it.searchQuery)
                    )
                }
            }
        }

        screenModelScope.launch {
            modelRepository.downloadedModels.collect { models ->
                _uiState.update { it.copy(downloadedModels = models) }
            }
        }

        screenModelScope.launch {
            modelRepository.downloadStates.collect { states ->
                _uiState.update { it.copy(downloadStates = states) }
            }
        }

        // Load initial state
        _uiState.update {
            it.copy(
                availableSpaceBytes = modelRepository.getAvailableSpace(),
                activeModelId = preferencesRepository.activeModelId
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update {
            it.copy(
                searchQuery = query,
                catalogModels = modelRepository.searchCatalog(query)
            )
        }
    }

    fun onTabSelected(tab: Int) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun downloadModel(model: AiModel) {
        if (downloadJobs.containsKey(model.id)) return // Already downloading

        val job = screenModelScope.launch {
            downloadService.downloadModel(model.id, model.downloadUrl, model.fileExtension)
                .collect { state ->
                    modelRepository.updateDownloadState(model.id, state)

                    // If completed and no active model, set this as active
                    if (state is DownloadState.Completed && preferencesRepository.activeModelId == null) {
                        preferencesRepository.activeModelId = model.id
                        _uiState.update { it.copy(activeModelId = model.id) }
                    }
                }
        }
        downloadJobs[model.id] = job
    }

    fun cancelDownload(modelId: String) {
        downloadJobs[modelId]?.cancel()
        downloadJobs.remove(modelId)
        modelRepository.updateDownloadState(modelId, DownloadState.Cancelled)
    }

    fun deleteModel(modelId: String) {
        modelRepository.deleteModel(modelId)
        if (preferencesRepository.activeModelId == modelId) {
            // Switch to another downloaded model or null
            val remaining = modelRepository.downloadedModels.value
            preferencesRepository.activeModelId = remaining.firstOrNull()?.id
            _uiState.update { it.copy(activeModelId = remaining.firstOrNull()?.id) }
        }
    }

    fun setActiveModel(modelId: String) {
        preferencesRepository.activeModelId = modelId
        _uiState.update { it.copy(activeModelId = modelId) }
    }

    val formattedAvailableSpace: String
        get() {
            val gb = _uiState.value.availableSpaceBytes / 1_000_000_000.0
            return "%.1f GB available".format(gb)
        }

    override fun onDispose() {
        downloadJobs.values.forEach { it.cancel() }
    }
}
