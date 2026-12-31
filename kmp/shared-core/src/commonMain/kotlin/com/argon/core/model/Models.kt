package com.argon.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class MainTab {
    DOWNLOADS,
    FLOW,
    HISTORY,
    BROWSER,
    SETTINGS,
}

@Serializable
enum class AppLanguage {
    AR,
    EN,
}

@Serializable
enum class AppThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

@Serializable
enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    ERROR,
    CANCELLED,
}

@Serializable
enum class DownloadFilter {
    ALL,
    ACTIVE,
    PAUSED,
    COMPLETED,
    ERROR,
}

@Serializable
enum class MediaCategory {
    ALL,
    VIDEO,
    AUDIO,
    ARCHIVE,
    DOCUMENT,
    SOFTWARE,
    IMAGE,
    OTHER,
}

@Serializable
enum class FlowTransferDirection {
    SEND,
    RECEIVE,
}

@Serializable
enum class FlowTransferKind {
    FILE,
    TEXT,
}

@Serializable
enum class FlowTransferStatus {
    PENDING,
    ACTIVE,
    COMPLETED,
    FAILED,
    CANCELLED,
}

@Serializable
enum class ProxyMode {
    SYSTEM,
    NONE,
    CUSTOM,
}

@Serializable
data class DownloadTask(
    val id: String,
    val filename: String,
    val url: String,
    val originalUrl: String = url,
    val savePath: String = "",
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Double = 0.0,
    val etaSeconds: Long = 0L,
    val errorMessage: String? = null,
    val category: MediaCategory = MediaCategory.OTHER,
    val chunksCount: Int = 8,
    val completedChunks: Int = 0,
    val priority: Int = 0,
    val queueName: String = "default",
    val resumeNotice: String? = null,
    val checksumExpected: String? = null,
    val checksumActual: String? = null,
    val checksumVerified: Boolean? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
    val mediaTitle: String? = null,
    val mediaQuality: String? = null,
    val isAudioOnly: Boolean = false,
) {
    val progress: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toDouble() / totalBytes.toDouble()).coerceIn(0.0, 1.0).toFloat()
        } else {
            0f
        }

    val isActive: Boolean
        get() = status == DownloadStatus.DOWNLOADING || status == DownloadStatus.QUEUED

    val isCompleted: Boolean
        get() = status == DownloadStatus.COMPLETED

    val isError: Boolean
        get() = status == DownloadStatus.ERROR
}

@Serializable
data class DownloadStats(
    val activeCount: Int = 0,
    val queuedCount: Int = 0,
    val pausedCount: Int = 0,
    val completedCount: Int = 0,
    val errorCount: Int = 0,
    val totalCount: Int = 0,
    val totalSpeedBytesPerSec: Double = 0.0,
    val totalDownloadedBytes: Long = 0L,
    val totalRemainingBytes: Long = 0L,
    val speedHistory: List<Double> = emptyList(),
)

@Serializable
data class FlowPeer(
    val id: String,
    val name: String,
    val address: String,
    val trusted: Boolean = false,
    val online: Boolean = false,
    val isPairingPending: Boolean = false,
)

@Serializable
data class FlowPairingRequest(
    val id: String,
    val peerName: String,
    val code: String,
)

@Serializable
data class FlowIncomingRequest(
    val id: String,
    val peerName: String,
    val name: String,
    val kind: FlowTransferKind = FlowTransferKind.FILE,
    val size: Long = 0L,
)

@Serializable
data class FlowTransfer(
    val id: String,
    val peerName: String,
    val name: String,
    val direction: FlowTransferDirection = FlowTransferDirection.RECEIVE,
    val kind: FlowTransferKind = FlowTransferKind.FILE,
    val status: FlowTransferStatus = FlowTransferStatus.PENDING,
    val bytes: Long = 0L,
    val total: Long = 0L,
    val speedBytesPerSec: Double = 0.0,
    val errorMessage: String? = null,
    val createdAtEpochMs: Long = 0L,
) {
    val progress: Float
        get() = if (total > 0L) {
            (bytes.toDouble() / total.toDouble()).coerceIn(0.0, 1.0).toFloat()
        } else {
            0f
        }

    val isTerminal: Boolean
        get() = status == FlowTransferStatus.COMPLETED ||
            status == FlowTransferStatus.FAILED ||
            status == FlowTransferStatus.CANCELLED
}

@Serializable
data class FlowClipboardEntry(
    val id: String,
    val peerName: String,
    val text: String,
    val receivedAtEpochMs: Long = 0L,
)

@Serializable
data class FlowSnapshot(
    val enabled: Boolean = false,
    val running: Boolean = false,
    val deviceName: String = "ARGON Device",
    val listenAddress: String = "127.0.0.1:41524",
    val peers: List<FlowPeer> = emptyList(),
    val pendingPairings: List<FlowPairingRequest> = emptyList(),
    val incomingRequests: List<FlowIncomingRequest> = emptyList(),
    val transfers: List<FlowTransfer> = emptyList(),
    val clipboardHistory: List<FlowClipboardEntry> = emptyList(),
    val lastError: String? = null,
)

@Serializable
data class DownloaderSnapshot(
    val tasks: List<DownloadTask> = emptyList(),
    val stats: DownloadStats = DownloadStats(),
    val globalSpeedLimitBytesPerSec: Long = 0L,
    val engineReady: Boolean = true,
    val lastError: String? = null,
)

@Serializable
data class HistoryEntry(
    val id: String,
    val taskId: String,
    val filename: String,
    val url: String,
    val category: MediaCategory = MediaCategory.OTHER,
    val totalBytes: Long = 0L,
    val completedAtEpochMs: Long = 0L,
    val status: DownloadStatus = DownloadStatus.COMPLETED,
    val savePath: String = "",
)

@Serializable
data class AppSettings(
    val language: AppLanguage = AppLanguage.AR,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val deviceName: String = "ARGON Desktop",
    val downloadDirectory: String = "Downloads/ARGON",
    val maxConcurrentDownloads: Int = 3,
    val defaultSegments: Int = 8,
    val speedLimitBytesPerSec: Long = 0L,
    val wifiOnly: Boolean = false,
    val clipboardWatcherEnabled: Boolean = true,
    val autostartEnabled: Boolean = false,
    val flowEnabled: Boolean = false,
    val flowAutoAcceptTrusted: Boolean = false,
    val proxyMode: ProxyMode = ProxyMode.SYSTEM,
    val proxyUrl: String = "",
    val customUserAgent: String = "",
    val notificationsEnabled: Boolean = true,
    val ytDlpPath: String = "yt-dlp",
    val ffmpegPath: String = "ffmpeg",
    val checkUpdatesAutomatically: Boolean = true,
    val ignoredVersion: String? = null,
)

@Serializable
data class StatusNotice(
    val id: Long,
    val message: String,
    val isError: Boolean = false,
)

fun computeDownloadStats(
    tasks: List<DownloadTask>,
    speedHistory: List<Double> = emptyList(),
): DownloadStats {
    var active = 0
    var queued = 0
    var paused = 0
    var completed = 0
    var error = 0
    var totalSpeed = 0.0
    var totalDownloaded = 0L
    var totalRemaining = 0L

    for (task in tasks) {
        totalDownloaded += task.downloadedBytes.coerceAtLeast(0L)
        if (task.totalBytes > task.downloadedBytes && task.status != DownloadStatus.COMPLETED) {
            totalRemaining += (task.totalBytes - task.downloadedBytes)
        }
        when (task.status) {
            DownloadStatus.DOWNLOADING -> {
                active++
                totalSpeed += task.speedBytesPerSec.coerceAtLeast(0.0)
            }
            DownloadStatus.QUEUED -> queued++
            DownloadStatus.PAUSED -> paused++
            DownloadStatus.COMPLETED -> completed++
            DownloadStatus.ERROR, DownloadStatus.CANCELLED -> error++
        }
    }

    return DownloadStats(
        activeCount = active,
        queuedCount = queued,
        pausedCount = paused,
        completedCount = completed,
        errorCount = error,
        totalCount = tasks.size,
        totalSpeedBytesPerSec = totalSpeed,
        totalDownloadedBytes = totalDownloaded,
        totalRemainingBytes = totalRemaining,
        speedHistory = speedHistory,
    )
}
