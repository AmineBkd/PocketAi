package com.example.pocketaichat

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.example.pocketaichat.di.appModule
import com.example.pocketaichat.di.platformModule
import org.koin.core.context.startKoin

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    startKoin {
        modules(appModule, platformModule())
    }

    ComposeViewport {
        App()
    }
}