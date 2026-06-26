package com.example.pocketaichat

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.pocketaichat.data.repository.PreferencesRepository
import com.example.pocketaichat.di.appModule
import com.example.pocketaichat.di.platformModule
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.GlobalContext.startKoin

class PocketAiChatApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            val pInfo = packageManager.getPackageInfo(packageName, 0)
            AppConfig.version = pInfo.versionName ?: "1.0.0"
        } catch (e: Exception) {
            e.printStackTrace()
        }
        startKoin {
            androidLogger()
            androidContext(this@PocketAiChatApplication)
            modules(appModule, platformModule())
        }
    }
}

class MainActivity : ComponentActivity() {
    private val preferencesRepository: PreferencesRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val isDarkTheme by preferencesRepository.isDarkThemeFlow.collectAsState()

            LaunchedEffect(isDarkTheme) {
                val transparent = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(transparent)
                    } else {
                        SystemBarStyle.light(transparent, transparent)
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(transparent)
                    } else {
                        SystemBarStyle.light(transparent, transparent)
                    }
                )
            }

            App()
        }
    }
}