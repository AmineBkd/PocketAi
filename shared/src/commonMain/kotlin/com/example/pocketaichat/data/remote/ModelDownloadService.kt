package com.example.pocketaichat.data.remote

import com.example.pocketaichat.data.local.PlatformStorage
import com.example.pocketaichat.data.model.DownloadState
import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.client.plugins.onDownload
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.buffer

class ModelDownloadService(
    private val httpClient: HttpClient,
    private val platformStorage: PlatformStorage
) {
    /**
     * Downloads a model file and emits DownloadState updates.
     * The file is streamed to disk to avoid loading the entire model into memory.
     * Supports Google Drive direct download URLs (with virus scan confirmation).
     */
    fun downloadModel(
        modelId: String,
        downloadUrl: String,
        fileExtension: String = "task"
    ): Flow<DownloadState> = channelFlow {
        send(DownloadState.Queued)

        try {
            val modelsDir = platformStorage.getModelsDirectory()
            val targetPath = "$modelsDir/$modelId.$fileExtension"
            val tempPath = "$targetPath.tmp"

            val filePath = tempPath.toPath()

            // Resolve the actual download URL
            // Google Drive may serve a virus-scan warning page for large files.
            // The URL format we use already includes confirm=t which bypasses this
            // for files shared publicly via drive.usercontent.google.com
            val resolvedUrl = resolveDownloadUrl(downloadUrl)

            httpClient.prepareGet(resolvedUrl) {
                onDownload { bytesSentTotal, contentLength ->
                    send(
                        DownloadState.Downloading(
                            bytesDownloaded = bytesSentTotal,
                            totalBytes = contentLength ?: 0L
                        )
                    )
                }
            }.execute { response ->
                if (!response.status.isSuccess()) {
                    throw Exception("HTTP Error: ${response.status.value} ${response.status.description}")
                }

                // Verify we're not getting an HTML page instead of a binary file
                val contentType = response.headers["Content-Type"] ?: ""
                if (contentType.contains("text/html")) {
                    throw Exception("Download returned HTML instead of model file. The download link may have expired or requires authentication.")
                }

                // Write the response body to a temp file, then rename
                val channel: ByteReadChannel = response.bodyAsChannel()

                val expectedLength = response.contentLength() ?: 0L
                var actualLength = 0L

                FileSystem.SYSTEM.sink(filePath).buffer().use { sink ->
                    val buffer = ByteArray(8192)
                    while (!channel.isClosedForRead) {
                        val bytesRead = channel.readAvailable(buffer)
                        if (bytesRead > 0) {
                            sink.write(buffer, 0, bytesRead)
                            actualLength += bytesRead
                        }
                    }
                }

                if (expectedLength > 0 && actualLength != expectedLength) {
                    FileSystem.SYSTEM.delete(filePath)
                    throw Exception("Incomplete download: got $actualLength bytes, expected $expectedLength bytes")
                }
            }

            // Rename temp file to final destination
            val finalPath = targetPath.toPath()
            FileSystem.SYSTEM.atomicMove(filePath, finalPath)

            send(DownloadState.Completed(targetPath))

        } catch (e: CancellationException) {
            send(DownloadState.Cancelled)
            throw e
        } catch (e: Exception) {
            send(DownloadState.Failed(e.message ?: "Unknown download error"))
        }
    }

    /**
     * Resolves Google Drive share links to direct download URLs.
     * Converts standard share links like:
     *   https://drive.google.com/file/d/FILE_ID/view?usp=share_link
     * to direct download URLs:
     *   https://drive.usercontent.google.com/download?id=FILE_ID&export=download&confirm=t
     *
     * URLs that are already in direct-download format are returned as-is.
     */
    private fun resolveDownloadUrl(url: String): String {
        // Already a direct download URL
        if (url.contains("drive.usercontent.google.com")) {
            return url
        }

        // Standard Google Drive share link format:
        // https://drive.google.com/file/d/FILE_ID/view?usp=share_link
        val driveFileRegex = Regex("""drive\.google\.com/file/d/([a-zA-Z0-9_-]+)""")
        val match = driveFileRegex.find(url)
        if (match != null) {
            val fileId = match.groupValues[1]
            return "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"
        }

        // Google Drive uc?export=download format
        val ucRegex = Regex("""drive\.google\.com/uc\?.*id=([a-zA-Z0-9_-]+)""")
        val ucMatch = ucRegex.find(url)
        if (ucMatch != null) {
            val fileId = ucMatch.groupValues[1]
            return "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"
        }

        // Not a Drive link, return as-is
        return url
    }

    /**
     * Cancel is handled via coroutine cancellation.
     * The collecting coroutine should be cancelled to stop the download.
     */
}
