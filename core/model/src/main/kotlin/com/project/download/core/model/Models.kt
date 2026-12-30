package com.project.download.core.model

import kotlinx.serialization.Serializable

enum class EngineType {
    HTTP,
    YTDLP,
    TORRENT,
}

enum class DownloadStatus {
    QUEUED,
    PROBING,
    DOWNLOADING,
    PAUSED,
    WAITING_NETWORK,
    COMPLETED,
    FAILED,
    CANCELLED,
}

enum class SegmentStatus {
    PENDING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
}

enum class DownloadCategory(val folderName: String, val displayName: String) {
    VIDEO("Videos", "Videos"),
    AUDIO("Audio", "Audio"),
    APK("APKs", "Apps & APKs"),
    ARCHIVE("Archives", "Archives"),
    DOCUMENT("Documents", "Documents"),
    IMAGE("Images", "Images"),
    SUBTITLE("Subtitles", "Subtitles"),
    TORRENT("Torrents", "Torrents"),
    OTHER("Other", "Other"),
}

@Serializable
data class DownloadRequest(
    val url: String,
    val fileName: String? = null,
    val destinationDir: String? = null,
    val category: DownloadCategory? = null,
    val headers: Map<String, String> = emptyMap(),
    val maxThreads: Int = 8,
    val startPaused: Boolean = false,
    val wifiOnly: Boolean = false,
    val engineType: EngineType = EngineType.HTTP,
    val queueId: Long = 1L,
)

data class DownloadQueue(
    val id: Long,
    val name: String,
    val maxConcurrent: Int = 3,
    val isPaused: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

data class DownloadEvent(
    val id: Long = 0,
    val downloadId: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val eventType: String, // STARTED, PAUSED, RESUMED, FAILED, COMPLETED, RECHECK, QUEUED
    val message: String,
    val progressPercent: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
)

enum class FilePriority(val label: String) {
    SKIP("Skip"),
    LOW("Low"),
    NORMAL("Normal"),
    HIGH("High"),
}

data class PersistedTorrentFile(
    val downloadId: Long,
    val fileIndex: Int,
    val path: String,
    val sizeBytes: Long,
    val downloadedBytes: Long,
    val priority: FilePriority,
) {
    val isSelected: Boolean get() = priority != FilePriority.SKIP
    val progressFraction: Float
        get() = if (sizeBytes > 0L) {
            (downloadedBytes.toDouble() / sizeBytes.toDouble()).coerceIn(0.0, 1.0).toFloat()
        } else {
            0f
        }
}

data class DownloadTask(
    val id: Long,
    val url: String,
    val fileName: String,
    val destinationDir: String,
    val filePath: String,
    val mimeType: String?,
    val category: DownloadCategory,
    val engineType: EngineType,
    val status: DownloadStatus,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val speedBytesPerSec: Long,
    val avgSpeedBytesPerSec: Long = 0L,
    val peakSpeedBytesPerSec: Long = 0L,
    val elapsedActiveSeconds: Long = 0L,
    val etaSeconds: Long,
    val maxThreads: Int,
    val activeThreads: Int,
    val supportsResume: Boolean,
    val eTag: String?,
    val lastModified: String?,
    val headers: Map<String, String>,
    val wifiOnly: Boolean,
    val queueId: Long = 1L,
    val errorMessage: String?,
    val canRefreshLink: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long?,
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toDouble() / totalBytes.toDouble()).coerceIn(0.0, 1.0).toFloat()
        } else {
            0f
        }
}

data class DownloadSegment(
    val id: Long = 0,
    val downloadId: Long,
    val segmentIndex: Int,
    val startByte: Long,
    val currentByte: Long,
    val endByte: Long, // -1 if unknown length (single-stream fallback)
    val status: SegmentStatus = SegmentStatus.PENDING,
) {
    val isComplete: Boolean
        get() = status == SegmentStatus.COMPLETED || (endByte >= 0 && currentByte > endByte)
}

data class ProbeResult(
    val finalUrl: String,
    val fileName: String,
    val mimeType: String?,
    val totalBytes: Long,
    val supportsRanges: Boolean,
    val eTag: String?,
    val lastModified: String?,
)

data class OrganizationRule(
    val id: Long = 0,
    val name: String,
    val enabled: Boolean = true,
    val priority: Int = 100,
    val extensions: List<String> = emptyList(),
    val domainContains: String? = null,
    val filenameRegex: String? = null,
    val targetCategory: DownloadCategory = DownloadCategory.OTHER,
    val customSubfolder: String? = null,
    val renameTemplate: String? = null,
)
