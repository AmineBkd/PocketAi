package com.example.pocketaichat.ui.screen.chat

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.interaction.DragInteraction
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
import com.example.pocketaichat.ui.viewmodel.ChatUiState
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

        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
        val coroutineScope = rememberCoroutineScope()
        var showFilePicker by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

        com.example.pocketaichat.ui.screen.chat.components.FilePicker(
            show = showFilePicker,
            onFilePicked = { filename, content ->
                showFilePicker = false
                if (filename.endsWith(".md", ignoreCase = true)) {
                    viewModel.importChat(content)
                } else {
                    viewModel.showSnackbarMessage("Only .md files are supported")
                }
            },
            onDismiss = { showFilePicker = false }
        )

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ChatDrawerContent(
                    conversations = uiState.conversations,
                    activeConversationId = uiState.activeConversationId,
                    onNewChat = {
                        viewModel.createNewChat()
                        coroutineScope.launch { drawerState.close() }
                    },
                    onChatSelected = { id ->
                        viewModel.switchChat(id)
                        coroutineScope.launch { drawerState.close() }
                    },
                    onChatDeleted = { id ->
                        viewModel.deleteChat(id)
                    },
                    onImportClicked = {
                        showFilePicker = true
                        coroutineScope.launch { drawerState.close() }
                    }
                )
            }
        ) {
            Scaffold(
                modifier = Modifier.imePadding(),
                topBar = {
                    ChatTopAppBar(
                        uiState = uiState,
                        onMenuClick = { coroutineScope.launch { drawerState.open() } },
                        onModelClick = { viewModel.toggleModelSwitcher() },
                        onExportClick = { viewModel.exportCurrentChat() },
                        onSettingsClick = { navigator.push(SettingsScreen()) }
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
                    EmptyChatState(
                        uiState = uiState,
                        onPromptSelected = { prompt -> viewModel.onInputChanged(prompt) },
                        onManageModelsClick = { navigator.push(ModelManagerScreen()) }
                    )
                } else {
                    // Messages list
                    key(uiState.activeConversationId) {
                        val listState = rememberLazyListState()
                        var autoScrollEnabled by remember { mutableStateOf(true) }

                        // Detect user drag to disable auto-scroll
                        val isDragged by listState.interactionSource.interactions.collectAsState(initial = null)
                        LaunchedEffect(isDragged) {
                            if (isDragged is DragInteraction.Start) {
                                autoScrollEnabled = false
                            }
                        }

                        // Determine if we are at the bottom, debounced to prevent 1-frame layout flaps
                        var isAtBottom by remember { mutableStateOf(true) }
                        LaunchedEffect(listState) {
                            snapshotFlow {
                                val layoutInfo = listState.layoutInfo
                                val visibleItemsInfo = layoutInfo.visibleItemsInfo
                                if (visibleItemsInfo.isEmpty()) false
                                else {
                                    val lastVisibleItem = visibleItemsInfo.last()
                                    if (lastVisibleItem.index < layoutInfo.totalItemsCount - 1) false
                                    else {
                                        val itemBottom = lastVisibleItem.offset + lastVisibleItem.size
                                        itemBottom <= layoutInfo.viewportEndOffset + 50
                                    }
                                }
                            }.collectLatest { bottom ->
                                delay(50)
                                isAtBottom = bottom
                            }
                        }

                        // If user reaches the bottom manually, re-enable auto-scroll
                        LaunchedEffect(isAtBottom) {
                            if (isAtBottom) {
                                autoScrollEnabled = true
                            }
                        }

                        // Follow the generated text: every time content changes, snap to bottom
                        val lastMessageContent = uiState.messages.lastOrNull()?.content
                        LaunchedEffect(lastMessageContent) {
                            if (autoScrollEnabled && uiState.messages.isNotEmpty()) {
                                listState.scrollToItem(uiState.messages.size)
                            }
                        }

                        // Ensure we always follow when a new generation starts.
                        // And when generation finishes, scroll one last time if we are auto-scrolling to show the copy icon.
                        LaunchedEffect(uiState.isGenerating) {
                            if (uiState.isGenerating) {
                                autoScrollEnabled = true
                                delay(50)
                                if (uiState.messages.isNotEmpty()) {
                                    listState.scrollToItem(uiState.messages.size)
                                }
                            } else if (autoScrollEnabled && uiState.messages.isNotEmpty()) {
                                delay(50) // wait for layout pass
                                listState.animateScrollToItem(uiState.messages.size)
                            }
                        }

                        // Also auto-scroll on initial load of this chat
                        LaunchedEffect(Unit) {
                            if (uiState.messages.isNotEmpty()) {
                                listState.scrollToItem(uiState.messages.size)
                            }
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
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
                                        onModifyMessage = { viewModel.modifyMessage(message.id) }
                                    )
                                }
                                // Dummy item to serve as a reliable scroll anchor
                                item {
                                    Spacer(modifier = Modifier.height(1.dp))
                                }
                            }

                            // Scroll to bottom FAB
                            AnimatedVisibility(
                                visible = !isAtBottom,
                                enter = scaleIn(),
                                exit = scaleOut(),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 16.dp)
                            ) {
                                FloatingActionButton(
                                    onClick = {
                                        autoScrollEnabled = true
                                        coroutineScope.launch {
                                            if (uiState.messages.isNotEmpty()) {
                                                listState.animateScrollToItem(uiState.messages.size)
                                            }
                                        }
                                    },
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Scroll to bottom",
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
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
                                color = MaterialTheme.colorScheme.primary,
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
                            TextButton(onClick = viewModel::dismissSnackbarMessage) {
                                Text("Dismiss", color = MaterialTheme.colorScheme.primary)
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = msg, 
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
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
                                color = if (isActive) MaterialTheme.colorScheme.primary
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
                                    color = MaterialTheme.colorScheme.primary,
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
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun ChatDrawerContent(
    conversations: List<com.example.pocketaichat.data.model.Conversation>,
    activeConversationId: String?,
    onNewChat: () -> Unit,
    onChatSelected: (String) -> Unit,
    onChatDeleted: (String) -> Unit,
    onImportClicked: () -> Unit
) {
    ModalDrawerSheet(
        modifier = Modifier.width(280.dp),
        drawerContainerColor = MaterialTheme.colorScheme.background,
        drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onNewChat,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                )
            ) {
                Text("New Chat", style = MaterialTheme.typography.titleMedium)
            }
            
            Spacer(Modifier.width(8.dp))
            
            androidx.compose.material3.IconButton(
                onClick = onImportClicked,
                modifier = Modifier.size(48.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Import Chat",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(8.dp))
        
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScrollbar(listState)
        ) {
            items(conversations) { convo ->
                val isActive = convo.id == activeConversationId
                NavigationDrawerItem(
                    label = {
                        Text(
                            text = convo.title,
                            maxLines = 1,
                            overflow = if (isActive) TextOverflow.Clip else TextOverflow.Ellipsis,
                            modifier = if (isActive) Modifier.basicMarquee() else Modifier
                        )
                    },
                    selected = isActive,
                    onClick = { onChatSelected(convo.id) },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        unselectedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    badge = {
                        Box(
                            modifier = Modifier
                                .offset(x = 6.dp)
                                .size(32.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .clickable { onChatDeleted(convo.id) },
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) {
                            Text(
                                text = "×",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatTopAppBar(
    uiState: ChatUiState,
    onMenuClick: () -> Unit,
    onModelClick: () -> Unit,
    onExportClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onMenuClick) {
                Icon(Icons.Default.Menu, contentDescription = "Menu")
            }
        },
        title = {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                    .clickable { onModelClick() }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (uiState.currentModel != null && (uiState.isModelLoaded || uiState.isLoadingModel))
                            uiState.currentModel.name
                        else
                            "No Model",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "▾",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        actions = {
            IconButton(onClick = onExportClick) {
                Icon(Icons.Default.Download, contentDescription = "Export Chat")
            }
            IconButton(onClick = onSettingsClick) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}

@Composable
private fun EmptyChatState(
    uiState: ChatUiState,
    onPromptSelected: (String) -> Unit,
    onManageModelsClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Start a conversation",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (uiState.currentModel != null && uiState.isModelLoaded)
                uiState.currentModel.name
            else if (uiState.isLoadingModel)
                "Loading ${uiState.currentModel?.name}..."
            else
                "No model selected. Download or select a model to get started.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(32.dp))

        if (uiState.currentModel != null && uiState.isModelLoaded) {
            SuggestedPrompts(
                onPromptSelected = onPromptSelected
            )
        } else if (uiState.isLoadingModel) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        } else {
            FilledTonalButton(
                onClick = onManageModelsClick
            ) {
                Text("Select or Download a Model")
            }
        }
    }
}

@Composable
private fun Modifier.verticalScrollbar(
    state: LazyListState,
    color: Color = Color.Gray,
    thickness: androidx.compose.ui.unit.Dp = 4.dp
): Modifier {
    val isScrollInProgress = state.isScrollInProgress
    var hasScrolled by remember { mutableStateOf(false) }

    LaunchedEffect(isScrollInProgress) {
        if (isScrollInProgress) {
            hasScrolled = true
        }
    }

    val isAtTop = !state.canScrollBackward
    val isAtBottom = !state.canScrollForward

    val showScrollbar = isScrollInProgress || !hasScrolled || isAtTop || isAtBottom

    val alpha by animateFloatAsState(
        targetValue = if (showScrollbar) 0.5f else 0f,
        animationSpec = tween(durationMillis = if (showScrollbar) 150 else 1000)
    )

    return this.drawWithContent {
        drawContent()
        if (alpha > 0f) {
            val layoutInfo = state.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val visibleItems = layoutInfo.visibleItemsInfo

            if (totalItems > 0 && visibleItems.isNotEmpty()) {
                val firstItem = visibleItems.first()
                val viewportHeight = layoutInfo.viewportSize.height.toFloat()

                val averageItemHeight = visibleItems.sumOf { it.size }.toFloat() / visibleItems.size
                val estimatedTotalHeight = averageItemHeight * totalItems

                if (estimatedTotalHeight > viewportHeight) {
                    val scrollbarHeight = ((viewportHeight / estimatedTotalHeight) * viewportHeight).coerceAtLeast(20.dp.toPx())
                    
                    val scrollOffset = (firstItem.index * averageItemHeight) - firstItem.offset
                    val maxScrollOffset = estimatedTotalHeight - viewportHeight
                    val progress = if (maxScrollOffset > 0) (scrollOffset / maxScrollOffset).coerceIn(0f, 1f) else 0f
                    
                    val offsetY = progress * (viewportHeight - scrollbarHeight)
                    
                    drawRoundRect(
                        color = color,
                        alpha = alpha,
                        topLeft = Offset(size.width - thickness.toPx() - 4.dp.toPx(), offsetY),
                        size = Size(thickness.toPx(), scrollbarHeight),
                        cornerRadius = CornerRadius(thickness.toPx() / 2, thickness.toPx() / 2)
                    )
                }
            }
        }
    }
}
