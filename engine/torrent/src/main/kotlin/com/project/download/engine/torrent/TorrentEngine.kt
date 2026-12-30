package com.project.download.engine.torrent

import android.util.Log
import com.project.download.core.model.FilePriority
import com.project.download.core.model.PersistedTorrentFile
import com.project.download.core.network.HttpClientFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.libtorrent4j.Priority
import org.libtorrent4j.SessionManager
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.TorrentStatus
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class TorrentLiveStats(
    val stateLabel: String,
    val numSeeds: Int,
    val numPeers: Int,
    val listSeeds: Int,
    val listPeers: Int,
    val numConnections: Int,
    val downloadRateBytesPerSec: Long,
    val uploadRateBytesPerSec: Long,
    val totalUploadedBytes: Long,
    val shareRatio: Float,
    val piecesDone: Int,
    val piecesTotal: Int,
    val isSequential: Boolean,
)

data class TorrentProgress(
    val name: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val downloadRateBytesPerSec: Long,
    val etaSeconds: Long,
    val stats: TorrentLiveStats,
    val files: List<PersistedTorrentFile>,
    val isFinished: Boolean,
)

/**
 * BitTorrent / magnet engine backed by libtorrent4j.
 * Exposes live peer/seed/connection/ratio stats, per-file progress & priority,
 * Force Recheck, and optional sequential piece download for anime batches.
 */
class TorrentEngine(
    private val httpClient: OkHttpClient = HttpClientFactory.create(),
) {

    companion object {
        private const val TAG = "TorrentEngine"
        private const val POLL_INTERVAL_MS = 650L
        private const val MAGNET_TIMEOUT_SEC = 60
    }

    private val sessionLock = Any()
    @Volatile
    private var session: SessionManager? = null
    @Volatile
    var seedAfterComplete: Boolean = false
    @Volatile
    var extraTrackers: List<String> = emptyList()
    private val activeHandles = ConcurrentHashMap<Long, TorrentHandle>()
    private val stopSeedingRequested = ConcurrentHashMap.newKeySet<Long>()

    private val _liveStats = MutableStateFlow<Map<Long, TorrentLiveStats>>(emptyMap())
    val liveStats: StateFlow<Map<Long, TorrentLiveStats>> = _liveStats.asStateFlow()

    private fun ensureSession(): SessionManager {
        session?.let { if (it.isRunning) return it }
        synchronized(sessionLock) {
            val existing = session
            if (existing != null && existing.isRunning) return existing
            val manager = SessionManager()
            manager.start()
            session = manager
            return manager
        }
    }

    fun isMagnetOrTorrent(uri: String): Boolean {
        val lower = uri.trim().lowercase()
        return lower.startsWith("magnet:") || lower.endsWith(".torrent")
    }

    fun extractDisplayName(magnetUri: String): String {
        val dn = Regex("[?&]dn=([^&]+)", RegexOption.IGNORE_CASE)
            .find(magnetUri)?.groupValues?.getOrNull(1)
        if (!dn.isNullOrBlank()) {
            return runCatching { java.net.URLDecoder.decode(dn, "UTF-8") }.getOrDefault(dn)
        }
        return "torrent_${System.currentTimeMillis()}"
    }

    suspend fun download(
        taskId: Long,
        sourceUri: String,
        saveDir: String,
        sequential: Boolean = true,
        savedPriorities: Map<Int, FilePriority> = emptyMap(),
        onProgress: suspend (TorrentProgress) -> Unit,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(saveDir).apply { mkdirs() }
            val sm = ensureSession()

            // Reuse existing handle if already in memory (e.g., resumed after pause!)
            val handle = activeHandles[taskId]?.takeIf { it.isValid } ?: run {
                val trimmedUri = sourceUri.trim()
                val info = when {
                    trimmedUri.startsWith("magnet:", ignoreCase = true) -> {
                        val metadata = sm.fetchMagnet(trimmedUri, MAGNET_TIMEOUT_SEC, dir)
                            ?: throw IllegalStateException("Timed out fetching magnet metadata (no peers/DHT yet)")
                        TorrentInfo(metadata)
                    }
                    trimmedUri.startsWith("http://", ignoreCase = true) || trimmedUri.startsWith("https://", ignoreCase = true) -> {
                        val request = Request.Builder()
                            .url(trimmedUri)
                            .header("User-Agent", HttpClientFactory.DEFAULT_USER_AGENT)
                            .get()
                            .build()
                        val bytes = httpClient.newCall(request).execute().use { resp ->
                            if (!resp.isSuccessful) {
                                throw IllegalStateException("Failed to fetch .torrent (HTTP ${resp.code})")
                            }
                            resp.body?.bytes() ?: throw IllegalStateException("Empty .torrent response")
                        }
                        TorrentInfo(bytes)
                    }
                    else -> {
                        val torrentFile = File(trimmedUri)
                        if (!torrentFile.exists()) {
                            throw IllegalArgumentException("Torrent file not found: $trimmedUri")
                        }
                        TorrentInfo(torrentFile)
                    }
                }
                sm.download(info, dir)
                sm.find(info.infoHash())
                    ?: throw IllegalStateException("Failed to add torrent to session")
            }

            if (sequential) {
                runCatching { handle.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD) }
            }
            if (extraTrackers.isNotEmpty()) {
                runCatching {
                    extraTrackers.forEach { tracker ->
                        handle.addTracker(org.libtorrent4j.AnnounceEntry(tracker))
                    }
                }
            }
            if (savedPriorities.isNotEmpty()) {
                applyPriorityMap(handle, savedPriorities)
            }
            activeHandles[taskId] = handle
            handle.resume()

            try {
                var stallTicks = 0
                while (isActive) {
                    if (!handle.isValid) {
                        throw IllegalStateException("Torrent handle became invalid")
                    }
                    if (stopSeedingRequested.remove(taskId)) {
                        handle.pause()
                        _liveStats.value[taskId]?.let { updateLiveStats(taskId, it.copy(stateLabel = "COMPLETED", downloadRateBytesPerSec = 0L, uploadRateBytesPerSec = 0L)) }
                        val infoNow = runCatching { handle.torrentFile() }.getOrNull()
                        val nameNow = infoNow?.name()?.takeIf { it.isNotBlank() } ?: extractDisplayName(sourceUri)
                        return@runCatching File(dir, nameNow).path
                    }
                    val status = handle.status()
                    val info = runCatching { handle.torrentFile() }.getOrNull()
                    val name = info?.name()?.takeIf { it.isNotBlank() }
                        ?: status.name()?.takeIf { it.isNotBlank() }
                        ?: extractDisplayName(sourceUri)
                    val total = status.totalWanted()
                    val done = status.totalWantedDone()
                    val downRate = status.downloadPayloadRate().toLong().coerceAtLeast(0L)
                    val upRate = status.uploadPayloadRate().toLong().coerceAtLeast(0L)
                    val totalUploaded = status.allTimeUpload().coerceAtLeast(0L)
                    val ratio = if (done > 0L) (totalUploaded.toFloat() / done.toFloat()) else 0f
                    val remaining = (total - done).coerceAtLeast(0L)
                    val eta = if (downRate > 0L && total > 0L) remaining / downRate else -1L
                    val isFinished = status.isFinished || status.isSeeding ||
                        status.state() == TorrentStatus.State.FINISHED ||
                        status.state() == TorrentStatus.State.SEEDING

                    // If stalled with 0 seeds/peers for ~15s while downloading, gently re-announce trackers & DHT
                    if (!isFinished && status.numSeeds() == 0 && status.numPeers() == 0 && downRate == 0L) {
                        stallTicks++
                        if (stallTicks >= 15) {
                            stallTicks = 0
                            runCatching { handle.forceReannounce() }
                            runCatching { handle.forceDHTAnnounce() }
                        }
                    } else {
                        stallTicks = 0
                    }

                    val stats = TorrentLiveStats(
                        stateLabel = if (isFinished && seedAfterComplete) "SEEDING" else if (isFinished) "COMPLETED" else status.state().name.replace('_', ' '),
                        numSeeds = status.numSeeds(),
                        numPeers = status.numPeers(),
                        listSeeds = status.listSeeds(),
                        listPeers = status.listPeers(),
                        numConnections = status.numConnections(),
                        downloadRateBytesPerSec = downRate,
                        uploadRateBytesPerSec = upRate,
                        totalUploadedBytes = totalUploaded,
                        shareRatio = ratio,
                        piecesDone = status.numPieces(),
                        piecesTotal = info?.numPieces() ?: 0,
                        isSequential = sequential,
                    )
                    updateLiveStats(taskId, stats)

                    val files = readFilesFromHandle(taskId, handle)
                    onProgress(
                        TorrentProgress(
                            name = name,
                            totalBytes = if (total > 0L) total else -1L,
                            downloadedBytes = done.coerceAtLeast(0L),
                            downloadRateBytesPerSec = downRate,
                            etaSeconds = eta,
                            stats = stats,
                            files = files,
                            isFinished = isFinished,
                        ),
                    )

                    if (isFinished && !seedAfterComplete) {
                        handle.pause()
                        updateLiveStats(taskId, stats.copy(stateLabel = "COMPLETED"))
                        return@runCatching File(dir, name).path
                    }
                    if (isFinished && seedAfterComplete) {
                        updateLiveStats(taskId, stats.copy(stateLabel = "SEEDING"))
                    }
                    delay(POLL_INTERVAL_MS)
                }
                throw CancellationException("Torrent paused")
            } catch (e: CancellationException) {
                runCatching { handle.pause() }
                _liveStats.value[taskId]?.let { updateLiveStats(taskId, it.copy(stateLabel = "PAUSED", downloadRateBytesPerSec = 0L, uploadRateBytesPerSec = 0L)) }
                throw e
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
            Log.e(TAG, "Torrent download failed", err)
        }
    }

    private fun readFilesFromHandle(taskId: Long, handle: TorrentHandle): List<PersistedTorrentFile> {
        return runCatching {
            val info = handle.torrentFile() ?: return emptyList()
            val storage = info.files()
            val count = storage.numFiles()
            val priorities = handle.filePriorities()
            val progressBytes = handle.fileProgress()
            (0 until count).map { idx ->
                val prio = priorities.getOrNull(idx) ?: Priority.DEFAULT
                PersistedTorrentFile(
                    downloadId = taskId,
                    fileIndex = idx,
                    path = storage.filePath(idx),
                    sizeBytes = storage.fileSize(idx),
                    downloadedBytes = progressBytes.getOrNull(idx)?.coerceAtLeast(0L) ?: 0L,
                    priority = fromLibTorrentPriority(prio),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun applyPriorityMap(handle: TorrentHandle, map: Map<Int, FilePriority>) {
        runCatching {
            val info = handle.torrentFile() ?: return
            val count = info.files().numFiles()
            val priorities = Array(count) { idx ->
                toLibTorrentPriority(map[idx] ?: FilePriority.NORMAL)
            }
            handle.prioritizeFiles(priorities)
        }
    }

    fun setFilePriority(taskId: Long, fileIndex: Int, priority: FilePriority) {
        val handle = activeHandles[taskId]?.takeIf { it.isValid } ?: return
        runCatching {
            handle.filePriority(fileIndex, toLibTorrentPriority(priority))
        }
    }

    fun setAllFilesPriority(taskId: Long, priority: FilePriority) {
        val handle = activeHandles[taskId]?.takeIf { it.isValid } ?: return
        runCatching {
            val count = handle.torrentFile()?.files()?.numFiles() ?: return
            val arr = Array(count) { toLibTorrentPriority(priority) }
            handle.prioritizeFiles(arr)
        }
    }

    fun forceRecheck(taskId: Long): Boolean {
        val handle = activeHandles[taskId]?.takeIf { it.isValid } ?: return false
        return runCatching {
            handle.forceRecheck()
            true
        }.getOrDefault(false)
    }

    fun stopSeeding(taskId: Long) {
        stopSeedingRequested.add(taskId)
    }

    fun pause(taskId: Long) {
        activeHandles[taskId]?.takeIf { it.isValid }?.let { runCatching { it.pause() } }
    }

    fun remove(taskId: Long) {
        val handle = activeHandles.remove(taskId)
        _liveStats.value = _liveStats.value - taskId
        if (handle != null) {
            runCatching {
                handle.pause()
                session?.remove(handle)
            }
        }
    }

    suspend fun fetchTrackerList(url: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url.trim()).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val text = resp.body?.string().orEmpty()
                val trackers = text.lineSequence()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.startsWith("#") }
                    .distinct()
                    .toList()
                extraTrackers = trackers
                trackers
            }
        }
    }

    private fun updateLiveStats(taskId: Long, stats: TorrentLiveStats) {
        _liveStats.value = _liveStats.value + (taskId to stats)
    }

    private fun toLibTorrentPriority(priority: FilePriority): Priority = when (priority) {
        FilePriority.SKIP -> Priority.IGNORE
        FilePriority.LOW -> Priority.LOW
        FilePriority.NORMAL -> Priority.DEFAULT
        FilePriority.HIGH -> Priority.TOP_PRIORITY
    }

    private fun fromLibTorrentPriority(priority: Priority): FilePriority = when (priority) {
        Priority.IGNORE -> FilePriority.SKIP
        Priority.LOW -> FilePriority.LOW
        Priority.TOP_PRIORITY -> FilePriority.HIGH
        else -> FilePriority.NORMAL
    }
}
