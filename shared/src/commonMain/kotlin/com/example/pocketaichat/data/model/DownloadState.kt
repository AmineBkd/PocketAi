package com.example.pocketaichat.data.model

sealed class DownloadState {
    data object Idle : DownloadState()
    data object Queued : DownloadState()
    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytes: Long
    ) : DownloadState() {
        val progress: Float
            get() = if (totalBytes > 0) {
                (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else 0f

        val progressPercent: Int
            get() = (progress * 100).toInt()

        val formattedProgress: String
            get() {
                val gb = totalBytes / 1_000_000_000.0
                return if (gb >= 1.0) {
                    val downloadedGb = bytesDownloaded / 1_000_000_000.0
                    "%.1f GB / %.1f GB".format(downloadedGb, gb)
                } else {
                    val downloadedMb = bytesDownloaded / 1_000_000.0
                    val totalMb = totalBytes / 1_000_000.0
                    "%.0f MB / %.0f MB".format(downloadedMb, totalMb)
                }
            }
    }

    data class Completed(val localPath: String) : DownloadState()
    data class Failed(val error: String) : DownloadState()
    data object Cancelled : DownloadState()
}
