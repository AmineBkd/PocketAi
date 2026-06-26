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

@Composable
fun MessageBubble(
    message: ChatMessage,
    modifier: Modifier = Modifier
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
                            }
                        }
                    }
                }
            }
        }
    }
}
