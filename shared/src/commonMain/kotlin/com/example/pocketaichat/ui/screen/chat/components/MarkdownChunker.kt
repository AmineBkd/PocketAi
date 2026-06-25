package com.example.pocketaichat.ui.screen.chat.components

data class MarkdownChunks(
    val stable: String,
    val active: String
)

/**
 * Splits a streaming markdown text into a "stable" chunk (which can be safely rendered as Markdown
 * and won't change) and an "active" chunk (which is currently being typed and should be rendered
 * as plain Text to avoid expensive Markdown AST recalculations on every character).
 *
 * It only splits on newlines (\n) to ensure that the Compose Column layout natively matches
 * the visual line breaks. It also ensures it never splits inside a code block.
 */
fun splitMarkdownForStreaming(text: String, isStreaming: Boolean): MarkdownChunks {
    if (!isStreaming) {
        return MarkdownChunks(stable = text, active = "")
    }

    // If there are no newlines, the whole thing is active (typing on the first line)
    if (!text.contains("\n")) {
        return MarkdownChunks(stable = "", active = text)
    }

    val lines = text.split("\n")
    var inCodeBlock = false
    var lastSafeLineIndex = -1

    for (i in 0 until lines.lastIndex) {
        val line = lines[i]
        if (line.trimStart().startsWith("```")) {
            inCodeBlock = !inCodeBlock
        }

        if (!inCodeBlock) {
            lastSafeLineIndex = i
        }
    }

    return if (lastSafeLineIndex == -1) {
        // No safe boundary found before the last line
        MarkdownChunks(stable = "", active = text)
    } else {
        // Reconstruct the stable part
        val stableLines = lines.subList(0, lastSafeLineIndex + 1)
        val activeLines = lines.subList(lastSafeLineIndex + 1, lines.size)
        
        val stablePart = stableLines.joinToString("\n") + "\n"
        val activePart = activeLines.joinToString("\n")
        
        MarkdownChunks(stable = stablePart, active = activePart)
    }
}
