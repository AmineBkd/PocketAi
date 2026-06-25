package com.example.pocketaichat.ui.screen.onboarding

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.example.pocketaichat.data.model.AiModel
import com.example.pocketaichat.data.model.DownloadState
import com.example.pocketaichat.ui.screen.chat.ChatScreen
import com.example.pocketaichat.ui.screen.models.components.ModelCard
import com.example.pocketaichat.ui.theme.*
import com.example.pocketaichat.ui.viewmodel.OnboardingViewModel

class OnboardingScreen : Screen {

    @Composable
    override fun Content() {
        val viewModel = koinScreenModel<OnboardingViewModel>()
        val uiState by viewModel.uiState.collectAsState()
        val navigator = LocalNavigator.currentOrThrow

        // Navigate when complete
        LaunchedEffect(uiState.isComplete) {
            if (uiState.isComplete) {
                navigator.replaceAll(ChatScreen())
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            DarkBackground,
                            DarkSurface,
                            DarkBackground
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            AnimatedContent(
                targetState = uiState.currentStep,
                transitionSpec = {
                    (slideInHorizontally { it } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it } + fadeOut())
                }
            ) { step ->
                when (step) {
                    0 -> WelcomeStep(
                        onNext = { viewModel.nextStep() },
                        onSkip = { viewModel.skipOnboarding() }
                    )
                    1 -> ModelSelectionStep(
                        models = uiState.availableModels,
                        selectedModel = uiState.selectedModel,
                        onModelSelected = { viewModel.selectModel(it) },
                        onNext = { viewModel.nextStep() },
                        onBack = { viewModel.previousStep() }
                    )
                    2 -> GetStartedStep(
                        selectedModel = uiState.selectedModel,
                        downloadState = uiState.downloadState,
                        onDownloadModel = { viewModel.downloadSelectedModel() },
                        onCancelDownload = { viewModel.cancelDownload() },
                        onStartChatting = { viewModel.completeOnboarding() },
                        onSkip = { viewModel.completeOnboarding() },
                        onBack = { viewModel.previousStep() }
                    )
                }
            }

            // Step indicators
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(3) { index ->
                    Box(
                        modifier = Modifier
                            .size(if (index == uiState.currentStep) 24.dp else 8.dp, 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == uiState.currentStep) PrimaryCyan
                                else TextTertiaryDark
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeStep(
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Animated logo
        Text(
            text = "✦",
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = MaterialTheme.typography.displayLarge.fontSize * 2
            ),
            color = PrimaryCyan
        )

        Spacer(Modifier.height(24.dp))

        Text(
            text = "PocketAI",
            style = MaterialTheme.typography.displayMedium,
            color = TextPrimaryDark,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Your AI, running entirely on your device.\nPrivate. Fast. Always available.",
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondaryDark,
            textAlign = TextAlign.Center,
            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight
        )

        Spacer(Modifier.height(48.dp))

        // Feature highlights
        FeatureRow(icon = "🔒", text = "100% private — data never leaves your device")
        Spacer(Modifier.height(12.dp))
        FeatureRow(icon = "⚡", text = "Works offline — no internet required for chat")
        Spacer(Modifier.height(12.dp))
        FeatureRow(icon = "🎯", text = "Choose your model — pick the AI that suits you")

        Spacer(Modifier.height(48.dp))

        Button(
            onClick = onNext,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryCyan,
                contentColor = DarkBackground
            )
        ) {
            Text(
                "Get Started",
                style = MaterialTheme.typography.titleMedium
            )
        }

        Spacer(Modifier.height(12.dp))

        TextButton(onClick = onSkip) {
            Text(
                "Skip for now",
                color = TextSecondaryDark
            )
        }
    }
}

@Composable
private fun FeatureRow(icon: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(icon, style = MaterialTheme.typography.titleMedium)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondaryDark
        )
    }
}

@Composable
private fun ModelSelectionStep(
    models: List<AiModel>,
    selectedModel: AiModel?,
    onModelSelected: (AiModel) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Choose Your Model",
            style = MaterialTheme.typography.headlineLarge,
            color = TextPrimaryDark,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "We recommend Gemma 2B for the best experience",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondaryDark,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(32.dp))

        models.forEach { model ->
            val isSelected = model.id == selectedModel?.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable { onModelSelected(model) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) PrimaryCyan.copy(alpha = 0.1f)
                    else DarkSurfaceVariant
                ),
                border = if (isSelected) {
                    CardDefaults.outlinedCardBorder().copy(
                        width = 2.dp,
                        brush = Brush.linearGradient(listOf(PrimaryCyan, SecondaryTeal))
                    )
                } else null
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                model.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSelected) PrimaryCyan else TextPrimaryDark
                            )
                            if (model.recommended) {
                                Text(
                                    "★ Recommended",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentAmber
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            model.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryDark,
                            maxLines = 2
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${model.displayQuantization} · ${model.formattedSize} · ${model.minRamGb}GB+ RAM",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiaryDark
                        )
                    }

                    RadioButton(
                        selected = isSelected,
                        onClick = { onModelSelected(model) },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = PrimaryCyan
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(32.dp))

        Button(
            onClick = onNext,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryCyan,
                contentColor = DarkBackground
            ),
            enabled = selectedModel != null
        ) {
            Text("Continue", style = MaterialTheme.typography.titleMedium)
        }

        TextButton(onClick = onBack) {
            Text("Back", color = TextSecondaryDark)
        }
    }
}

@Composable
private fun GetStartedStep(
    selectedModel: AiModel?,
    downloadState: DownloadState,
    onDownloadModel: () -> Unit,
    onCancelDownload: () -> Unit,
    onStartChatting: () -> Unit,
    onSkip: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "📦",
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = MaterialTheme.typography.displayLarge.fontSize * 1.5
            )
        )

        Spacer(Modifier.height(24.dp))

        Text(
            text = "Ready to Download",
            style = MaterialTheme.typography.headlineLarge,
            color = TextPrimaryDark,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = "The model will be downloaded to your device.\nThis is a one-time download.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondaryDark,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(24.dp))

        if (selectedModel != null) {
            ModelCard(
                model = selectedModel,
                downloadState = downloadState,
                isActive = false,
                isDownloadedTab = false,
                onDownload = onDownloadModel,
                onCancel = onCancelDownload,
                onDelete = {},
                onSetActive = {}
            )
            Spacer(Modifier.height(24.dp))
        }

        if (downloadState is DownloadState.Completed) {
            Button(
                onClick = onStartChatting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryCyan,
                    contentColor = DarkBackground
                )
            ) {
                Text("Start Chatting", style = MaterialTheme.typography.titleMedium)
            }
        } else {
            if (downloadState is DownloadState.Idle || downloadState is DownloadState.Failed || downloadState is DownloadState.Cancelled) {
                Text(
                    text = "⚠ Make sure you're on Wi-Fi for large downloads",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningAmber.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))
            }
            
            if (downloadState !is DownloadState.Downloading && downloadState !is DownloadState.Queued) {
                TextButton(onClick = onSkip) {
                    Text("Skip — I'll download later", color = TextSecondaryDark)
                }

                TextButton(onClick = onBack) {
                    Text("Back", color = TextSecondaryDark)
                }
            }
        }
    }
}
