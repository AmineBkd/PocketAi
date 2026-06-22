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

data class OnboardingUiState(
    val currentStep: Int = 0,
    val selectedModel: AiModel? = null,
    val availableModels: List<AiModel> = emptyList(),
    val downloadState: DownloadState = DownloadState.Idle,
    val isComplete: Boolean = false
)

class OnboardingViewModel(
    private val modelRepository: ModelRepository,
    private val preferencesRepository: PreferencesRepository
) : ScreenModel {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        val models = modelRepository.catalogModels.value
        val recommended = models.find { it.recommended } ?: models.firstOrNull()
        _uiState.update {
            it.copy(
                availableModels = models,
                selectedModel = recommended
            )
        }
    }

    fun nextStep() {
        _uiState.update { it.copy(currentStep = (it.currentStep + 1).coerceAtMost(2)) }
    }

    fun previousStep() {
        _uiState.update { it.copy(currentStep = (it.currentStep - 1).coerceAtLeast(0)) }
    }

    fun selectModel(model: AiModel) {
        _uiState.update { it.copy(selectedModel = model) }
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
