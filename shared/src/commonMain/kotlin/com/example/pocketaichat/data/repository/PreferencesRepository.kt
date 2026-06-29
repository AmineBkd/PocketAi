package com.example.pocketaichat.data.repository

import com.example.pocketaichat.data.model.InferenceConfig
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PreferencesRepository {
    private val settings = Settings()

    private val _isDarkThemeFlow = MutableStateFlow(settings.getBoolean(KEY_DARK_THEME, true))
    val isDarkThemeFlow: StateFlow<Boolean> = _isDarkThemeFlow.asStateFlow()

    private val _activeModelIdFlow = MutableStateFlow(settings.getStringOrNull(KEY_ACTIVE_MODEL_ID))
    val activeModelIdFlow: StateFlow<String?> = _activeModelIdFlow.asStateFlow()

    companion object {
        private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
        private const val KEY_ACTIVE_MODEL_ID = "active_model_id"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_MAX_TOKENS = "max_tokens"
        private const val KEY_TEMPERATURE = "temperature"
        private const val KEY_TOP_K = "top_k"
        private const val KEY_TOP_P = "top_p"
        private const val KEY_SAVED_CONVERSATIONS = "saved_conversations"
    }

    var isOnboardingComplete: Boolean
        get() = settings.getBoolean(KEY_ONBOARDING_COMPLETE, false)
        set(value) = settings.putBoolean(KEY_ONBOARDING_COMPLETE, value)

    var activeModelId: String?
        get() = settings.getStringOrNull(KEY_ACTIVE_MODEL_ID)
        set(value) {
            if (value != null) {
                settings.putString(KEY_ACTIVE_MODEL_ID, value)
            } else {
                settings.remove(KEY_ACTIVE_MODEL_ID)
            }
            _activeModelIdFlow.value = value
        }

    var savedConversationsJson: String?
        get() = settings.getStringOrNull(KEY_SAVED_CONVERSATIONS)
        set(value) {
            if (value != null) {
                settings.putString(KEY_SAVED_CONVERSATIONS, value)
            } else {
                settings.remove(KEY_SAVED_CONVERSATIONS)
            }
        }

    var isDarkTheme: Boolean
        get() = settings.getBoolean(KEY_DARK_THEME, true) // Dark by default
        set(value) {
            settings.putBoolean(KEY_DARK_THEME, value)
            _isDarkThemeFlow.value = value
        }

    var inferenceConfig: InferenceConfig
        get() = InferenceConfig(
            maxTokens = settings.getInt(KEY_MAX_TOKENS, 1024),
            temperature = settings.getFloat(KEY_TEMPERATURE, 0.8f),
            topK = settings.getInt(KEY_TOP_K, 40),
            topP = settings.getFloat(KEY_TOP_P, 0.95f)
        )
        set(value) {
            settings.putInt(KEY_MAX_TOKENS, value.maxTokens)
            settings.putFloat(KEY_TEMPERATURE, value.temperature)
            settings.putInt(KEY_TOP_K, value.topK)
            settings.putFloat(KEY_TOP_P, value.topP)
        }
}
