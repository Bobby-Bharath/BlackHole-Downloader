package com.project.download.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.project.download.core.database.AppDatabase
import com.project.download.feature.anime.RssSourceProvider
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Periodically checks configured RSS sources for newly released episodes of bound AniList series
 * and sends a clean notification when new releases appear.
 */
class EpisodeCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    companion object {
        const val WORK_NAME = "blackhole_episode_check"
        private const val CHANNEL_ID = "anime_new_episodes"
        private const val PREFS = "episode_check_prefs"

        fun schedulePeriodic(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<EpisodeCheckWorker>(6, TimeUnit.HOURS).build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun runOnceNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<EpisodeCheckWorker>().build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }

    override suspend fun doWork(): Result {
        val db = AppDatabase.getInstance(applicationContext)
        val animeDao = db.animeDao()
        val bindings = animeDao.observeBindings().first()
        val sources = animeDao.observeSources().first().filter { it.enabled }
        if (bindings.isEmpty() || sources.isEmpty()) return Result.success()

        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(nm)

        var newFoundTotal = 0
        bindings.forEach { binding ->
            var latestCount = 0
            sources.forEach { src ->
                RssSourceProvider(src.name, src.rssUrlTemplate)
                    .search(binding.title, maxPages = 1)
                    .onSuccess { items ->
                        if (items.size > latestCount) latestCount = items.size
                    }
            }
            val key = "seen_count_${binding.anilistId}"
            val prev = prefs.getInt(key, -1)
            if (prev >= 0 && latestCount > prev) {
                val delta = latestCount - prev
                newFoundTotal += delta
                nm.notify(
                    2000 + binding.anilistId,
                    NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                        .setSmallIcon(android.R.drawable.stat_sys_download_done)
                        .setContentTitle("New release: ${binding.title}")
                        .setContentText("$delta new release(s) spotted in your RSS feeds.")
                        .setAutoCancel(true)
                        .build(),
                )
            }
            if (latestCount > 0) {
                prefs.edit().putInt(key, latestCount).apply()
            }
        }

        return Result.success()
    }

    private fun ensureChannel(nm: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "New Anime Episodes",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Alerts when configured RSS feeds have new episodes for your AniList library"
            }
            nm.createNotificationChannel(ch)
        }
    }
}
