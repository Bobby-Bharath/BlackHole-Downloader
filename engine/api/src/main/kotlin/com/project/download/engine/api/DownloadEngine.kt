package com.project.download.engine.api

import com.project.download.core.model.DownloadSegment
import com.project.download.core.model.DownloadTask
import com.project.download.core.model.ProbeResult

sealed class EngineResult {
    data object Completed : EngineResult()
    data class Failed(
        val message: String,
        val canRefreshLink: Boolean = false,
        val isNetworkError: Boolean = false,
    ) : EngineResult()
}

interface EngineCallbacks {
    suspend fun onProbed(probe: ProbeResult)
    suspend fun onSegmentsInitialized(segments: List<DownloadSegment>)
    suspend fun onSegmentProgress(segment: DownloadSegment)
    suspend fun onProgress(
        downloadedBytes: Long,
        speedBytesPerSec: Long,
        etaSeconds: Long,
        activeThreads: Int,
    )
}

interface DownloadEngine {
    suspend fun probe(url: String, headers: Map<String, String> = emptyMap()): ProbeResult

    suspend fun download(
        task: DownloadTask,
        existingSegments: List<DownloadSegment>,
        callbacks: EngineCallbacks,
    ): EngineResult
}
