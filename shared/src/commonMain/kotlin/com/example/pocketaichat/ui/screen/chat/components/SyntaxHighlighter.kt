package com.example.pocketaichat.ui.screen.chat.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

private val KeywordColor = Color(0xFFCC7832)
private val StringColor = Color(0xFF6A8759)
private val CommentColor = Color(0xFF808080)
private val NumberColor = Color(0xFF6897BB)

private val syntaxRegex = Regex(
    "(//.*|#.*|/\\*[\\s\\S]*?\\*/)|(\"(?:\\\\[\\s\\S]|[^\\\\\"])*\"|'(?:\\\\[\\s\\S]|[^\\\\'])*')|(\\b(?:fun|val|var|class|interface|object|def|import|from|return|if|else|for|while|try|catch|true|false|null|let|const|public|private|protected|static|new|function|export|default|await|async|switch|case|break|continue|yield|int|char|struct|void|bool|float|double|include|define|typedef|sizeof|namespace|String|List|Map|Set)\\b)|(<[/?]?[a-zA-Z0-9_-]+>)|(\\b\\d+\\b)"
)

fun highlightCode(code: String): AnnotatedString {
    return buildAnnotatedString {
        append(code)
        
        val matches = syntaxRegex.findAll(code)
        
        for (match in matches) {
            val range = match.range
            
            if (match.groups[1] != null) {
                addStyle(SpanStyle(color = CommentColor), range.first, range.last + 1)
            } else if (match.groups[2] != null) {
                addStyle(SpanStyle(color = StringColor), range.first, range.last + 1)
            } else if (match.groups[3] != null) {
                addStyle(SpanStyle(color = KeywordColor, fontWeight = FontWeight.Bold), range.first, range.last + 1)
            } else if (match.groups[4] != null) {
                addStyle(SpanStyle(color = KeywordColor), range.first, range.last + 1) // XML tags
            } else if (match.groups[5] != null) {
                addStyle(SpanStyle(color = NumberColor), range.first, range.last + 1)
            }
        }
    }
}
