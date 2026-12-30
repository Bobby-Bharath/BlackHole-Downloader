package com.project.download.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DownloadEntity::class,
        SegmentEntity::class,
        OrganizationRuleEntity::class,
        AnimeBindingEntity::class,
        AnimeSourceEntity::class,
        QueueEntity::class,
        DownloadEventEntity::class,
        TorrentFileEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun segmentDao(): SegmentDao
    abstract fun organizationRuleDao(): OrganizationRuleDao
    abstract fun animeDao(): AnimeDao
    abstract fun queueDao(): QueueDao
    abstract fun downloadEventDao(): DownloadEventDao
    abstract fun torrentFileDao(): TorrentFileDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "project_download.db",
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
