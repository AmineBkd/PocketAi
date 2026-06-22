package com.example.pocketaichat.data.local

import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSUserDomainMask
import platform.Foundation.NSFileSystemFreeSize
import platform.Foundation.NSString
import platform.Foundation.stringByAppendingPathComponent

actual class PlatformStorage {

    private val fileManager = NSFileManager.defaultManager

    actual fun getModelsDirectory(): String {
        val paths = NSSearchPathForDirectoriesInDomains(
            NSDocumentDirectory,
            NSUserDomainMask,
            true
        )
        val documentsDir = paths.firstOrNull() as? String ?: ""
        val modelsDir = (documentsDir as NSString).stringByAppendingPathComponent("models")

        if (!fileManager.fileExistsAtPath(modelsDir)) {
            fileManager.createDirectoryAtPath(
                modelsDir,
                withIntermediateDirectories = true,
                attributes = null,
                error = null
            )
        }
        return modelsDir
    }

    actual fun getAvailableSpaceBytes(): Long {
        return try {
            val paths = NSSearchPathForDirectoriesInDomains(
                NSDocumentDirectory,
                NSUserDomainMask,
                true
            )
            val documentsDir = paths.firstOrNull() as? String ?: return 0L
            val attrs = fileManager.attributesOfFileSystemForPath(documentsDir, error = null)
            val freeSize = attrs?.get(NSFileSystemFreeSize) as? Long
            freeSize ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    actual fun deleteFile(path: String): Boolean {
        return try {
            fileManager.removeItemAtPath(path, error = null)
        } catch (e: Exception) {
            false
        }
    }

    actual fun fileExists(path: String): Boolean {
        return fileManager.fileExistsAtPath(path)
    }

    actual fun getFileSize(path: String): Long {
        return try {
            val attrs = fileManager.attributesOfItemAtPath(path, error = null)
            val size = attrs?.get("NSFileSize") as? Long
            size ?: 0L
        } catch (e: Exception) {
            0L
        }
    }
}
