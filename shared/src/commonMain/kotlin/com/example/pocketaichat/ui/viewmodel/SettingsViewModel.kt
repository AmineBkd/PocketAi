package com.example.pocketaichat.ui.viewmodel

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.example.pocketaichat.data.model.InferenceConfig
import com.example.pocketaichat.data.repository.PreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val isDarkTheme: Boolean = true,
    val inferenceConfig: InferenceConfig = InferenceConfig(),
    val activeModelId: String? = null
)

class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository
) : ScreenModel {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        _uiState.update {
            it.copy(
                isDarkTheme = preferencesRepository.isDarkTheme,
                inferenceConfig = preferencesRepository.inferenceConfig
            )
        }
        
        screenModelScope.launch {
            preferencesRepository.activeModelIdFlow.collect { modelId ->
                _uiState.update { it.copy(activeModelId = modelId) }
            }
        }
    }

    fun toggleTheme() {
        val newTheme = !_uiState.value.isDarkTheme
        preferencesRepository.isDarkTheme = newTheme
        _uiState.update { it.copy(isDarkTheme = newTheme) }
    }

    fun updateMaxTokens(value: Int) {
        val config = _uiState.value.inferenceConfig.copy(maxTokens = value)
        preferencesRepository.inferenceConfig = config
        _uiState.update { it.copy(inferenceConfig = config) }
    }

    fun updateTemperature(value: Float) {
        val config = _uiState.value.inferenceConfig.copy(temperature = value)
        preferencesRepository.inferenceConfig = config
        _uiState.update { it.copy(inferenceConfig = config) }
    }

    fun updateTopK(value: Int) {
        val config = _uiState.value.inferenceConfig.copy(topK = value)
        preferencesRepository.inferenceConfig = config
        _uiState.update { it.copy(inferenceConfig = config) }
    }

    fun updateTopP(value: Float) {
        val config = _uiState.value.inferenceConfig.copy(topP = value)
        preferencesRepository.inferenceConfig = config
        _uiState.update { it.copy(inferenceConfig = config) }
    }
}
