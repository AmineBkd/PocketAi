package com.example.pocketaichat.ui.screen.chat.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

@Composable
actual fun FilePicker(
    show: Boolean,
    onFilePicked: (filename: String, content: String) -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(show) {
        if (show) {
            onDismiss()
        }
    }
}
