package com.example.pocketaichat.ui.screen.chat.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

// Dark Mode Colors
private val DarkKeywordColor = Color(0xFFCC7832)
private val DarkStringColor = Color(0xFF6A8759)
private val DarkCommentColor = Color(0xFF808080)
private val DarkNumberColor = Color(0xFF6897BB)

// Light Mode Colors
private val LightKeywordColor = Color(0xFF0033B3)
private val LightStringColor = Color(0xFF067D17)
private val LightCommentColor = Color(0xFF8C8C8C)
private val LightNumberColor = Color(0xFF1750EB)

private val syntaxRegex = Regex(
    "(//.*|#.*|/\\*[\\s\\S]*?\\*/)|(\"(?:\\\\[\\s\\S]|[^\\\\\"])*\"|'(?:\\\\[\\s\\S]|[^\\\\'])*')|(\\b(?:fun|val|var|class|interface|object|def|import|from|return|if|else|for|while|try|catch|true|false|null|let|const|public|private|protected|static|new|function|export|default|await|async|switch|case|break|continue|yield|int|char|struct|void|bool|float|double|include|define|typedef|sizeof|namespace|String|List|Map|Set)\\b)|(<[/?]?[a-zA-Z0-9_-]+>)|(\\b\\d+\\b)"
)

fun highlightCode(code: String, isDarkTheme: Boolean): AnnotatedString {
    val keywordColor = if (isDarkTheme) DarkKeywordColor else LightKeywordColor
    val stringColor = if (isDarkTheme) DarkStringColor else LightStringColor
    val commentColor = if (isDarkTheme) DarkCommentColor else LightCommentColor
    val numberColor = if (isDarkTheme) DarkNumberColor else LightNumberColor

    return buildAnnotatedString {
        append(code)
        
        val matches = syntaxRegex.findAll(code)
        
        for (match in matches) {
            val range = match.range
            
            if (match.groups[1] != null) {
                addStyle(SpanStyle(color = commentColor), range.first, range.last + 1)
            } else if (match.groups[2] != null) {
                addStyle(SpanStyle(color = stringColor), range.first, range.last + 1)
            } else if (match.groups[3] != null) {
                addStyle(SpanStyle(color = keywordColor, fontWeight = FontWeight.Bold), range.first, range.last + 1)
            } else if (match.groups[4] != null) {
                addStyle(SpanStyle(color = keywordColor), range.first, range.last + 1) // XML tags
            } else if (match.groups[5] != null) {
                addStyle(SpanStyle(color = numberColor), range.first, range.last + 1)
            }
        }
    }
}
