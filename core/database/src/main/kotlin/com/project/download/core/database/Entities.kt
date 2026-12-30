package com.project.download.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.project.download.core.model.DownloadCategory
import com.project.download.core.model.DownloadSegment
import com.project.download.core.model.DownloadStatus
import com.project.download.core.model.DownloadTask
import com.project.download.core.model.EngineType
import com.project.download.core.model.OrganizationRule
import com.project.download.core.model.SegmentStatus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val dbJson = Json { ignoreUnknownKeys = true }

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val fileName: String,
    val destinationDir: String,
    val filePath: String,
    val mimeType: String? = null,
    val category: String = DownloadCategory.OTHER.name,
    val engineType: String = EngineType.HTTP.name,
    val status: String = DownloadStatus.QUEUED.name,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val avgSpeedBytesPerSec: Long = 0L,
    val peakSpeedBytesPerSec: Long = 0L,
    val elapsedActiveSeconds: Long = 0L,
    val etaSeconds: Long = -1L,
    val maxThreads: Int = 8,
    val activeThreads: Int = 0,
    val supportsResume: Boolean = false,
    val eTag: String? = null,
    val lastModified: String? = null,
    val headersJson: String = "{}",
    val wifiOnly: Boolean = false,
    val queueId: Long = 1L,
    val errorMessage: String? = null,
    val canRefreshLink: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
) {
    fun toDomain(): DownloadTask {
        val decodedHeaders = runCatching {
            dbJson.decodeFromString<Map<String, String>>(headersJson)
        }.getOrDefault(emptyMap())
        return DownloadTask(
            id = id,
            url = url,
            fileName = fileName,
            destinationDir = destinationDir,
            filePath = filePath,
            mimeType = mimeType,
            category = runCatching { DownloadCategory.valueOf(category) }.getOrDefault(DownloadCategory.OTHER),
            engineType = runCatching { EngineType.valueOf(engineType) }.getOrDefault(EngineType.HTTP),
            status = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.QUEUED),
            totalBytes = totalBytes,
            downloadedBytes = downloadedBytes,
            speedBytesPerSec = speedBytesPerSec,
            avgSpeedBytesPerSec = avgSpeedBytesPerSec,
            peakSpeedBytesPerSec = peakSpeedBytesPerSec,
            elapsedActiveSeconds = elapsedActiveSeconds,
            etaSeconds = etaSeconds,
            maxThreads = maxThreads,
            activeThreads = activeThreads,
            supportsResume = supportsResume,
            eTag = eTag,
            lastModified = lastModified,
            headers = decodedHeaders,
            wifiOnly = wifiOnly,
            queueId = queueId,
            errorMessage = errorMessage,
            canRefreshLink = canRefreshLink,
            createdAt = createdAt,
            updatedAt = updatedAt,
            completedAt = completedAt,
        )
    }
}

@Entity(
    tableName = "download_segments",
    foreignKeys = [
        ForeignKey(
            entity = DownloadEntity::class,
            parentColumns = ["id"],
            childColumns = ["downloadId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("downloadId")],
)
data class SegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val downloadId: Long,
    val segmentIndex: Int,
    val startByte: Long,
    val currentByte: Long,
    val endByte: Long,
    val status: String = SegmentStatus.PENDING.name,
) {
    fun toDomain(): DownloadSegment = DownloadSegment(
        id = id,
        downloadId = downloadId,
        segmentIndex = segmentIndex,
        startByte = startByte,
        currentByte = currentByte,
        endByte = endByte,
        status = runCatching { SegmentStatus.valueOf(status) }.getOrDefault(SegmentStatus.PENDING),
    )

    companion object {
        fun fromDomain(segment: DownloadSegment): SegmentEntity = SegmentEntity(
            id = segment.id,
            downloadId = segment.downloadId,
            segmentIndex = segment.segmentIndex,
            startByte = segment.startByte,
            currentByte = segment.currentByte,
            endByte = segment.endByte,
            status = segment.status.name,
        )
    }
}

@Entity(tableName = "organization_rules")
data class OrganizationRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val enabled: Boolean = true,
    val priority: Int = 100,
    val extensionsCsv: String = "",
    val domainContains: String? = null,
    val filenameRegex: String? = null,
    val targetCategory: String = DownloadCategory.OTHER.name,
    val customSubfolder: String? = null,
    val renameTemplate: String? = null,
) {
    fun toDomain(): OrganizationRule = OrganizationRule(
        id = id,
        name = name,
        enabled = enabled,
        priority = priority,
        extensions = extensionsCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() },
        domainContains = domainContains?.takeIf { it.isNotBlank() },
        filenameRegex = filenameRegex?.takeIf { it.isNotBlank() },
        targetCategory = runCatching { DownloadCategory.valueOf(targetCategory) }.getOrDefault(DownloadCategory.OTHER),
        customSubfolder = customSubfolder?.takeIf { it.isNotBlank() },
        renameTemplate = renameTemplate?.takeIf { it.isNotBlank() },
    )

    companion object {
        fun fromDomain(rule: OrganizationRule): OrganizationRuleEntity = OrganizationRuleEntity(
            id = rule.id,
            name = rule.name,
            enabled = rule.enabled,
            priority = rule.priority,
            extensionsCsv = rule.extensions.joinToString(","),
            domainContains = rule.domainContains,
            filenameRegex = rule.filenameRegex,
            targetCategory = rule.targetCategory.name,
            customSubfolder = rule.customSubfolder,
            renameTemplate = rule.renameTemplate,
        )
    }
}

fun encodeHeadersJson(headers: Map<String, String>): String =
    runCatching { dbJson.encodeToString(headers) }.getOrDefault("{}")
