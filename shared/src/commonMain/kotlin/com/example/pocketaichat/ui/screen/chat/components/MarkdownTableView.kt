package com.example.pocketaichat.ui.screen.chat.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Renders a markdown table as a proper grid layout with horizontal scroll.
 * Column widths are calculated from the widest content in each column
 * so headers and body cells always align perfectly.
 */
@Composable
fun MarkdownTableView(
    headers: List<String>,
    rows: List<List<String>>,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val codeBackground = MaterialTheme.colorScheme.surfaceVariant
    val headerBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    val rowBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.3f)
    val altRowBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)

    val columnCount = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)

    // Calculate a fixed width per column based on the longest text across header + all rows.
    // ~7dp per char + 16dp padding, clamped between 40dp and 280dp.
    val columnWidths = remember(headers, rows) {
        (0 until columnCount).map { col ->
            val headerLen = headers.getOrElse(col) { "" }.length
            val maxBodyLen = rows.maxOfOrNull { it.getOrElse(col) { "" }.length } ?: 0
            val maxLen = maxOf(headerLen, maxBodyLen)
            maxOf(40, minOf(280, (maxLen * 7.5).toInt() + 16)).dp
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .horizontalScrollbar(scrollState, color = MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier.horizontalScroll(scrollState)
        ) {
            // Header row
            Row(modifier = Modifier.background(headerBg)) {
                for (col in 0 until columnCount) {
                    Box(
                        modifier = Modifier
                            .width(columnWidths[col])
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        val headerText = headers.getOrElse(col) { "" }
                        val styled = remember(headerText) {
                            parseInlineMarkdown(headerText, textColor, codeBackground)
                        }
                        Text(
                            text = styled,
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = dividerColor, thickness = 1.dp)

            // Data rows
            rows.forEachIndexed { rowIndex, row ->
                Row(
                    modifier = Modifier
                        .background(if (rowIndex % 2 == 0) rowBg else altRowBg)
                ) {
                    for (col in 0 until columnCount) {
                        Box(
                            modifier = Modifier
                                .width(columnWidths[col])
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            val cellText = row.getOrElse(col) { "" }
                            val styled = remember(cellText) {
                                parseInlineMarkdown(cellText, textColor, codeBackground)
                            }
                            Text(
                                text = styled,
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColor,
                                fontWeight = FontWeight.Normal,
                                fontSize = 13.sp,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (rowIndex < rows.lastIndex) {
                    HorizontalDivider(color = dividerColor, thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
private fun Modifier.horizontalScrollbar(
    state: ScrollState,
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
    
    val showScrollbar = isScrollInProgress || !hasScrolled || state.value == 0 || state.value == state.maxValue
    
    val alpha by animateFloatAsState(
        targetValue = if (showScrollbar) 0.5f else 0f,
        animationSpec = tween(durationMillis = if (showScrollbar) 150 else 1000)
    )
    
    return this.drawWithContent {
        drawContent()
        if (state.maxValue > 0 && alpha > 0f) {
            val visibleWidth = size.width
            val contentWidth = visibleWidth + state.maxValue
            val scrollbarWidth = (visibleWidth / contentWidth) * visibleWidth
            val offsetX = (state.value.toFloat() / state.maxValue) * (visibleWidth - scrollbarWidth)
            
            drawRoundRect(
                color = color,
                alpha = alpha,
                topLeft = Offset(offsetX, size.height - thickness.toPx() - 4.dp.toPx()),
                size = Size(scrollbarWidth, thickness.toPx()),
                cornerRadius = CornerRadius(thickness.toPx() / 2, thickness.toPx() / 2)
            )
        }
    }
}
