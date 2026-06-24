package com.example.pocketaichat.di

import com.example.pocketaichat.data.local.PlatformStorage
import com.example.pocketaichat.inference.LlmEngineFactory
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformModule(): Module = module {
    single { PlatformStorage() }
    single { com.example.pocketaichat.data.local.FileExporter() }
    single { LlmEngineFactory() }
}
