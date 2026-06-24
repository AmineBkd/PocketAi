package com.example.pocketaichat.data.local

import kotlinx.browser.document
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.url.URL
import org.w3c.files.Blob
import org.w3c.files.BlobPropertyBag

actual class FileExporter {
    actual fun exportMarkdown(filename: String, content: String): Boolean {
        return try {
            val blob = Blob(arrayOf(content), BlobPropertyBag(type = "text/markdown"))
            val url = URL.createObjectURL(blob)
            val anchor = document.createElement("a") as HTMLAnchorElement
            anchor.href = url
            anchor.download = filename
            document.body?.appendChild(anchor)
            anchor.click()
            document.body?.removeChild(anchor)
            URL.revokeObjectURL(url)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
