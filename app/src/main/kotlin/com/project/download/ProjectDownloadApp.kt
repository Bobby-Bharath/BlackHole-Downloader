package com.project.download

import android.app.Application
import com.project.download.core.database.AppDatabase
import com.project.download.core.service.DownloadQueueManager
import com.project.download.core.service.DownloadServiceHost

class ProjectDownloadApp : Application(), DownloadServiceHost {
    lateinit var database: AppDatabase
        private set

    override lateinit var queueManager: DownloadQueueManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        queueManager = DownloadQueueManager(
            context = this,
            database = database,
        )
    }
}
