package com.example.pocketaichat.ui.screen.chat.components

import androidx.compose.runtime.Composable

@Composable
expect fun FilePicker(
    show: Boolean,
    onFilePicked: (filename: String, content: String) -> Unit,
    onDismiss: () -> Unit
)
