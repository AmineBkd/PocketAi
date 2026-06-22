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
     */
    fun downloadModel(
        modelId: String,
        downloadUrl: String
    ): Flow<DownloadState> = channelFlow {
        send(DownloadState.Queued)

        try {
            val modelsDir = platformStorage.getModelsDirectory()
            val targetPath = "$modelsDir/$modelId.task"
            val tempPath = "$targetPath.tmp"

            val filePath = tempPath.toPath()
            
            httpClient.prepareGet(downloadUrl) {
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
     * Cancel is handled via coroutine cancellation.
     * The collecting coroutine should be cancelled to stop the download.
     */
}
