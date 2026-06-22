package com.example.pocketaichat.data.local

/**
 * Web PlatformStorage using browser localStorage/OPFS concepts.
 * Full OPFS integration pending — currently provides stub paths.
 */
actual class PlatformStorage {

    actual fun getModelsDirectory(): String {
        // On web, models are stored in OPFS (Origin Private File System)
        return "/models"
    }

    actual fun getAvailableSpaceBytes(): Long {
        // Browser storage estimation via StorageManager API
        // TODO: js("navigator.storage.estimate()") returns { quota, usage }
        return 5_000_000_000L // Assume 5GB default
    }

    actual fun deleteFile(path: String): Boolean {
        // TODO: OPFS file deletion via JS interop
        return false
    }

    actual fun fileExists(path: String): Boolean {
        // TODO: OPFS file existence check
        return false
    }

    actual fun getFileSize(path: String): Long {
        // TODO: OPFS file size query
        return 0L
    }
}
