package com.example.pocketaichat.ui.screen.chat.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

/**
 * Represents a parsed block of markdown content.
 * Text blocks render as AnnotatedString (no layout teardown).
 * Table blocks render as a dedicated composable with horizontal scroll.
 */
sealed class MarkdownBlock {
    data class TextBlock(val annotatedString: AnnotatedString) : MarkdownBlock()
    data class TableBlock(
        val headers: List<String>,
        val rows: List<List<String>>
    ) : MarkdownBlock()
    data object DividerBlock : MarkdownBlock()
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock()
}

/**
 * Parses markdown into a list of blocks.
 * Adjacent non-table lines are merged into a single TextBlock.
 * Table lines are grouped into TableBlocks.
 */
fun parseMarkdownToBlocks(
    markdown: String,
    textColor: Color,
    codeBackground: Color
): List<MarkdownBlock> {
    val blocks = mutableListOf<MarkdownBlock>()
    val lines = markdown.lines()
    var i = 0

    // Buffer for accumulating text lines into a single TextBlock
    val textBuffer = mutableListOf<String>()

    fun flushTextBuffer() {
        if (textBuffer.isNotEmpty()) {
            val annotated = buildAnnotatedStringFromLines(textBuffer.toList(), textColor, codeBackground)
            blocks.add(MarkdownBlock.TextBlock(annotated))
            textBuffer.clear()
        }
    }

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trimStart()

        // --- Detect horizontal rules ---
        if (isHorizontalRule(line)) {
            flushTextBuffer()
            blocks.add(MarkdownBlock.DividerBlock)
            i++
            continue
        }

        // --- Detect table: a line starting with | ---
        if (trimmed.startsWith("|") && trimmed.endsWith("|")) {
            // Look ahead to see if this is a real table (at least header + separator)
            val tableLines = mutableListOf<String>()
            var j = i
            while (j < lines.size && lines[j].trimStart().startsWith("|")) {
                tableLines.add(lines[j].trim())
                j++
            }

            // A valid table needs at least 2 rows (header + separator)
            if (tableLines.size >= 2 && isTableSeparator(tableLines[1])) {
                flushTextBuffer()
                val table = parseTable(tableLines)
                if (table != null) {
                    blocks.add(table)
                }
                i = j
                continue
            }
        }

        // --- Code blocks ---
        if (trimmed.startsWith("```")) {
            flushTextBuffer()
            val language = trimmed.removePrefix("```").trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                codeLines.add(lines[i])
                i++
            }
            if (i < lines.size) {
                i++
            }
            blocks.add(MarkdownBlock.CodeBlock(language, codeLines.joinToString("\n")))
            continue
        }

        // Everything else → text buffer
        textBuffer.add(line)
        i++
    }

    flushTextBuffer()
    return blocks
}

/**
 * For backward compat: parse markdown that has no tables into a single AnnotatedString.
 */
fun parseMarkdownToAnnotatedString(
    markdown: String,
    textColor: Color,
    codeBackground: Color
): AnnotatedString {
    return buildAnnotatedStringFromLines(markdown.lines(), textColor, codeBackground)
}

// ─── Internal helpers ───────────────────────────────────────────────────────

private fun isHorizontalRule(line: String): Boolean {
    val noSpaces = line.trim().replace(" ", "").replace("\t", "")
    if (noSpaces.length < 3) return false
    val first = noSpaces.first()
    if (first != '-' && first != '*' && first != '_') return false
    return noSpaces.all { it == first }
}

private fun isTableSeparator(line: String): Boolean {
    val cleaned = line.trim().removePrefix("|").removeSuffix("|")
    return cleaned.split("|").all { cell ->
        cell.trim().matches(Regex("^:?-{1,}:?$"))
    }
}

private fun parseTable(lines: List<String>): MarkdownBlock.TableBlock? {
    if (lines.size < 2) return null

    val headers = parseTableRow(lines[0])
    // Skip separator line (index 1)
    val rows = mutableListOf<List<String>>()
    for (k in 2 until lines.size) {
        val row = parseTableRow(lines[k])
        if (row.isNotEmpty()) {
            rows.add(row)
        }
    }
    return MarkdownBlock.TableBlock(headers = headers, rows = rows)
}

private fun parseTableRow(line: String): List<String> {
    val cleaned = line.trim()
    // Remove leading and trailing pipes, then split on |
    val inner = if (cleaned.startsWith("|")) cleaned.substring(1) else cleaned
    val final = if (inner.endsWith("|")) inner.substring(0, inner.length - 1) else inner
    return final.split("|").map { it.trim() }
}

/**
 * Builds an AnnotatedString from a list of raw markdown lines.
 * Handles headings, code blocks, bullet lists, numbered lists, etc.
 */
private fun buildAnnotatedStringFromLines(
    lines: List<String>,
    textColor: Color,
    codeBackground: Color
): AnnotatedString {
    return buildAnnotatedString {
        var i = 0

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trimStart()

            // --- Code blocks ---
            if (trimmed.startsWith("```")) {
                val codeLines = mutableListOf<String>()
                i++ // skip opening ```
                while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size) i++ // skip closing ```

                withStyle(SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    background = codeBackground,
                    fontSize = 13.sp
                )) {
                    append(codeLines.joinToString("\n"))
                }
                append("\n\n")
                continue
            }

            // --- Headings ---
            if (trimmed.startsWith("###### ")) {
                val headingText = trimmed.removePrefix("###### ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp)) {
                    appendInlineMarkdown(headingText, textColor, codeBackground)
                }
                append("\n\n")
                i++
                continue
            }
            if (trimmed.startsWith("##### ")) {
                val headingText = trimmed.removePrefix("##### ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp)) {
                    appendInlineMarkdown(headingText, textColor, codeBackground)
                }
                append("\n\n")
                i++
                continue
            }
            if (trimmed.startsWith("#### ")) {
                val headingText = trimmed.removePrefix("#### ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp)) {
                    appendInlineMarkdown(headingText, textColor, codeBackground)
                }
                append("\n\n")
                i++
                continue
            }
            if (trimmed.startsWith("### ")) {
                val headingText = trimmed.removePrefix("### ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp)) {
                    appendInlineMarkdown(headingText, textColor, codeBackground)
                }
                append("\n\n")
                i++
                continue
            }
            if (trimmed.startsWith("## ")) {
                val headingText = trimmed.removePrefix("## ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp)) {
                    appendInlineMarkdown(headingText, textColor, codeBackground)
                }
                append("\n\n")
                i++
                continue
            }
            if (trimmed.startsWith("# ")) {
                val headingText = trimmed.removePrefix("# ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp)) {
                    appendInlineMarkdown(headingText, textColor, codeBackground)
                }
                append("\n\n")
                i++
                continue
            }

            // --- Horizontal rule ---
            if (trimmed.matches(Regex("^[-*_]{3,}$"))) {
                append("─".repeat(30))
                append("\n\n")
                i++
                continue
            }

            // --- Bullet lists ---
            if (trimmed.matches(Regex("^[*\\-+]\\s+.*"))) {
                val content = trimmed.replaceFirst(Regex("^[*\\-+]\\s+"), "")
                append("  •  ")
                appendInlineMarkdown(content, textColor, codeBackground)
                append("\n")
                i++
                continue
            }

            // --- Numbered lists ---
            if (trimmed.matches(Regex("^\\d+\\.\\s+.*"))) {
                val match = Regex("^(\\d+\\.)\\s+(.*)").find(trimmed)
                if (match != null) {
                    val (number, content) = match.destructured
                    append("  $number  ")
                    appendInlineMarkdown(content, textColor, codeBackground)
                    append("\n")
                }
                i++
                continue
            }

            // --- Empty line ---
            if (trimmed.isEmpty()) {
                append("\n")
                i++
                continue
            }

            // --- Regular paragraph ---
            appendInlineMarkdown(line, textColor, codeBackground)
            append("\n")
            i++
        }
    }
}

/**
 * Public helper: parses inline markdown (bold, italic, code, etc.) into an AnnotatedString.
 * Used by MarkdownTableView to style cell content.
 */
fun parseInlineMarkdown(
    text: String,
    textColor: Color,
    codeBackground: Color
): AnnotatedString {
    return buildAnnotatedString {
        appendInlineMarkdown(text, textColor, codeBackground)
    }
}

/**
 * Parses inline markdown tokens: bold, italic, bold-italic, inline code, strikethrough, links.
 */
private fun AnnotatedString.Builder.appendInlineMarkdown(
    text: String,
    textColor: Color,
    codeBackground: Color
) {
    // Pattern order matters: longest/most-specific first
    val inlinePattern = Regex(
        """(\*\*\*(.+?)\*\*\*)|""" +           // ***bold italic***
        """(\*\*(.+?)\*\*)|""" +                 // **bold**
        """(__(.+?)__)|""" +                      // __bold__
        """(\*(.+?)\*)|""" +                      // *italic*
        """(_(.+?)_)|""" +                        // _italic_
        """(~~(.+?)~~)|""" +                      // ~~strikethrough~~
        """(`(.+?)`)|""" +                        // `code`
        """(\[(.+?)\]\((.+?)\))"""               // [link](url)
    )

    var lastIndex = 0
    val matches = inlinePattern.findAll(text)

    for (match in matches) {
        if (match.range.first > lastIndex) {
            append(text.substring(lastIndex, match.range.first))
        }

        when {
            match.groups[2] != null -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                    append(match.groups[2]!!.value)
                }
            }
            match.groups[4] != null -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(match.groups[4]!!.value)
                }
            }
            match.groups[6] != null -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(match.groups[6]!!.value)
                }
            }
            match.groups[8] != null -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(match.groups[8]!!.value)
                }
            }
            match.groups[10] != null -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(match.groups[10]!!.value)
                }
            }
            match.groups[12] != null -> {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                    append(match.groups[12]!!.value)
                }
            }
            match.groups[14] != null -> {
                withStyle(SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    background = codeBackground,
                    fontSize = 13.sp
                )) {
                    append(" ${match.groups[14]!!.value} ")
                }
            }
            match.groups[16] != null -> {
                withStyle(SpanStyle(
                    color = Color(0xFF64B5F6),
                    textDecoration = TextDecoration.Underline
                )) {
                    append(match.groups[16]!!.value)
                }
            }
        }

        lastIndex = match.range.last + 1
    }

    if (lastIndex < text.length) {
        append(text.substring(lastIndex))
    }
}
