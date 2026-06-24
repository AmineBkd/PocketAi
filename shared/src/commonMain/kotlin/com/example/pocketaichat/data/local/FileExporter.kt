package com.example.pocketaichat.data.local

/**
 * Platform-specific utility for exporting files (like markdown) to the device.
 */
expect class FileExporter {
    /**
     * Exports the given text content to a file with the specified filename.
     * @param filename the name of the file to save (e.g. "chat.md")
     * @param content the raw string content of the file
     * @return true if successful, false otherwise
     */
    fun exportMarkdown(filename: String, content: String): Boolean
}
