package com.example.pocketaichat

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.transitions.SlideTransition
import com.example.pocketaichat.data.repository.PreferencesRepository
import com.example.pocketaichat.ui.screen.chat.ChatScreen
import com.example.pocketaichat.ui.screen.onboarding.OnboardingScreen
import com.example.pocketaichat.ui.theme.PocketAiChatTheme
import com.example.pocketaichat.ui.viewmodel.ChatViewModel
import com.example.pocketaichat.ui.viewmodel.ModelManagerViewModel
import com.example.pocketaichat.ui.viewmodel.OnboardingViewModel
import com.example.pocketaichat.ui.viewmodel.SettingsViewModel
import org.koin.compose.KoinContext
import org.koin.compose.koinInject

@Composable
fun App() {
    KoinContext {
        val preferencesRepository: PreferencesRepository = koinInject()
        val startScreen = if (preferencesRepository.isOnboardingComplete) {
            ChatScreen()
        } else {
            OnboardingScreen()
        }

        PocketAiChatTheme {
            Navigator(startScreen) { navigator ->
                SlideTransition(navigator, modifier = Modifier.fillMaxSize())
            }
        }
    }
}