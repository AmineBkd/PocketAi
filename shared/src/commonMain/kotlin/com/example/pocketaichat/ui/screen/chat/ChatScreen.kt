package com.example.pocketaichat.ui.screen.chat

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.example.pocketaichat.data.model.AiModel
import com.example.pocketaichat.data.repository.ModelRepository
import com.example.pocketaichat.ui.screen.chat.components.*
import com.example.pocketaichat.ui.screen.models.ModelManagerScreen
import com.example.pocketaichat.ui.screen.settings.SettingsScreen
import com.example.pocketaichat.ui.theme.*
import com.example.pocketaichat.ui.viewmodel.ChatViewModel
import org.koin.compose.koinInject

class ChatScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val viewModel = koinScreenModel<ChatViewModel>()
        val uiState by viewModel.uiState.collectAsState()
        val navigator = LocalNavigator.currentOrThrow
        val modelRepository: ModelRepository = koinInject()
        val downloadedModels by modelRepository.downloadedModels.collectAsState()
        val listState = rememberLazyListState()

        // Auto-scroll to bottom on new messages
        LaunchedEffect(uiState.messages.size) {
            if (uiState.messages.isNotEmpty()) {
                listState.animateScrollToItem(uiState.messages.size - 1)
            }
        }

        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
        val coroutineScope = rememberCoroutineScope()

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = {
                            viewModel.createNewChat()
                            coroutineScope.launch { drawerState.close() }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Text("+ New Chat")
                    }
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider()
                    LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        items(uiState.conversations) { convo ->
                            val isActive = convo.id == uiState.activeConversationId
                            NavigationDrawerItem(
                                label = { Text(convo.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = isActive,
                                onClick = {
                                    viewModel.switchChat(convo.id)
                                    coroutineScope.launch { drawerState.close() }
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                badge = {
                                    IconButton(onClick = { viewModel.deleteChat(convo.id) }) {
                                        Text("×", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = { coroutineScope.launch { drawerState.open() } }) {
                                Text("☰", style = MaterialTheme.typography.titleLarge)
                            }
                        },
                        title = {
                        // Model selector pill
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                                .clickable { viewModel.toggleModelSwitcher() }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = uiState.currentModel?.name ?: "No Model",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "▾",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PrimaryCyan
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = viewModel::exportCurrentChat) {
                            Text("⬇", style = MaterialTheme.typography.titleLarge)
                        }
                        IconButton(onClick = {
                            navigator.push(SettingsScreen())
                        }) {
                            Text("⚙", style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                ChatInput(
                    value = uiState.inputText,
                    onValueChange = viewModel::onInputChanged,
                    onSend = viewModel::sendMessage,
                    onStop = viewModel::stopGeneration,
                    isGenerating = uiState.isGenerating
                )
                },
                containerColor = MaterialTheme.colorScheme.background
            ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                if (uiState.messages.isEmpty()) {
                    // Empty state
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "✨",
                            style = MaterialTheme.typography.displayLarge,
                            color = PrimaryCyan.copy(alpha = 0.5f)
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Start a conversation",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (uiState.currentModel != null)
                                uiState.currentModel!!.name
                            else
                                "Download a model to get started",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(32.dp))

                        if (uiState.currentModel != null) {
                            SuggestedPrompts(
                                onPromptSelected = { prompt ->
                                    viewModel.onInputChanged(prompt)
                                }
                            )
                        } else {
                            FilledTonalButton(
                                onClick = { navigator.push(ModelManagerScreen()) }
                            ) {
                                Text("Download a Model")
                            }
                        }
                    }
                } else {
                    // Messages list
                    key(uiState.activeConversationId) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            items(
                                items = uiState.messages,
                                key = { it.id }
                            ) { message ->
                                MessageBubble(
                                    message = message,
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }
                }

                // Loading model overlay
                AnimatedVisibility(
                    visible = uiState.isLoadingModel,
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = PrimaryCyan,
                                strokeWidth = 3.dp
                            )
                            Text(
                                "Loading model…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Error snackbar
                uiState.error?.let { error ->
                    Snackbar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp),
                        action = {
                            TextButton(onClick = viewModel::dismissError) {
                                Text("Dismiss")
                            }
                        },
                        containerColor = ErrorRed.copy(alpha = 0.9f)
                    ) {
                        Text(error, color = TextPrimaryDark)
                    }
                }

                // Export snackbar
                uiState.exportMessage?.let { msg ->
                    Snackbar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp),
                        action = {
                            TextButton(onClick = viewModel::dismissExportMessage) {
                                Text("Dismiss", color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(msg, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }
        
        // ModalNavigationDrawer close bracket
        }

        // Model switcher bottom sheet
        if (uiState.showModelSwitcher) {
            ModelSwitcherSheet(
                models = downloadedModels,
                activeModelId = uiState.currentModel?.id,
                onModelSelected = { viewModel.switchModel(it) },
                onDismiss = { viewModel.toggleModelSwitcher() },
                onManageModels = {
                    viewModel.toggleModelSwitcher()
                    navigator.push(ModelManagerScreen())
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelSwitcherSheet(
    models: List<AiModel>,
    activeModelId: String?,
    onModelSelected: (AiModel) -> Unit,
    onDismiss: () -> Unit,
    onManageModels: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "Switch Model",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            if (models.isEmpty()) {
                Text(
                    text = "No models downloaded yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                models.forEach { model ->
                    val isActive = model.id == activeModelId
                    ListItem(
                        headlineContent = {
                            Text(
                                model.name,
                                color = if (isActive) PrimaryCyan
                                else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = {
                            Text(
                                "${model.displayQuantization} · ${model.formattedSize}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = {
                            if (isActive) {
                                Text(
                                    "●",
                                    color = PrimaryCyan,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onModelSelected(model) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            TextButton(
                onClick = onManageModels,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Manage Models",
                    color = PrimaryCyan
                )
            }
        }
    }
}
