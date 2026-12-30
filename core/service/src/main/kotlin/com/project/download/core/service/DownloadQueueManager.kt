package com.project.download.core.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.project.download.core.database.AppDatabase
import com.project.download.core.database.DownloadEntity
import com.project.download.core.database.DownloadEventEntity
import com.project.download.core.database.OrganizationRuleEntity
import com.project.download.core.database.QueueEntity
import com.project.download.core.database.SegmentEntity
import com.project.download.core.database.TorrentFileEntity
import com.project.download.core.database.encodeHeadersJson
import com.project.download.core.model.DownloadEvent
import com.project.download.core.model.DownloadQueue
import com.project.download.core.model.DownloadRequest
import com.project.download.core.model.DownloadSegment
import com.project.download.core.model.DownloadStatus
import com.project.download.core.model.DownloadTask
import com.project.download.core.model.EngineType
import com.project.download.core.model.FilePriority
import com.project.download.core.model.OrganizationRule
import com.project.download.core.model.PersistedTorrentFile
import com.project.download.core.model.ProbeResult
import com.project.download.core.network.EncryptedCookieStore
import com.project.download.core.network.NetworkMonitor
import com.project.download.core.rules.AutoOrganizeEngine
import com.project.download.engine.api.DownloadEngine
import com.project.download.engine.api.EngineCallbacks
import com.project.download.engine.api.EngineResult
import com.project.download.engine.http.HttpDownloadEngine
import com.project.download.engine.torrent.TorrentEngine
import com.project.download.engine.torrent.TorrentLiveStats
import com.project.download.engine.ytdlp.YtDlpManager
import com.project.download.engine.ytdlp.YtDlpVideoInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class DownloadQueueManager(
    private val context: Context,
    private val database: AppDatabase,
    private val httpEngine: DownloadEngine = HttpDownloadEngine(),
    val torrentEngine: TorrentEngine = TorrentEngine(),
    val networkMonitor: NetworkMonitor = NetworkMonitor(context),
    val cookieStore: EncryptedCookieStore = EncryptedCookieStore(context),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadDao = database.downloadDao()
    private val segmentDao = database.segmentDao()
    private val ruleDao = database.organizationRuleDao()
    private val queueDao = database.queueDao()
    private val eventDao = database.downloadEventDao()
    private val torrentFileDao = database.torrentFileDao()

    private val activeJobs = ConcurrentHashMap<Long, Job>()
    private val activeStartTimes = ConcurrentHashMap<Long, Long>()
    private val activePeakSpeeds = ConcurrentHashMap<Long, Long>()
    private val activeSpeedSum = ConcurrentHashMap<Long, Long>()
    private val activeSpeedSamples = ConcurrentHashMap<Long, Int>()
    private val scheduleMutex = Mutex()

    private val _taskSpeedHistory = MutableStateFlow<Map<Long, List<Long>>>(emptyMap())
    val taskSpeedHistory: StateFlow<Map<Long, List<Long>>> = _taskSpeedHistory.asStateFlow()

    val torrentLiveStats: StateFlow<Map<Long, TorrentLiveStats>> = torrentEngine.liveStats

    init {
        networkMonitor.start()
        scope.launch {
            seedDefaultQueues()
            val prefs = context.getSharedPreferences("blackhole_prefs", Context.MODE_PRIVATE)
            if (prefs.getBoolean("auto_resume_on_start", true)) {
                val interrupted = downloadDao.getIncompleteActive()
                    .filter { it.status == DownloadStatus.DOWNLOADING.name || it.status == DownloadStatus.PROBING.name }
                if (interrupted.isNotEmpty()) {
                    interrupted.forEach { downloadDao.updateStatus(it.id, DownloadStatus.QUEUED.name) }
                    DownloadForegroundService.start(context)
                    triggerScheduler()
                }
            }
            networkMonitor.state.collect { state ->
                if (state.isConnected) {
                    resumeWaitingForNetwork(state.isUnmetered)
                }
            }
        }
    }

    private suspend fun seedDefaultQueues() {
        val existing = queueDao.getAll()
        if (existing.isEmpty()) {
            queueDao.insert(QueueEntity(id = 1L, name = "Main Queue", maxConcurrent = 3, isPaused = false))
            queueDao.insert(QueueEntity(id = 2L, name = "Download Later", maxConcurrent = 2, isPaused = true))
        }
    }

    val downloads: Flow<List<DownloadTask>> = downloadDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val allSegments: Flow<Map<Long, List<DownloadSegment>>> = segmentDao.observeAll().map { list ->
        list.map { it.toDomain() }.groupBy { it.downloadId }
    }

    val rules: Flow<List<OrganizationRule>> = ruleDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val queues: Flow<List<DownloadQueue>> = queueDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    fun observeEvents(downloadId: Long): Flow<List<DownloadEvent>> =
        eventDao.observeForDownload(downloadId).map { list -> list.map { it.toDomain() } }

    fun observeTorrentFiles(downloadId: Long): Flow<List<PersistedTorrentFile>> =
        torrentFileDao.observeForDownload(downloadId).map { list -> list.map { it.toDomain() } }

    fun availableStorageBytes(): Long = runCatching {
        StatFs(Environment.getExternalStorageDirectory().path).availableBytes
    }.getOrDefault(-1L)

    fun defaultBaseDir(): String {
        val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return File(publicDownloads, "ProjectDownload").path
    }

    suspend fun findDuplicateByUrl(url: String): DownloadTask? {
        val trimmed = url.trim()
        return downloadDao.getIncompleteActive()
            .firstOrNull { it.url.equals(trimmed, ignoreCase = true) }
            ?.toDomain()
    }

    suspend fun probeUrl(url: String, headers: Map<String, String> = emptyMap()): Result<ProbeResult> =
        runCatching { httpEngine.probe(url, mergeWithSavedCookies(url, headers)) }

    suspend fun fetchYtDlpInfo(url: String): Result<YtDlpVideoInfo> =
        YtDlpManager.fetchInfo(
            context = context,
            url = url,
            cookieFile = cookieStore.exportNetscapeFileOrNull(),
        )

    suspend fun updateYtDlp(): Result<String> =
        runCatching { YtDlpManager.updateYtDlp(context) }

    fun hasSavedCookiesFor(url: String): Boolean =
        !cookieStore.getCookieHeaderForUrl(url).isNullOrBlank()

    private fun mergeWithSavedCookies(url: String, headers: Map<String, String>): Map<String, String> {
        val hasExplicitCookie = headers.keys.any { it.equals("Cookie", ignoreCase = true) }
        if (hasExplicitCookie) return headers
        val savedCookie = cookieStore.getCookieHeaderForUrl(url) ?: return headers
        return headers + ("Cookie" to savedCookie)
    }

    suspend fun enqueue(request: DownloadRequest): Long {
        seedDefaultQueues()
        val enabledRules = ruleDao.getEnabledRules().map { it.toDomain() }
        val guessedName = request.fileName?.takeIf { it.isNotBlank() }
            ?: request.url.substringBefore('?').substringBefore('#').substringAfterLast('/', "")
                .takeIf { it.isNotBlank() && !it.equals("download", ignoreCase = true) }
            ?: "download_${System.currentTimeMillis()}"

        val resolved = AutoOrganizeEngine.resolve(
            baseDownloadDir = defaultBaseDir(),
            url = request.url,
            rawFileName = guessedName,
            mimeType = null,
            explicitCategory = request.category,
            explicitDir = request.destinationDir,
            rules = enabledRules,
        )

        val uniqueName = AutoOrganizeEngine.ensureUniqueFileName(resolved.directory, resolved.fileName)
        File(resolved.directory).mkdirs()
        val fullPath = File(resolved.directory, uniqueName).path

        val targetQueue = queueDao.getAll().firstOrNull { it.id == request.queueId }
            ?: queueDao.getAll().firstOrNull()
        val queueId = targetQueue?.id ?: 1L
        val shouldStartPaused = request.startPaused || (targetQueue?.isPaused == true)

        val initialStatus = if (shouldStartPaused) DownloadStatus.PAUSED else DownloadStatus.QUEUED
        val id = downloadDao.insert(
            DownloadEntity(
                url = request.url.trim(),
                fileName = uniqueName,
                destinationDir = resolved.directory,
                filePath = fullPath,
                category = resolved.category.name,
                engineType = request.engineType.name,
                status = initialStatus.name,
                maxThreads = request.maxThreads.coerceIn(1, 16),
                headersJson = encodeHeadersJson(request.headers),
                wifiOnly = request.wifiOnly,
                queueId = queueId,
            ),
        )

        logEvent(
            downloadId = id,
            type = if (shouldStartPaused) "PAUSED" else "QUEUED",
            message = if (shouldStartPaused) "Added paused to ${targetQueue?.name ?: "Queue"}" else "Added to ${targetQueue?.name ?: "Main Queue"}",
        )

        if (!shouldStartPaused) {
            DownloadForegroundService.start(context)
            triggerScheduler()
        }
        return id
    }

    // --- Queue Management ---
    fun createQueue(name: String, maxConcurrent: Int, startPaused: Boolean) {
        scope.launch {
            queueDao.insert(
                QueueEntity(
                    name = name.trim().ifBlank { "Queue" },
                    maxConcurrent = maxConcurrent.coerceIn(1, 10),
                    isPaused = startPaused,
                ),
            )
            triggerScheduler()
        }
    }

    fun toggleQueuePaused(queueId: Long, paused: Boolean) {
        scope.launch {
            queueDao.setPaused(queueId, paused)
            if (paused) {
                activeJobs.keys.toList().forEach { id ->
                    val entity = downloadDao.getById(id)
                    if (entity?.queueId == queueId) {
                        pauseInternal(id, "Queue paused")
                    }
                }
            } else {
                DownloadForegroundService.start(context)
                triggerScheduler()
            }
        }
    }

    fun moveToQueue(downloadId: Long, targetQueueId: Long) {
        scope.launch {
            downloadDao.updateQueueId(downloadId, targetQueueId)
            val targetQueue = queueDao.getAll().firstOrNull { it.id == targetQueueId }
            logEvent(downloadId, "QUEUED", "Moved to ${targetQueue?.name ?: "Queue #$targetQueueId"}")
            if (targetQueue?.isPaused == true) {
                pauseInternal(downloadId, "Paused (moved to paused queue)")
            } else {
                DownloadForegroundService.start(context)
                triggerScheduler()
            }
        }
    }

    fun deleteQueue(queueId: Long) {
        if (queueId == 1L) return // Never delete Main Queue
        scope.launch {
            downloadDao.reassignQueueToMain(queueId)
            queueDao.deleteById(queueId)
            triggerScheduler()
        }
    }

    // --- Task Actions ---
    fun pause(downloadId: Long) {
        scope.launch {
            pauseInternal(downloadId, "Paused by user")
            triggerScheduler()
        }
    }

    private suspend fun pauseInternal(downloadId: Long, reason: String) {
        val entity = downloadDao.getById(downloadId)
        YtDlpManager.cancel("ytdlp_$downloadId")
        torrentEngine.pause(downloadId)
        activeJobs.remove(downloadId)?.cancel()
        persistElapsedIfRunning(downloadId)
        downloadDao.updateStatus(downloadId, DownloadStatus.PAUSED.name)
        if (entity != null) {
            val pct = if (entity.totalBytes > 0L) (entity.downloadedBytes * 100f) / entity.totalBytes else 0f
            logEvent(
                downloadId = downloadId,
                type = "PAUSED",
                message = "$reason at ${String.format("%.1f%%", pct)} (${FormatUtils.formatBytes(entity.downloadedBytes)} / ${FormatUtils.formatBytes(entity.totalBytes)})",
                progressPercent = pct,
                downloadedBytes = entity.downloadedBytes,
                totalBytes = entity.totalBytes,
            )
        }
    }

    fun pauseAll() {
        scope.launch {
            val ids = activeJobs.keys.toList()
            ids.forEach { id -> pauseInternal(id, "Paused all") }
            downloadDao.getIncompleteActive().forEach { entity ->
                if (entity.status == DownloadStatus.QUEUED.name || entity.status == DownloadStatus.PROBING.name) {
                    downloadDao.updateStatus(entity.id, DownloadStatus.PAUSED.name)
                }
            }
        }
    }

    fun resume(downloadId: Long) {
        scope.launch {
            val entity = downloadDao.getById(downloadId)
            downloadDao.updateStatus(downloadId, DownloadStatus.QUEUED.name)
            if (entity != null) {
                val pct = if (entity.totalBytes > 0L) (entity.downloadedBytes * 100f) / entity.totalBytes else 0f
                logEvent(
                    downloadId = downloadId,
                    type = "RESUMED",
                    message = "Resumed from ${String.format("%.1f%%", pct)} (${FormatUtils.formatBytes(entity.downloadedBytes)})",
                    progressPercent = pct,
                    downloadedBytes = entity.downloadedBytes,
                    totalBytes = entity.totalBytes,
                )
            }
            DownloadForegroundService.start(context)
            triggerScheduler()
        }
    }

    fun cancel(downloadId: Long) {
        scope.launch {
            YtDlpManager.cancel("ytdlp_$downloadId")
            torrentEngine.remove(downloadId)
            activeJobs.remove(downloadId)?.cancel()
            persistElapsedIfRunning(downloadId)
            downloadDao.updateStatus(downloadId, DownloadStatus.CANCELLED.name)
            segmentDao.deleteForDownload(downloadId)
            logEvent(downloadId, "CANCELLED", "Cancelled by user")
            triggerScheduler()
        }
    }

    fun delete(downloadId: Long, deleteFile: Boolean) {
        scope.launch {
            YtDlpManager.cancel("ytdlp_$downloadId")
            torrentEngine.remove(downloadId)
            activeJobs.remove(downloadId)?.cancel()
            val entity = downloadDao.getById(downloadId)
            if (deleteFile && entity != null) {
                runCatching { File(entity.filePath).delete() }
            }
            downloadDao.deleteById(downloadId)
            triggerScheduler()
        }
    }

    fun refreshLink(downloadId: Long, newUrl: String) {
        scope.launch {
            downloadDao.updateUrlAndStatus(downloadId, newUrl.trim(), DownloadStatus.QUEUED.name)
            logEvent(downloadId, "RESUMED", "Download link refreshed")
            DownloadForegroundService.start(context)
            triggerScheduler()
        }
    }

    // --- Torrent File Priority & Recheck ---
    fun setTorrentFilePriority(downloadId: Long, fileIndex: Int, priority: FilePriority) {
        scope.launch {
            torrentFileDao.updatePriority(downloadId, fileIndex, priority.name)
            torrentEngine.setFilePriority(downloadId, fileIndex, priority)
        }
    }

    fun setAllTorrentFilesPriority(downloadId: Long, priority: FilePriority) {
        scope.launch {
            torrentFileDao.updateAllPriorities(downloadId, priority.name)
            torrentEngine.setAllFilesPriority(downloadId, priority)
        }
    }

    fun forceRecheckTorrent(downloadId: Long): Boolean {
        val ok = torrentEngine.forceRecheck(downloadId)
        if (ok) {
            scope.launch { logEvent(downloadId, "RECHECK", "Force recheck started") }
        }
        return ok
    }

    fun stopSeeding(downloadId: Long) {
        torrentEngine.stopSeeding(downloadId)
        scope.launch { logEvent(downloadId, "COMPLETED", "Stopped seeding") }
    }

    // --- Rules ---
    fun addRule(rule: OrganizationRule) {
        scope.launch { ruleDao.insert(OrganizationRuleEntity.fromDomain(rule)) }
    }

    fun toggleRule(ruleId: Long, enabled: Boolean) {
        scope.launch { ruleDao.setEnabled(ruleId, enabled) }
    }

    fun deleteRule(ruleId: Long) {
        scope.launch { ruleDao.deleteById(ruleId) }
    }

    fun activeCount(): Int = activeJobs.size

    fun triggerScheduler() {
        scope.launch {
            scheduleMutex.withLock {
                seedDefaultQueues()
                val net = networkMonitor.currentNetworkState()
                val allQueues = queueDao.getAll().associateBy { it.id }
                val activeList = downloadDao.getIncompleteActive()
                    .filter { activeJobs.containsKey(it.id) }
                val activePerQueue = activeList.groupingBy { it.queueId }.eachCount().toMutableMap()

                val candidates = downloadDao.getIncompleteActive()
                    .filter { it.status == DownloadStatus.QUEUED.name || it.status == DownloadStatus.WAITING_NETWORK.name }

                for (entity in candidates) {
                    if (activeJobs.containsKey(entity.id)) continue
                    val queue = allQueues[entity.queueId]
                    if (queue?.isPaused == true) continue
                    val queueLimit = queue?.maxConcurrent ?: 3
                    val currentInQueue = activePerQueue[entity.queueId] ?: 0
                    if (currentInQueue >= queueLimit) continue

                    if (!net.isConnected || (entity.wifiOnly && !net.isUnmetered)) {
                        if (entity.status != DownloadStatus.WAITING_NETWORK.name) {
                            downloadDao.updateStatus(entity.id, DownloadStatus.WAITING_NETWORK.name)
                        }
                        continue
                    }
                    activePerQueue[entity.queueId] = currentInQueue + 1
                    startDownloadJob(entity.toDomain())
                }
            }
        }
    }

    private suspend fun resumeWaitingForNetwork(isUnmetered: Boolean) {
        val waiting = downloadDao.getIncompleteActive()
            .filter { it.status == DownloadStatus.WAITING_NETWORK.name }
            .filter { !it.wifiOnly || isUnmetered }
        if (waiting.isNotEmpty()) {
            waiting.forEach { downloadDao.updateStatus(it.id, DownloadStatus.QUEUED.name) }
            DownloadForegroundService.start(context)
            triggerScheduler()
        }
    }

    private fun startDownloadJob(task: DownloadTask) {
        activeStartTimes[task.id] = System.currentTimeMillis()
        activePeakSpeeds[task.id] = task.peakSpeedBytesPerSec
        activeSpeedSum[task.id] = 0L
        activeSpeedSamples[task.id] = 0

        scope.launch {
            logEvent(task.id, "STARTED", "Started (${task.engineType.name})")
        }

        if (task.engineType == EngineType.YTDLP) {
            startYtDlpJob(task)
            return
        }
        if (task.engineType == EngineType.TORRENT || torrentEngine.isMagnetOrTorrent(task.url)) {
            startTorrentJob(task)
            return
        }

        val effectiveTask = task.copy(headers = mergeWithSavedCookies(task.url, task.headers))
        val job = scope.launch {
            downloadDao.updateStatus(task.id, DownloadStatus.PROBING.name)
            val savedSegments = segmentDao.getForDownload(task.id).map { it.toDomain() }
            val segmentIdMap = ConcurrentHashMap<Int, Long>()
            savedSegments.forEach { segmentIdMap[it.segmentIndex] = it.id }

            val result = try {
                httpEngine.download(
                    task = effectiveTask,
                    existingSegments = savedSegments,
                    callbacks = object : EngineCallbacks {
                        override suspend fun onProbed(probe: ProbeResult) {
                            val enabledRules = ruleDao.getEnabledRules().map { it.toDomain() }
                            val current = downloadDao.getById(task.id) ?: return
                            val shouldRename = current.fileName.isBlank() ||
                                current.fileName.equals("download", ignoreCase = true) ||
                                current.fileName.startsWith("download_")
                            val finalName = if (shouldRename) {
                                val resolved = AutoOrganizeEngine.resolve(
                                    baseDownloadDir = defaultBaseDir(),
                                    url = probe.finalUrl,
                                    rawFileName = probe.fileName,
                                    mimeType = probe.mimeType,
                                    explicitCategory = null,
                                    explicitDir = null,
                                    rules = enabledRules,
                                )
                                AutoOrganizeEngine.ensureUniqueFileName(resolved.directory, resolved.fileName)
                            } else {
                                current.fileName
                            }
                            val targetPath = File(current.destinationDir, finalName).path
                            downloadDao.updateProbeMetadata(
                                id = task.id,
                                fileName = finalName,
                                filePath = targetPath,
                                mimeType = probe.mimeType,
                                totalBytes = probe.totalBytes,
                                supportsResume = probe.supportsRanges,
                                eTag = probe.eTag,
                                lastModified = probe.lastModified,
                            )
                        }

                        override suspend fun onSegmentsInitialized(segments: List<DownloadSegment>) {
                            segmentDao.deleteForDownload(task.id)
                            segmentIdMap.clear()
                            segments.forEach { seg ->
                                segmentDao.insertAll(listOf(SegmentEntity.fromDomain(seg)))
                            }
                            segmentDao.getForDownload(task.id).forEach { seg ->
                                segmentIdMap[seg.segmentIndex] = seg.id
                            }
                        }

                        override suspend fun onSegmentProgress(segment: DownloadSegment) {
                            val dbId = segmentIdMap[segment.segmentIndex] ?: return
                            segmentDao.updateProgress(dbId, segment.currentByte, segment.status.name)
                        }

                        override suspend fun onProgress(
                            downloadedBytes: Long,
                            speedBytesPerSec: Long,
                            etaSeconds: Long,
                            activeThreads: Int,
                        ) {
                            recordSpeedSample(task.id, speedBytesPerSec, task.elapsedActiveSeconds)
                            downloadDao.updateProgress(
                                id = task.id,
                                status = DownloadStatus.DOWNLOADING.name,
                                downloadedBytes = downloadedBytes,
                                speed = speedBytesPerSec,
                                eta = etaSeconds,
                                activeThreads = activeThreads,
                            )
                        }
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } finally {
                persistElapsedIfRunning(task.id)
                activeJobs.remove(task.id)
            }

            when (result) {
                is EngineResult.Completed -> {
                    val entity = downloadDao.getById(task.id)
                    val total = entity?.totalBytes ?: task.totalBytes
                    val doneBytes = if (total > 0L) total else entity?.downloadedBytes ?: task.downloadedBytes
                    downloadDao.updateProgress(
                        id = task.id,
                        status = DownloadStatus.COMPLETED.name,
                        downloadedBytes = doneBytes,
                        speed = 0L,
                        eta = 0L,
                        activeThreads = 0,
                    )
                    downloadDao.updateStatus(
                        id = task.id,
                        status = DownloadStatus.COMPLETED.name,
                        completedAt = System.currentTimeMillis(),
                    )
                    logEvent(task.id, "COMPLETED", "Completed (${FormatUtils.formatBytes(doneBytes)})", 100f, doneBytes, total)
                    postCompletionNotification(entity?.fileName ?: task.fileName, entity?.filePath ?: task.filePath, entity?.mimeType)
                }

                is EngineResult.Failed -> {
                    val newStatus = if (result.isNetworkError && !networkMonitor.currentNetworkState().isConnected) {
                        DownloadStatus.WAITING_NETWORK
                    } else {
                        DownloadStatus.FAILED
                    }
                    val current = downloadDao.getById(task.id)
                    downloadDao.updateProgress(
                        id = task.id,
                        status = newStatus.name,
                        downloadedBytes = current?.downloadedBytes ?: task.downloadedBytes,
                        speed = 0L,
                        eta = -1L,
                        activeThreads = 0,
                        errorMessage = result.message,
                        canRefreshLink = result.canRefreshLink,
                    )
                    logEvent(task.id, "FAILED", result.message)
                }
            }

            triggerScheduler()
        }

        activeJobs[task.id] = job
    }

    private fun startYtDlpJob(task: DownloadTask) {
        val job = scope.launch {
            downloadDao.updateStatus(task.id, DownloadStatus.PROBING.name)
            val formatSelector = task.headers["X-YtDlp-Format"] ?: "bv*+ba/b"
            val extractMp3 = task.headers["X-YtDlp-AudioMp3"] == "true"
            val cleanHeaders = task.headers.filterKeys { !it.startsWith("X-YtDlp-") }

            val result = try {
                YtDlpManager.download(
                    context = context,
                    processId = "ytdlp_${task.id}",
                    url = task.url,
                    outputDir = task.destinationDir,
                    formatSelector = formatSelector,
                    extractMp3 = extractMp3,
                    customFileName = task.fileName.takeIf { !it.startsWith("download_") },
                    cookieFile = cookieStore.exportNetscapeFileOrNull(),
                    headers = cleanHeaders,
                    onProgress = { update ->
                        val hasRealSize = update.totalBytes > 0L
                        val effectiveTotal = if (hasRealSize) update.totalBytes else 10_000L
                        val effectiveDone = if (hasRealSize && update.downloadedBytes >= 0L) {
                            update.downloadedBytes
                        } else {
                            (update.percent * 100).toLong().coerceIn(0L, 10_000L)
                        }
                        scope.launch {
                            downloadDao.updateProbeMetadata(
                                id = task.id,
                                fileName = task.fileName,
                                filePath = task.filePath,
                                mimeType = task.mimeType,
                                totalBytes = effectiveTotal,
                                supportsResume = false,
                                eTag = null,
                                lastModified = null,
                            )
                            recordSpeedSample(task.id, update.speedBytesPerSec, task.elapsedActiveSeconds)
                            downloadDao.updateProgress(
                                id = task.id,
                                status = DownloadStatus.DOWNLOADING.name,
                                downloadedBytes = effectiveDone,
                                speed = update.speedBytesPerSec,
                                eta = update.etaSeconds,
                                activeThreads = 1,
                            )
                        }
                    },
                )
            } finally {
                persistElapsedIfRunning(task.id)
                activeJobs.remove(task.id)
            }

            result.onSuccess {
                downloadDao.updateProgress(task.id, DownloadStatus.COMPLETED.name, 10_000L, 0L, 0L, 0)
                downloadDao.updateStatus(task.id, DownloadStatus.COMPLETED.name, completedAt = System.currentTimeMillis())
                logEvent(task.id, "COMPLETED", "yt-dlp finished", 100f, 10_000L, 10_000L)
                postCompletionNotification(task.fileName, task.filePath, "video/mp4")
            }.onFailure { err ->
                downloadDao.updateProgress(task.id, DownloadStatus.FAILED.name, task.downloadedBytes, 0L, -1L, 0, err.message ?: "yt-dlp failed")
                logEvent(task.id, "FAILED", err.message ?: "yt-dlp failed")
            }

            triggerScheduler()
        }
        activeJobs[task.id] = job
    }

    private fun startTorrentJob(task: DownloadTask) {
        val job = scope.launch {
            downloadDao.updateStatus(task.id, DownloadStatus.PROBING.name)
            val savedPriorities = torrentFileDao.getForDownload(task.id)
                .associate { it.fileIndex to (runCatching { FilePriority.valueOf(it.priority) }.getOrDefault(FilePriority.NORMAL)) }

            val result = try {
                torrentEngine.download(
                    taskId = task.id,
                    sourceUri = task.url,
                    saveDir = task.destinationDir,
                    sequential = true,
                    savedPriorities = savedPriorities,
                    onProgress = { progress ->
                        val resolvedPath = File(task.destinationDir, progress.name).path
                        downloadDao.updateProbeMetadata(
                            id = task.id,
                            fileName = progress.name,
                            filePath = resolvedPath,
                            mimeType = null,
                            totalBytes = progress.totalBytes,
                            supportsResume = true,
                            eTag = null,
                            lastModified = null,
                        )
                        if (progress.files.isNotEmpty()) {
                            torrentFileDao.upsertAll(progress.files.map { TorrentFileEntity.fromDomain(it) })
                        }
                        recordSpeedSample(task.id, if (progress.isFinished) 0L else progress.downloadRateBytesPerSec, task.elapsedActiveSeconds)
                        downloadDao.updateProgress(
                            id = task.id,
                            status = if (progress.isFinished) DownloadStatus.COMPLETED.name else DownloadStatus.DOWNLOADING.name,
                            downloadedBytes = progress.downloadedBytes,
                            speed = if (progress.isFinished) 0L else progress.downloadRateBytesPerSec,
                            eta = if (progress.isFinished) 0L else progress.etaSeconds,
                            activeThreads = progress.stats.numSeeds,
                        )
                    },
                )
            } finally {
                persistElapsedIfRunning(task.id)
                activeJobs.remove(task.id)
            }

            result.onSuccess {
                val current = downloadDao.getById(task.id)
                val total = current?.totalBytes ?: task.totalBytes
                val done = if (total > 0L) total else current?.downloadedBytes ?: 0L
                downloadDao.updateProgress(task.id, DownloadStatus.COMPLETED.name, done, 0L, 0L, 0)
                downloadDao.updateStatus(task.id, DownloadStatus.COMPLETED.name, completedAt = System.currentTimeMillis())
                logEvent(task.id, "COMPLETED", "Torrent finished (${FormatUtils.formatBytes(done)})", 100f, done, total)
                postCompletionNotification(current?.fileName ?: task.fileName, current?.filePath ?: task.filePath, null)
            }.onFailure { err ->
                downloadDao.updateProgress(task.id, DownloadStatus.FAILED.name, task.downloadedBytes, 0L, -1L, 0, err.message ?: "Torrent failed")
                logEvent(task.id, "FAILED", err.message ?: "Torrent failed")
            }

            triggerScheduler()
        }
        activeJobs[task.id] = job
    }

    private suspend fun recordSpeedSample(taskId: Long, speed: Long, baseElapsedSec: Long) {
        if (speed > 0L) {
            val prevPeak = activePeakSpeeds[taskId] ?: 0L
            if (speed > prevPeak) activePeakSpeeds[taskId] = speed
            activeSpeedSum[taskId] = (activeSpeedSum[taskId] ?: 0L) + speed
            activeSpeedSamples[taskId] = (activeSpeedSamples[taskId] ?: 0) + 1
        }
        val samples = activeSpeedSamples[taskId] ?: 0
        val avg = if (samples > 0) (activeSpeedSum[taskId] ?: 0L) / samples else 0L
        val peak = activePeakSpeeds[taskId] ?: 0L
        val startMs = activeStartTimes[taskId] ?: System.currentTimeMillis()
        val elapsed = baseElapsedSec + ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(0L)
        downloadDao.updateStats(taskId, avg, peak, elapsed)

        val currentHist = _taskSpeedHistory.value[taskId].orEmpty()
        val nextHist = (currentHist + speed).takeLast(32)
        _taskSpeedHistory.value = _taskSpeedHistory.value + (taskId to nextHist)
    }

    private suspend fun persistElapsedIfRunning(taskId: Long) {
        val startMs = activeStartTimes.remove(taskId) ?: return
        val entity = downloadDao.getById(taskId) ?: return
        val deltaSec = ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(0L)
        val peak = maxOf(entity.peakSpeedBytesPerSec, activePeakSpeeds.remove(taskId) ?: 0L)
        val samples = activeSpeedSamples.remove(taskId) ?: 0
        val sum = activeSpeedSum.remove(taskId) ?: 0L
        val avg = if (samples > 0) sum / samples else entity.avgSpeedBytesPerSec
        downloadDao.updateStats(taskId, avg, peak, entity.elapsedActiveSeconds + deltaSec)
    }

    private suspend fun logEvent(
        downloadId: Long,
        type: String,
        message: String,
        progressPercent: Float = 0f,
        downloadedBytes: Long = 0L,
        totalBytes: Long = -1L,
    ) {
        runCatching {
            eventDao.insert(
                DownloadEventEntity(
                    downloadId = downloadId,
                    eventType = type,
                    message = message,
                    progressPercent = progressPercent,
                    downloadedBytes = downloadedBytes,
                    totalBytes = totalBytes,
                ),
            )
        }
    }

    private fun postCompletionNotification(fileName: String, filePath: String, mimeType: String?) {
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = "downloads_completed"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ch = NotificationChannel(
                    channelId,
                    "Completed Downloads",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply { description = "Notifies when a download completes with Open & Share buttons" }
                nm.createNotificationChannel(ch)
            }
            val file = File(filePath)
            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Download complete")
                .setContentText(fileName)
                .setAutoCancel(true)

            if (file.exists()) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val openIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mimeType ?: "*/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType ?: "*/*"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val openPi = PendingIntent.getActivity(
                    context,
                    fileName.hashCode(),
                    Intent.createChooser(openIntent, "Open"),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                val sharePi = PendingIntent.getActivity(
                    context,
                    fileName.hashCode() + 1,
                    Intent.createChooser(shareIntent, "Share"),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                builder.setContentIntent(openPi)
                builder.addAction(android.R.drawable.ic_media_play, "Open", openPi)
                builder.addAction(android.R.drawable.ic_menu_share, "Share", sharePi)
            }
            nm.notify(3000 + (fileName.hashCode() and 0x7FFF), builder.build())
        }
    }
}
