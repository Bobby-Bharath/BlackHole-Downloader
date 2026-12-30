package com.project.download.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.project.download.core.model.DownloadEvent
import com.project.download.core.model.DownloadQueue
import com.project.download.core.model.FilePriority
import com.project.download.core.model.PersistedTorrentFile
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "queues")
data class QueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val maxConcurrent: Int = 3,
    val isPaused: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun toDomain(): DownloadQueue = DownloadQueue(
        id = id,
        name = name,
        maxConcurrent = maxConcurrent,
        isPaused = isPaused,
        createdAt = createdAt,
    )
}

@Entity(
    tableName = "download_events",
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
data class DownloadEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val downloadId: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val eventType: String,
    val message: String,
    val progressPercent: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
) {
    fun toDomain(): DownloadEvent = DownloadEvent(
        id = id,
        downloadId = downloadId,
        timestamp = timestamp,
        eventType = eventType,
        message = message,
        progressPercent = progressPercent,
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes,
    )
}

@Entity(
    tableName = "torrent_files",
    primaryKeys = ["downloadId", "fileIndex"],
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
data class TorrentFileEntity(
    val downloadId: Long,
    val fileIndex: Int,
    val path: String,
    val sizeBytes: Long,
    val downloadedBytes: Long = 0L,
    val priority: String = FilePriority.NORMAL.name,
) {
    fun toDomain(): PersistedTorrentFile = PersistedTorrentFile(
        downloadId = downloadId,
        fileIndex = fileIndex,
        path = path,
        sizeBytes = sizeBytes,
        downloadedBytes = downloadedBytes,
        priority = runCatching { FilePriority.valueOf(priority) }.getOrDefault(FilePriority.NORMAL),
    )

    companion object {
        fun fromDomain(file: PersistedTorrentFile): TorrentFileEntity = TorrentFileEntity(
            downloadId = file.downloadId,
            fileIndex = file.fileIndex,
            path = file.path,
            sizeBytes = file.sizeBytes,
            downloadedBytes = file.downloadedBytes,
            priority = file.priority.name,
        )
    }
}

@Dao
interface QueueDao {
    @Query("SELECT * FROM queues ORDER BY id ASC")
    fun observeAll(): Flow<List<QueueEntity>>

    @Query("SELECT * FROM queues ORDER BY id ASC")
    suspend fun getAll(): List<QueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: QueueEntity): Long

    @Query("UPDATE queues SET isPaused = :isPaused WHERE id = :id")
    suspend fun setPaused(id: Long, isPaused: Boolean)

    @Query("UPDATE queues SET maxConcurrent = :maxConcurrent WHERE id = :id")
    suspend fun setMaxConcurrent(id: Long, maxConcurrent: Int)

    @Query("DELETE FROM queues WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface DownloadEventDao {
    @Query("SELECT * FROM download_events WHERE downloadId = :downloadId ORDER BY timestamp DESC, id DESC")
    fun observeForDownload(downloadId: Long): Flow<List<DownloadEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DownloadEventEntity): Long
}

@Dao
interface TorrentFileDao {
    @Query("SELECT * FROM torrent_files WHERE downloadId = :downloadId ORDER BY fileIndex ASC")
    fun observeForDownload(downloadId: Long): Flow<List<TorrentFileEntity>>

    @Query("SELECT * FROM torrent_files WHERE downloadId = :downloadId ORDER BY fileIndex ASC")
    suspend fun getForDownload(downloadId: Long): List<TorrentFileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(files: List<TorrentFileEntity>)

    @Query("UPDATE torrent_files SET priority = :priority WHERE downloadId = :downloadId AND fileIndex = :fileIndex")
    suspend fun updatePriority(downloadId: Long, fileIndex: Int, priority: String)

    @Query("UPDATE torrent_files SET priority = :priority WHERE downloadId = :downloadId")
    suspend fun updateAllPriorities(downloadId: Long, priority: String)
}
