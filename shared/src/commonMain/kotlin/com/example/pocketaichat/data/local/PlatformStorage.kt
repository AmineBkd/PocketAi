package com.example.pocketaichat.data.local

/**
 * Platform-specific storage operations for model files.
 * Each platform provides paths appropriate to its sandbox/filesystem.
 */
expect class PlatformStorage {
    /** Get the directory path where model files are stored. */
    fun getModelsDirectory(): String

    /** Get available free space in bytes. */
    fun getAvailableSpaceBytes(): Long

    /** Delete a file at the given path. Returns true if successful. */
    fun deleteFile(path: String): Boolean

    /** Check if a file exists at the given path. */
    fun fileExists(path: String): Boolean

    /** Get the size of a file in bytes. Returns 0 if not found. */
    fun getFileSize(path: String): Long
}
