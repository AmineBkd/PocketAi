package com.example.pocketaichat.di

import com.example.pocketaichat.data.remote.ModelDownloadService
import com.example.pocketaichat.data.repository.ChatRepository
import com.example.pocketaichat.data.repository.ModelRepository
import com.example.pocketaichat.data.repository.PreferencesRepository
import com.example.pocketaichat.inference.LlmEngineFactory
import com.example.pocketaichat.ui.viewmodel.ChatViewModel
import com.example.pocketaichat.ui.viewmodel.ModelManagerViewModel
import com.example.pocketaichat.ui.viewmodel.OnboardingViewModel
import com.example.pocketaichat.ui.viewmodel.SettingsViewModel
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Common Koin module shared across all platforms.
 * Platform-specific dependencies are provided by platformModule().
 */
val appModule = module {
    // JSON config
    single {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            prettyPrint = false
        }
    }

    // HTTP Client
    single {
        HttpClient {
            install(ContentNegotiation) {
                json(get())
            }
        }
    }

    // Repositories
    single { ModelRepository(get()) }
    single { ChatRepository(get(), get()) }
    single { PreferencesRepository() }

    // Download service
    single { ModelDownloadService(get(), get()) }

    // Inference engine (created from platform factory)
    single { get<LlmEngineFactory>().create() }

    // ViewModels (Voyager ScreenModel - use factory for fresh instances)
    factory { ChatViewModel(get(), get(), get(), get(), get()) }
    factory { ModelManagerViewModel(get(), get(), get()) }
    factory { OnboardingViewModel(get(), get(), get()) }
    factory { SettingsViewModel(get()) }
}

/**
 * Platform-specific module. Each platform provides its own
 * actual implementation that registers platform dependencies.
 */
expect fun platformModule(): Module
