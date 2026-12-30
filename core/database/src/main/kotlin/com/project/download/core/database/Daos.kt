package com.project.download.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun getById(id: Long): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE status IN ('DOWNLOADING', 'PROBING', 'QUEUED', 'WAITING_NETWORK')")
    suspend fun getIncompleteActive(): List<DownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DownloadEntity): Long

    @Update
    suspend fun update(entity: DownloadEntity)

    @Query(
        """
        UPDATE downloads
        SET status = :status,
            speedBytesPerSec = :speed,
            etaSeconds = :eta,
            activeThreads = :activeThreads,
            downloadedBytes = :downloadedBytes,
            errorMessage = :errorMessage,
            canRefreshLink = :canRefreshLink,
            updatedAt = :updatedAt
        WHERE id = :id
        """,
    )
    suspend fun updateProgress(
        id: Long,
        status: String,
        downloadedBytes: Long,
        speed: Long,
        eta: Long,
        activeThreads: Int,
        errorMessage: String? = null,
        canRefreshLink: Boolean = false,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query(
        """
        UPDATE downloads
        SET fileName = :fileName,
            filePath = :filePath,
            mimeType = :mimeType,
            totalBytes = :totalBytes,
            supportsResume = :supportsResume,
            eTag = :eTag,
            lastModified = :lastModified,
            updatedAt = :updatedAt
        WHERE id = :id
        """,
    )
    suspend fun updateProbeMetadata(
        id: Long,
        fileName: String,
        filePath: String,
        mimeType: String?,
        totalBytes: Long,
        supportsResume: Boolean,
        eTag: String?,
        lastModified: String?,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE downloads SET status = :status, updatedAt = :updatedAt, completedAt = :completedAt, speedBytesPerSec = 0, etaSeconds = 0, activeThreads = 0, errorMessage = :errorMessage WHERE id = :id")
    suspend fun updateStatus(
        id: Long,
        status: String,
        errorMessage: String? = null,
        completedAt: Long? = null,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE downloads SET url = :newUrl, canRefreshLink = 0, errorMessage = NULL, status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateUrlAndStatus(
        id: Long,
        newUrl: String,
        status: String,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE downloads SET avgSpeedBytesPerSec = :avgSpeed, peakSpeedBytesPerSec = :peakSpeed, elapsedActiveSeconds = :elapsedSec WHERE id = :id")
    suspend fun updateStats(
        id: Long,
        avgSpeed: Long,
        peakSpeed: Long,
        elapsedSec: Long,
    )

    @Query("UPDATE downloads SET queueId = :queueId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateQueueId(
        id: Long,
        queueId: Long,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE downloads SET queueId = 1 WHERE queueId = :oldQueueId")
    suspend fun reassignQueueToMain(oldQueueId: Long)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SegmentDao {
    @Query("SELECT * FROM download_segments WHERE downloadId = :downloadId ORDER BY segmentIndex ASC")
    suspend fun getForDownload(downloadId: Long): List<SegmentEntity>

    @Query("SELECT * FROM download_segments ORDER BY downloadId ASC, segmentIndex ASC")
    fun observeAll(): Flow<List<SegmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(segments: List<SegmentEntity>)

    @Query("UPDATE download_segments SET currentByte = :currentByte, status = :status WHERE id = :segmentId")
    suspend fun updateProgress(segmentId: Long, currentByte: Long, status: String)

    @Query("DELETE FROM download_segments WHERE downloadId = :downloadId")
    suspend fun deleteForDownload(downloadId: Long)
}

@Dao
interface OrganizationRuleDao {
    @Query("SELECT * FROM organization_rules ORDER BY priority ASC, id ASC")
    fun observeAll(): Flow<List<OrganizationRuleEntity>>

    @Query("SELECT * FROM organization_rules WHERE enabled = 1 ORDER BY priority ASC, id ASC")
    suspend fun getEnabledRules(): List<OrganizationRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: OrganizationRuleEntity): Long

    @Query("UPDATE organization_rules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM organization_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}
