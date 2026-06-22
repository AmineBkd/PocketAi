package com.example.pocketaichat

import androidx.compose.ui.window.ComposeUIViewController
import com.example.pocketaichat.di.appModule
import com.example.pocketaichat.di.platformModule
import org.koin.core.context.startKoin

fun initKoin() {
    startKoin {
        modules(appModule, platformModule())
    }
}

fun MainViewController() = ComposeUIViewController { App() }