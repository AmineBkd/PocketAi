package com.example.pocketaichat.data.local

import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.stringByAppendingPathComponent
import platform.Foundation.writeToFile

actual class FileExporter {
    actual fun exportMarkdown(filename: String, content: String): Boolean {
        return try {
            val fileManager = NSFileManager.defaultManager
            val documentDirectory = fileManager.URLsForDirectory(NSDocumentDirectory, NSUserDomainMask).first() as NSURL
            val path = documentDirectory.path?.stringByAppendingPathComponent(filename) ?: return false
            
            val nsString = content as NSString
            nsString.writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
