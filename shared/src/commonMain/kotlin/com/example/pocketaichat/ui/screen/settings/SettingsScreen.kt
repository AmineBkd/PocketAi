package com.example.pocketaichat.ui.screen.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.example.pocketaichat.ui.screen.models.ModelManagerScreen
import com.example.pocketaichat.ui.theme.*
import com.example.pocketaichat.ui.viewmodel.SettingsViewModel

class SettingsScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val viewModel = koinScreenModel<SettingsViewModel>()
        val uiState by viewModel.uiState.collectAsState()
        val navigator = LocalNavigator.currentOrThrow

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            "Settings",
                            style = MaterialTheme.typography.headlineMedium
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Back",
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ── Model Section ──
                SettingsSection(title = "Model") {
                    ListItem(
                        headlineContent = { Text("Active Model") },
                        supportingContent = {
                            Text(
                                uiState.activeModelId ?: "No model selected",
                                color = if (uiState.activeModelId != null) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Button(
                        onClick = { navigator.push(ModelManagerScreen()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text("Open Model Manager")
                    }
                }

                // ── Inference Section ──
                SettingsSection(title = "Inference") {
                    // Temperature
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Temperature",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                HelpPopover("Controls randomness. Lower values make the output more focused and deterministic, while higher values make it more creative and diverse.")
                            }
                            Text(
                                "%.2f".format(uiState.inferenceConfig.temperature),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = uiState.inferenceConfig.temperature,
                            onValueChange = { viewModel.updateTemperature(it) },
                            valueRange = 0f..2f,
                            steps = 19,
                            track = { sliderState ->
                                SliderDefaults.Track(
                                    sliderState = sliderState,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                        activeTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        activeTickColor = MaterialTheme.colorScheme.primary,
                                        inactiveTickColor = MaterialTheme.colorScheme.primary
                                    ),
                                    drawStopIndicator = null
                                )
                            }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Max Tokens
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Max Tokens",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                HelpPopover("The maximum length of the generated response. Higher values allow for longer answers but take more time and memory.")
                            }
                            Text(
                                "${uiState.inferenceConfig.maxTokens}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = uiState.inferenceConfig.maxTokens.toFloat(),
                            onValueChange = { viewModel.updateMaxTokens(it.toInt()) },
                            valueRange = 128f..4096f,
                            steps = 30,
                            track = { sliderState ->
                                SliderDefaults.Track(
                                    sliderState = sliderState,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                        activeTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        activeTickColor = MaterialTheme.colorScheme.primary,
                                        inactiveTickColor = MaterialTheme.colorScheme.primary
                                    ),
                                    drawStopIndicator = null
                                )
                            }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Top-K
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Top-K", style = MaterialTheme.typography.bodyLarge)
                                HelpPopover("Limits the next word selection to the K most likely options. Lower values increase predictability, while higher values allow for more varied vocabulary.")
                            }
                            Text(
                                "${uiState.inferenceConfig.topK}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = uiState.inferenceConfig.topK.toFloat(),
                            onValueChange = { viewModel.updateTopK(it.toInt()) },
                            valueRange = 1f..100f,
                            steps = 98,
                            track = { sliderState ->
                                SliderDefaults.Track(
                                    sliderState = sliderState,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                        activeTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        activeTickColor = MaterialTheme.colorScheme.primary,
                                        inactiveTickColor = MaterialTheme.colorScheme.primary
                                    ),
                                    drawStopIndicator = null
                                )
                            }
                        )
                    }
                }

                // ── Appearance Section ──
                SettingsSection(title = "Appearance") {
                    ListItem(
                        headlineContent = { Text("Dark Theme") },
                        trailingContent = {
                            Switch(
                                checked = uiState.isDarkTheme,
                                onCheckedChange = { viewModel.toggleTheme() },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.primary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                                )
                            )
                        }
                    )
                }

                // ── About Section ──
                SettingsSection(title = "About") {
                    ListItem(
                        headlineContent = { Text("PocketAI Chat") },
                        supportingContent = { Text("Version ${com.example.pocketaichat.AppConfig.version}") }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ListItem(
                        headlineContent = { Text("Powered by") },
                        supportingContent = {
                            Text("LitertLM LLM, KMP, Compose Multi Platform")
                        }
                    )
                }

                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
        )
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

@Composable
private fun HelpPopover(text: String) {
    var expanded by remember { mutableStateOf(false) }
    
    // Capture colors outside the DropdownMenu to ensure we use the app's theme 
    // rather than the system default if the popup loses CompositionLocal context.
    val backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val textColor = MaterialTheme.colorScheme.onSurface

    Box(modifier = Modifier.wrapContentSize()) {
        IconButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.size(20.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                contentDescription = "Help",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(max = 280.dp).background(backgroundColor)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = textColor,
                modifier = Modifier.padding(8.dp)
            )
        }
    }
}
