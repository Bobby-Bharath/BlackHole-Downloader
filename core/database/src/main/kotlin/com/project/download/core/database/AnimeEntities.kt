package com.project.download.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "anime_bindings")
data class AnimeBindingEntity(
    @PrimaryKey val anilistId: Int,
    val title: String,
    val coverUrl: String? = null,
    val totalEpisodes: Int? = null,
    val status: String? = null,
    val downloadedCount: Int = 0,
    val watchedCount: Int = 0,
    val preferredGroup: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "anime_sources")
data class AnimeSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val rssUrlTemplate: String,
    val enabled: Boolean = true,
)

@Dao
interface AnimeDao {
    @Query("SELECT * FROM anime_bindings ORDER BY updatedAt DESC")
    fun observeBindings(): Flow<List<AnimeBindingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBinding(entity: AnimeBindingEntity)

    @Query("UPDATE anime_bindings SET watchedCount = :watchedCount, updatedAt = :updatedAt WHERE anilistId = :anilistId")
    suspend fun updateWatchedCount(anilistId: Int, watchedCount: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE anime_bindings SET downloadedCount = :downloadedCount, updatedAt = :updatedAt WHERE anilistId = :anilistId")
    suspend fun updateDownloadedCount(anilistId: Int, downloadedCount: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM anime_bindings WHERE anilistId = :anilistId")
    suspend fun deleteBinding(anilistId: Int)

    @Query("SELECT * FROM anime_sources ORDER BY id ASC")
    fun observeSources(): Flow<List<AnimeSourceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(entity: AnimeSourceEntity): Long

    @Query("UPDATE anime_sources SET enabled = :enabled WHERE id = :id")
    suspend fun setSourceEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM anime_sources WHERE id = :id")
    suspend fun deleteSource(id: Long)
}
