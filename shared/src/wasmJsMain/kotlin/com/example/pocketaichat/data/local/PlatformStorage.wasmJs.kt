package com.example.pocketaichat.data.local

actual class PlatformStorage {
    actual fun getModelsDirectory(): String = "/models"
    actual fun getAvailableSpaceBytes(): Long = 5_000_000_000L
    actual fun deleteFile(path: String): Boolean = false
    actual fun fileExists(path: String): Boolean = false
    actual fun getFileSize(path: String): Long = 0L
}
