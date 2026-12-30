package com.project.download.core.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.project.download.core.model.DownloadStatus
import com.project.download.core.model.DownloadTask
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

interface DownloadServiceHost {
    val queueManager: DownloadQueueManager
}

class DownloadForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "downloads_active"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.project.download.action.START"
        const val ACTION_PAUSE_ALL = "com.project.download.action.PAUSE_ALL"

        fun start(context: Context) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private lateinit var queueManager: DownloadQueueManager
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createChannel()
        val host = application as DownloadServiceHost
        queueManager = host.queueManager
        acquireLocks()
        promoteToForeground(buildNotification(emptyList()))
        observeQueue()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE_ALL) {
            queueManager.pauseAll()
        } else {
            queueManager.triggerScheduler()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        releaseLocks()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun observeQueue() {
        serviceScope.launch {
            queueManager.downloads.collectLatest { tasks ->
                val active = tasks.filter {
                    it.status == DownloadStatus.DOWNLOADING ||
                        it.status == DownloadStatus.PROBING ||
                        it.status == DownloadStatus.QUEUED
                }
                if (active.isEmpty()) {
                    releaseLocks()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    notificationManager.notify(NOTIFICATION_ID, buildNotification(active))
                }
            }
        }
    }

    private fun promoteToForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(active: List<DownloadTask>): Notification {
        val totalSpeed = active.sumOf { it.speedBytesPerSec }
        val pauseAllIntent = PendingIntent.getService(
            this,
            0,
            Intent(this, DownloadForegroundService::class.java).setAction(ACTION_PAUSE_ALL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = when {
            active.isEmpty() -> "Preparing downloads..."
            active.size == 1 -> active.first().fileName
            else -> "${active.size} active downloads"
        }

        val text = when {
            active.isEmpty() -> "Starting..."
            active.size == 1 -> {
                val t = active.first()
                "${FormatUtils.formatBytes(t.downloadedBytes)} / ${FormatUtils.formatBytes(t.totalBytes)} · ${FormatUtils.formatSpeed(t.speedBytesPerSec)} · ETA ${FormatUtils.formatEta(t.etaSeconds)}"
            }
            else -> "Total speed: ${FormatUtils.formatSpeed(totalSpeed)}"
        }

        val progress = if (active.size == 1 && active.first().totalBytes > 0L) {
            (active.first().progressFraction * 100).toInt()
        } else {
            0
        }
        val indeterminate = active.isEmpty() || (active.size == 1 && active.first().totalBytes <= 0L)

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, progress, indeterminate)

        if (active.isNotEmpty()) {
            builder.addAction(
                android.R.drawable.ic_media_pause,
                "Pause All",
                pauseAllIntent,
            )
        }
        return builder.build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Active Downloads",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Live progress and controls for active downloads"
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun acquireLocks() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ProjectDownload:TransferLock").apply {
            setReferenceCounted(false)
            acquire(60 * 60 * 1000L) // safety timeout 1h
        }
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WifiManager.WIFI_MODE_FULL_LOW_LATENCY
        } else {
            @Suppress("DEPRECATION")
            WifiManager.WIFI_MODE_FULL_HIGH_PERF
        }
        wifiLock = wm.createWifiLock(mode, "ProjectDownload:WifiLock").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
    }
}
