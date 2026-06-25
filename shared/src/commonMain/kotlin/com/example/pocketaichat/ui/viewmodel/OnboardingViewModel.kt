package com.example.pocketaichat.ui.viewmodel

import cafe.adriel.voyager.core.model.ScreenModel
import com.example.pocketaichat.data.model.AiModel
import com.example.pocketaichat.data.model.DownloadState
import com.example.pocketaichat.data.repository.ModelRepository
import com.example.pocketaichat.data.repository.PreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import cafe.adriel.voyager.core.model.screenModelScope
import com.example.pocketaichat.data.remote.ModelDownloadService

data class OnboardingUiState(
    val currentStep: Int = 0,
    val selectedModel: AiModel? = null,
    val availableModels: List<AiModel> = emptyList(),
    val downloadState: DownloadState = DownloadState.Idle,
    val isComplete: Boolean = false
)

class OnboardingViewModel(
    private val modelRepository: ModelRepository,
    private val preferencesRepository: PreferencesRepository,
    private val downloadService: ModelDownloadService
) : ScreenModel {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        val models = modelRepository.catalogModels.value
        val recommended = models.find { it.recommended } ?: models.firstOrNull()
        _uiState.update {
            it.copy(
                availableModels = models,
                selectedModel = recommended,
                downloadState = if (recommended != null) modelRepository.downloadStates.value[recommended.id] ?: DownloadState.Idle else DownloadState.Idle
            )
        }

        screenModelScope.launch {
            modelRepository.downloadStates.collect { states ->
                _uiState.update { state ->
                    val selectedId = state.selectedModel?.id
                    if (selectedId != null) {
                        state.copy(downloadState = states[selectedId] ?: DownloadState.Idle)
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun nextStep() {
        _uiState.update { it.copy(currentStep = (it.currentStep + 1).coerceAtMost(2)) }
    }

    fun previousStep() {
        _uiState.update { it.copy(currentStep = (it.currentStep - 1).coerceAtLeast(0)) }
    }

    fun selectModel(model: AiModel) {
        _uiState.update { 
            it.copy(
                selectedModel = model,
                downloadState = modelRepository.downloadStates.value[model.id] ?: DownloadState.Idle
            ) 
        }
    }

    fun downloadSelectedModel() {
        _uiState.value.selectedModel?.let { model ->
            modelRepository.startDownload(
                model = model,
                downloadService = downloadService,
                onActiveModelChanged = { modelId ->
                    // Set active model automatically when downloaded during onboarding
                },
                preferencesRepository = preferencesRepository
            )
        }
    }

    fun cancelDownload() {
        _uiState.value.selectedModel?.let { model ->
            modelRepository.cancelDownload(model.id)
        }
    }

    fun completeOnboarding() {
        preferencesRepository.isOnboardingComplete = true
        _uiState.value.selectedModel?.let {
            preferencesRepository.activeModelId = it.id
        }
        _uiState.update { it.copy(isComplete = true) }
    }

    fun skipOnboarding() {
        preferencesRepository.isOnboardingComplete = true
        _uiState.update { it.copy(isComplete = true) }
    }
}
