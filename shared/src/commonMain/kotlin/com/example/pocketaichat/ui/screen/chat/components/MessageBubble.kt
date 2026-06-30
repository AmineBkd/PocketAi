package com.example.pocketaichat.ui.screen.chat.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.pocketaichat.data.model.ChatMessage
import com.example.pocketaichat.data.model.MessageRole
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.Icon
import androidx.compose.foundation.isSystemInDarkTheme

@Composable
fun MessageBubble(
    message: ChatMessage,
    modifier: Modifier = Modifier,
    onModifyMessage: (() -> Unit)? = null
) {
    val isUser = message.role == MessageRole.USER
    val isError = message.isError

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        // Empty space instead of Sparkle emoji
        if (!isUser) {
            Spacer(modifier = Modifier.width(4.dp))
        }

        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(
                    if (isUser) {
                        RoundedCornerShape(
                            topStart = 20.dp,
                            topEnd = 20.dp,
                            bottomStart = 20.dp,
                            bottomEnd = 4.dp
                        )
                    } else {
                        RoundedCornerShape(0.dp)
                    }
                )
                .background(
                    when {
                        isError && isUser -> MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                        isUser -> MaterialTheme.colorScheme.surfaceVariant
                        else -> Color.Transparent
                    }
                )
                .padding(
                    horizontal = if (isUser) 16.dp else 0.dp,
                    vertical = if (isUser) 12.dp else 0.dp
                )
        ) {
            if (message.isStreaming && message.content.isEmpty()) {
                TypingIndicator()
            } else {
                val textColor = when {
                    isError -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                }

                SelectionContainer {
                    if (isUser) {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor
                        )
                    } else {
                        // Parse markdown into blocks: Text blocks (AnnotatedString, no layout
                        // teardown) and Table blocks (dedicated composable with horizontal scroll).
                        val codeBackground = MaterialTheme.colorScheme.surfaceVariant
                        val blocks = remember(message.content) {
                            parseMarkdownToBlocks(
                                markdown = message.content,
                                textColor = textColor,
                                codeBackground = codeBackground
                            )
                        }

                        Column {
                            for (block in blocks) {
                                when (block) {
                                    is MarkdownBlock.TextBlock -> {
                                        Text(
                                            text = block.annotatedString,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = textColor
                                        )
                                    }
                                    is MarkdownBlock.TableBlock -> {
                                        MarkdownTableView(
                                            headers = block.headers,
                                            rows = block.rows,
                                            textColor = textColor
                                        )
                                    }
                                    is MarkdownBlock.DividerBlock -> {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            color = textColor.copy(alpha = 0.2f)
                                        )
                                    }
                                    is MarkdownBlock.CodeBlock -> {
                                        val clipboardManager = LocalClipboardManager.current
                                        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                                        val codeBackground = if (isDark) Color(0xFF1E1E1E) else Color(0xFFF5F5F5)

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(codeBackground)
                                        ) {
                                            // Header
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = block.language.ifEmpty { "Code" },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                
                                                if (!message.isStreaming || block.code.isNotEmpty()) {
                                                    IconButton(
                                                        onClick = { clipboardManager.setText(AnnotatedString(block.code)) },
                                                        modifier = Modifier.size(24.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.ContentCopy,
                                                            contentDescription = "Copy code",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            
                                            // Code content
                                            val highlightedCode = remember(block.code, isDark) { highlightCode(block.code, isDark) }
                                            Text(
                                                text = highlightedCode,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                                ),
                                                color = textColor,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            
                            if (!message.isStreaming && message.content.isNotEmpty()) {
                                val clipboardManager = LocalClipboardManager.current
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    if (onModifyMessage != null) {
                                        IconButton(
                                            onClick = onModifyMessage,
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                                contentDescription = "Rewind and Edit",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { clipboardManager.setText(AnnotatedString(message.content)) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Copy message",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
