package com.project.download.engine.http

import com.project.download.core.model.DownloadSegment
import com.project.download.core.model.DownloadTask
import com.project.download.core.model.ProbeResult
import com.project.download.core.model.SegmentStatus
import com.project.download.core.network.BandwidthLimiter
import com.project.download.core.network.HttpClientFactory
import com.project.download.engine.api.DownloadEngine
import com.project.download.engine.api.EngineCallbacks
import com.project.download.engine.api.EngineResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * High-speed adaptive segmented HTTP/HTTPS engine featuring:
 * - Dynamic Work-Stealing: when a worker finishes its chunk early, it steals the back half
 *   of the slowest remaining active chunk (>= 2 MB left) so all threads stay saturated!
 * - Decoupled Room persistence ticker (zero SQLite contention on hot network/disk threads).
 * - 128 KB socket reads + 512 KB batched RandomAccessFile writes.
 * - Google Drive virus-scan interstitial bypass preserving signed tokens.
 */
class HttpDownloadEngine(
    private val client: OkHttpClient = HttpClientFactory.create(),
) : DownloadEngine {

    companion object {
        private const val MIN_SIZE_FOR_MULTITHREAD = 1L * 1024L * 1024L // 1 MB
        private const val MIN_STEAL_REMAINING_BYTES = 2L * 1024L * 1024L // 2 MB
        private const val READ_BUFFER_SIZE = 128 * 1024 // 128 KB socket reads
        private const val DISK_FLUSH_SIZE = 512 * 1024  // 512 KB batched disk writes
        private const val MAX_RETRIES_PER_SEGMENT = 5
        private const val PROGRESS_INTERVAL_MS = 350L
    }

    private class MutableSegmentState(
        val index: Int,
        val startByte: Long,
        currentByte: Long,
        endByte: Long,
        status: SegmentStatus,
    ) {
        val currentByte = AtomicLong(currentByte)
        val endByte = AtomicLong(endByte)
        val status = AtomicReference(status)

        fun toSnapshot(downloadId: Long): DownloadSegment = DownloadSegment(
            downloadId = downloadId,
            segmentIndex = index,
            startByte = startByte,
            currentByte = currentByte.get(),
            endByte = endByte.get(),
            status = status.get(),
        )
    }

    override suspend fun probe(url: String, headers: Map<String, String>): ProbeResult =
        withContext(Dispatchers.IO) {
            val normalizedUrl = GoogleDriveHelper.normalizeDirectUrl(url)
            val headRequest = buildRequest(normalizedUrl, headers) { head() }
            val headResult = runCatching {
                client.newCall(headRequest).execute().use { response ->
                    if (response.isSuccessful) extractProbeResult(response, normalizedUrl) else null
                }
            }.getOrNull()

            if (headResult != null &&
                headResult.totalBytes > 0L &&
                headResult.supportsRanges &&
                headResult.mimeType?.contains("text/html", ignoreCase = true) != true
            ) {
                return@withContext headResult
            }

            val rangeRequest = buildRequest(normalizedUrl, headers) {
                header("Range", "bytes=0-0")
                get()
            }
            client.newCall(rangeRequest).execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    if (headResult != null) return@withContext headResult
                    throw IOException("HTTP ${response.code}: ${response.message}")
                }
                val contentType = response.header("Content-Type").orEmpty()
                if (GoogleDriveHelper.isGoogleDriveUrl(normalizedUrl) && contentType.contains("text/html", true)) {
                    val html = response.body?.string().orEmpty()
                    val bypassed = GoogleDriveHelper.extractConfirmedUrlFromHtml(html)
                    if (bypassed != null && bypassed != normalizedUrl) {
                        val confirmReq = buildRequest(bypassed, headers) {
                            header("Range", "bytes=0-0")
                            get()
                        }
                        client.newCall(confirmReq).execute().use { confirmResp ->
                            if (confirmResp.isSuccessful || confirmResp.code == 206) {
                                return@withContext extractProbeResult(confirmResp, bypassed)
                            }
                        }
                    }
                }
                extractProbeResult(response, normalizedUrl)
            }
        }

    override suspend fun download(
        task: DownloadTask,
        existingSegments: List<DownloadSegment>,
        callbacks: EngineCallbacks,
    ): EngineResult = withContext(Dispatchers.IO) {
        val targetFile = File(task.filePath)
        targetFile.parentFile?.mkdirs()

        val probe = try {
            probe(task.url, task.headers)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val code = parseHttpCode(e.message)
            return@withContext EngineResult.Failed(
                message = e.message ?: "Failed to connect to server",
                canRefreshLink = code in setOf(401, 403, 404, 410),
                isNetworkError = e is UnknownHostException || e is SocketTimeoutException,
            )
        }

        val isGenericName = task.fileName.isBlank() ||
            task.fileName.equals("download", ignoreCase = true) ||
            task.fileName.startsWith("download_")
        val effectiveProbe = if (!isGenericName) probe.copy(fileName = task.fileName) else probe
        callbacks.onProbed(effectiveProbe)

        if (GoogleDriveHelper.isGoogleDriveUrl(probe.finalUrl) &&
            probe.mimeType?.contains("text/html", ignoreCase = true) == true
        ) {
            return@withContext EngineResult.Failed(
                message = "Google Drive returned a login/warning page instead of the file. Re-save Google cookies in Settings or paste the fresh 'Download anyway' link.",
                canRefreshLink = true,
            )
        }

        val canUseRanges = probe.supportsRanges && probe.totalBytes >= MIN_SIZE_FOR_MULTITHREAD
        val threadCount = if (canUseRanges) task.maxThreads.coerceIn(1, 16) else 1

        val canReuseExisting = existingSegments.isNotEmpty() &&
            probe.totalBytes > 0L &&
            task.totalBytes == probe.totalBytes &&
            (task.eTag == null || probe.eTag == null || task.eTag == probe.eTag) &&
            targetFile.exists()

        val initialSegments = if (canReuseExisting) {
            existingSegments
        } else {
            val fresh = buildSegments(task.id, probe.totalBytes, threadCount)
            if (probe.totalBytes > 0L) {
                preAllocateFile(targetFile, probe.totalBytes)
            } else if (!targetFile.exists()) {
                targetFile.createNewFile()
            }
            callbacks.onSegmentsInitialized(fresh)
            fresh
        }

        val stateMap = ConcurrentHashMap<Int, MutableSegmentState>()
        val nextIndex = AtomicInteger(0)
        initialSegments.forEach { seg ->
            stateMap[seg.segmentIndex] = MutableSegmentState(
                index = seg.segmentIndex,
                startByte = seg.startByte,
                currentByte = seg.currentByte,
                endByte = seg.endByte,
                status = seg.status,
            )
            if (seg.segmentIndex >= nextIndex.get()) {
                nextIndex.set(seg.segmentIndex + 1)
            }
        }

        val stealMutex = Mutex()
        val totalDownloaded = AtomicLong(
            initialSegments.sumOf { (it.currentByte - it.startByte).coerceAtLeast(0L) },
        )
        val activeThreads = AtomicInteger(0)
        val lastReportedTime = AtomicLong(System.currentTimeMillis())
        val lastReportedBytes = AtomicLong(totalDownloaded.get())
        val smoothedSpeedBits = AtomicLong(java.lang.Double.doubleToRawLongBits(0.0))

        suspend fun flushProgressAndSegments() {
            val now = System.currentTimeMillis()
            val dt = now - lastReportedTime.get()
            val currentBytes = totalDownloaded.get()
            val deltaBytes = (currentBytes - lastReportedBytes.get()).coerceAtLeast(0L)
            val instantSpeed = if (dt > 0) (deltaBytes * 1000.0) / dt else 0.0
            val prevSmoothed = java.lang.Double.longBitsToDouble(smoothedSpeedBits.get())
            val newSmoothed = if (prevSmoothed <= 0.0) instantSpeed else (prevSmoothed * 0.45 + instantSpeed * 0.55)
            smoothedSpeedBits.set(java.lang.Double.doubleToRawLongBits(newSmoothed))
            val speedLong = newSmoothed.toLong().coerceAtLeast(0L)
            val eta = if (probe.totalBytes > 0L && speedLong > 0L) {
                ((probe.totalBytes - currentBytes).coerceAtLeast(0L)) / speedLong
            } else {
                -1L
            }
            lastReportedTime.set(now)
            lastReportedBytes.set(currentBytes)

            val snapshots = stateMap.values.sortedBy { it.index }.map { it.toSnapshot(task.id) }
            snapshots.forEach { callbacks.onSegmentProgress(it) }
            callbacks.onProgress(
                downloadedBytes = currentBytes,
                speedBytesPerSec = speedLong,
                etaSeconds = eta,
                activeThreads = activeThreads.get(),
            )
        }

        /**
         * Dynamic Work-Stealing: finds the active/pending segment with the most bytes left,
         * splits its remaining tail in half, and hands the upper half to this idle worker.
         */
        suspend fun tryStealWork(): MutableSegmentState? {
            if (!canUseRanges) return null
            return stealMutex.withLock {
                // First check for any pending (unstarted) segment
                val pending = stateMap.values.firstOrNull {
                    it.status.get() == SegmentStatus.PENDING &&
                        (it.endByte.get() < 0L || it.currentByte.get() <= it.endByte.get())
                }
                if (pending != null) {
                    pending.status.set(SegmentStatus.DOWNLOADING)
                    return@withLock pending
                }

                // Otherwise find the segment with the largest remaining byte tail
                val candidate = stateMap.values
                    .filter { it.status.get() == SegmentStatus.DOWNLOADING && it.endByte.get() >= 0L }
                    .maxByOrNull { it.endByte.get() - it.currentByte.get() }
                    ?: return@withLock null

                val cur = candidate.currentByte.get()
                val end = candidate.endByte.get()
                val remaining = end - cur + 1L
                if (remaining < MIN_STEAL_REMAINING_BYTES) return@withLock null

                val splitPoint = cur + (remaining / 2L)
                // Shrink original worker's target boundary safely (its loop checks endByte live!)
                candidate.endByte.set(splitPoint - 1L)

                val stolen = MutableSegmentState(
                    index = nextIndex.getAndIncrement(),
                    startByte = splitPoint,
                    currentByte = splitPoint,
                    endByte = end,
                    status = SegmentStatus.DOWNLOADING,
                )
                stateMap[stolen.index] = stolen
                stolen
            }
        }

        return@withContext try {
            coroutineScope {
                val reporterJob = launch(Dispatchers.IO) {
                    while (isActive) {
                        delay(PROGRESS_INTERVAL_MS)
                        flushProgressAndSegments()
                    }
                }

                val pendingInitial = stateMap.values
                    .filter {
                        it.status.get() != SegmentStatus.COMPLETED &&
                            (it.endByte.get() < 0L || it.currentByte.get() <= it.endByte.get())
                    }
                    .sortedBy { it.index }

                val workerCount = if (canUseRanges) threadCount else 1
                val results = try {
                    (0 until workerCount).map { workerIdx ->
                        async(Dispatchers.IO) {
                            var work: MutableSegmentState? = pendingInitial.getOrNull(workerIdx)
                            if (work != null) {
                                work.status.set(SegmentStatus.DOWNLOADING)
                            }
                            while (isActive) {
                                val currentWork = work ?: tryStealWork() ?: break
                                val res = downloadSegmentWithRetry(
                                    url = probe.finalUrl,
                                    headers = task.headers,
                                    file = targetFile,
                                    segState = currentWork,
                                    totalBytes = probe.totalBytes,
                                    totalDownloaded = totalDownloaded,
                                    activeThreads = activeThreads,
                                )
                                if (res is EngineResult.Failed) {
                                    return@async res
                                }
                                work = null // Attempt to steal more work!
                            }
                            EngineResult.Completed
                        }
                    }.awaitAll()
                } finally {
                    reporterJob.cancel()
                    withContext(NonCancellable) {
                        // Persist final segment layout including any stolen segments
                        val finalList = stateMap.values.sortedBy { it.index }.map { it.toSnapshot(task.id) }
                        if (finalList.size != initialSegments.size) {
                            callbacks.onSegmentsInitialized(finalList)
                        }
                        flushProgressAndSegments()
                    }
                }

                results.firstOrNull { it is EngineResult.Failed } ?: EngineResult.Completed
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            EngineResult.Failed(
                message = e.message ?: "Unexpected download error",
                isNetworkError = e is IOException,
            )
        }
    }

    private suspend fun downloadSegmentWithRetry(
        url: String,
        headers: Map<String, String>,
        file: File,
        segState: MutableSegmentState,
        totalBytes: Long,
        totalDownloaded: AtomicLong,
        activeThreads: AtomicInteger,
    ): EngineResult = withContext(Dispatchers.IO) {
        var attempt = 0

        while (attempt <= MAX_RETRIES_PER_SEGMENT && isActive) {
            activeThreads.incrementAndGet()
            try {
                val startOffset = segState.currentByte.get()
                val reqEnd = segState.endByte.get()
                if (reqEnd >= 0L && startOffset > reqEnd) {
                    segState.status.set(SegmentStatus.COMPLETED)
                    return@withContext EngineResult.Completed
                }

                val request = buildRequest(url, headers) {
                    if (reqEnd >= 0L) {
                        header("Range", "bytes=$startOffset-$reqEnd")
                    } else if (startOffset > 0L) {
                        header("Range", "bytes=$startOffset-")
                    }
                    header("Accept-Encoding", "identity")
                    get()
                }

                client.newCall(request).execute().use { response ->
                    val code = response.code
                    if (code in setOf(401, 403, 404, 410)) {
                        segState.status.set(SegmentStatus.FAILED)
                        return@withContext EngineResult.Failed(
                            message = "Link expired or access denied (HTTP $code)",
                            canRefreshLink = true,
                        )
                    }
                    if (code == 429 || code in 500..599) {
                        throw IOException("Server busy (HTTP $code)")
                    }
                    if (!response.isSuccessful && code != 206) {
                        segState.status.set(SegmentStatus.FAILED)
                        return@withContext EngineResult.Failed(message = "HTTP $code: ${response.message}")
                    }

                    val isSingleStreamFallback = code == 200 && startOffset > segState.startByte
                    var writeOffset = if (isSingleStreamFallback && segState.index == 0) {
                        totalDownloaded.addAndGet(-(startOffset - segState.startByte))
                        segState.currentByte.set(0L)
                        0L
                    } else {
                        startOffset
                    }

                    val body = response.body ?: throw IOException("Empty response body")
                    val input = body.byteStream()
                    val readBuffer = ByteArray(READ_BUFFER_SIZE)
                    val flushBuffer = ByteArray(DISK_FLUSH_SIZE)
                    var flushPos = 0

                    RandomAccessFile(file, "rw").use { raf ->
                        raf.seek(writeOffset)
                        segState.status.set(SegmentStatus.DOWNLOADING)

                        try {
                            while (isActive) {
                                // Live-check endByte in case another idle worker stole our tail!
                                val currentEnd = segState.endByte.get()
                                val currentPos = writeOffset + flushPos
                                val remaining = if (currentEnd >= 0L) {
                                    (currentEnd - currentPos + 1L).coerceAtLeast(0L)
                                } else {
                                    Long.MAX_VALUE
                                }
                                if (remaining == 0L) break

                                val toRead = minOf(readBuffer.size.toLong(), remaining).toInt()
                                val read = input.read(readBuffer, 0, toRead)
                                if (read == -1) break

                                if (flushPos + read > flushBuffer.size) {
                                    if (flushPos > 0) {
                                        raf.write(flushBuffer, 0, flushPos)
                                        writeOffset += flushPos
                                        flushPos = 0
                                    }
                                    if (read >= flushBuffer.size) {
                                        raf.write(readBuffer, 0, read)
                                        writeOffset += read
                                    } else {
                                        System.arraycopy(readBuffer, 0, flushBuffer, 0, read)
                                        flushPos = read
                                    }
                                } else {
                                    System.arraycopy(readBuffer, 0, flushBuffer, flushPos, read)
                                    flushPos += read
                                }

                                totalDownloaded.addAndGet(read.toLong())
                                segState.currentByte.set(writeOffset + flushPos)
                                BandwidthLimiter.acquire(read)
                            }
                        } finally {
                            if (flushPos > 0) {
                                raf.write(flushBuffer, 0, flushPos)
                                writeOffset += flushPos
                                flushPos = 0
                                segState.currentByte.set(writeOffset)
                            }
                        }
                    }

                    if (!isActive) {
                        segState.status.set(SegmentStatus.PAUSED)
                        throw CancellationException("Download paused")
                    }

                    val liveEnd = segState.endByte.get()
                    if (liveEnd >= 0L && writeOffset <= liveEnd) {
                        throw IOException("Connection closed early ($writeOffset/${liveEnd + 1} bytes)")
                    }
                    if (totalBytes > 0L && liveEnd < 0L && writeOffset < totalBytes) {
                        throw IOException("Incomplete stream ($writeOffset/$totalBytes bytes)")
                    }

                    segState.status.set(SegmentStatus.COMPLETED)
                    return@withContext EngineResult.Completed
                }
            } catch (e: CancellationException) {
                segState.status.set(SegmentStatus.PAUSED)
                throw e
            } catch (e: IOException) {
                attempt++
                segState.status.set(if (attempt > MAX_RETRIES_PER_SEGMENT) SegmentStatus.FAILED else SegmentStatus.PENDING)
                if (attempt > MAX_RETRIES_PER_SEGMENT) {
                    return@withContext EngineResult.Failed(
                        message = e.message ?: "Connection lost after $MAX_RETRIES_PER_SEGMENT retries",
                        isNetworkError = e is UnknownHostException || e is SocketTimeoutException,
                    )
                }
                delay((1000L shl (attempt - 1)).coerceAtMost(16_000L))
            } finally {
                activeThreads.decrementAndGet()
            }
        }

        EngineResult.Failed("Download interrupted", isNetworkError = true)
    }

    private fun buildSegments(downloadId: Long, totalBytes: Long, threadCount: Int): List<DownloadSegment> {
        if (totalBytes <= 0L || threadCount <= 1) {
            return listOf(
                DownloadSegment(
                    downloadId = downloadId,
                    segmentIndex = 0,
                    startByte = 0L,
                    currentByte = 0L,
                    endByte = if (totalBytes > 0L) totalBytes - 1 else -1L,
                ),
            )
        }
        val chunkSize = totalBytes / threadCount
        return (0 until threadCount).map { index ->
            val start = index * chunkSize
            val end = if (index == threadCount - 1) totalBytes - 1 else (start + chunkSize - 1)
            DownloadSegment(
                downloadId = downloadId,
                segmentIndex = index,
                startByte = start,
                currentByte = start,
                endByte = end,
            )
        }
    }

    private fun preAllocateFile(file: File, totalBytes: Long) {
        RandomAccessFile(file, "rw").use { raf -> raf.setLength(totalBytes) }
    }

    private fun buildRequest(
        url: String,
        headers: Map<String, String>,
        methodBlock: Request.Builder.() -> Unit,
    ): Request {
        val builder = Request.Builder().url(url)
        var hasUserAgent = false
        headers.forEach { (key, value) ->
            if (key.isNotBlank()) {
                if (key.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
                builder.header(key.trim(), value.trim())
            }
        }
        if (!hasUserAgent) {
            builder.header("User-Agent", HttpClientFactory.DEFAULT_USER_AGENT)
        }
        builder.methodBlock()
        return builder.build()
    }

    private fun extractProbeResult(response: Response, originalUrl: String): ProbeResult {
        val finalUrl = response.request.url.toString().ifBlank { originalUrl }
        val mimeType = response.header("Content-Type")?.substringBefore(';')?.trim()
        val acceptRanges = response.header("Accept-Ranges")
        val contentRange = response.header("Content-Range")
        val eTag = response.header("ETag")
        val lastModified = response.header("Last-Modified")

        val totalFromContentRange = contentRange
            ?.substringAfter('/', "")
            ?.trim()
            ?.takeIf { it != "*" }
            ?.toLongOrNull()

        val totalBytes = when {
            totalFromContentRange != null -> totalFromContentRange
            response.code == 206 -> -1L
            else -> response.header("Content-Length")?.toLongOrNull() ?: -1L
        }

        val supportsRanges = response.code == 206 ||
            acceptRanges.equals("bytes", ignoreCase = true) ||
            totalFromContentRange != null

        val fileName = extractFileName(response.header("Content-Disposition"), finalUrl)

        return ProbeResult(
            finalUrl = finalUrl,
            fileName = fileName,
            mimeType = mimeType,
            totalBytes = totalBytes,
            supportsRanges = supportsRanges,
            eTag = eTag,
            lastModified = lastModified,
        )
    }

    private fun extractFileName(contentDisposition: String?, finalUrl: String): String {
        if (!contentDisposition.isNullOrBlank()) {
            val rfc5987 = Regex("filename\\*\\s*=\\s*UTF-8''([^;]+)", RegexOption.IGNORE_CASE)
                .find(contentDisposition)?.groupValues?.getOrNull(1)
            if (!rfc5987.isNullOrBlank()) {
                return runCatching { URLDecoder.decode(rfc5987.trim(), "UTF-8") }.getOrDefault(rfc5987.trim())
            }
            val standard = Regex("filename\\s*=\\s*\"?([^\";]+)\"?", RegexOption.IGNORE_CASE)
                .find(contentDisposition)?.groupValues?.getOrNull(1)
            if (!standard.isNullOrBlank()) {
                return standard.trim()
            }
        }
        val pathSegment = finalUrl.substringBefore('?').substringBefore('#').substringAfterLast('/', "")
        val decoded = runCatching { URLDecoder.decode(pathSegment, "UTF-8") }.getOrDefault(pathSegment)
        return decoded.takeIf { it.isNotBlank() } ?: "download_${System.currentTimeMillis()}"
    }

    private fun parseHttpCode(message: String?): Int? {
        if (message == null) return null
        return Regex("HTTP\\s+(\\d{3})").find(message)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }
}
