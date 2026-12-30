package com.project.download.engine.ytdlp

import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI

data class YtDlpFormatPreset(
    val id: String,
    val label: String,
    val formatSelector: String,
    val isAudioOnly: Boolean = false,
)

data class YtDlpVideoInfo(
    val title: String,
    val uploader: String?,
    val durationSec: Long,
    val presets: List<YtDlpFormatPreset>,
)

data class YtDlpProgressUpdate(
    val percent: Float,
    val etaSeconds: Long,
    val statusLine: String,
    val speedBytesPerSec: Long = 0L,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = -1L,
)

object YtDlpManager {

    val DEFAULT_PRESETS: List<YtDlpFormatPreset> = listOf(
        YtDlpFormatPreset("best_mp4", "Best Video (MP4)", "bv*+ba/b", false),
        YtDlpFormatPreset("1080p", "1080p HD", "bv*[height<=1080]+ba/b[height<=1080]", false),
        YtDlpFormatPreset("720p", "720p HD", "bv*[height<=720]+ba/b[height<=720]", false),
        YtDlpFormatPreset("480p", "480p", "bv*[height<=480]+ba/b[height<=480]", false),
        YtDlpFormatPreset("audio_m4a", "Audio Only (M4A)", "ba[ext=m4a]/ba", true),
        YtDlpFormatPreset("audio_mp3", "Audio Only (MP3)", "ba", true),
    )

    private val knownMediaHosts = listOf(
        "youtube.com", "youtu.be", "music.youtube.com",
        "twitter.com", "x.com", "instagram.com", "tiktok.com",
        "reddit.com", "v.redd.it", "twitch.tv", "vimeo.com",
        "dailymotion.com", "soundcloud.com", "bilibili.com", "facebook.com",
    )

    @Volatile
    private var initialized = false

    fun isYtDlpCandidate(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
        if (knownMediaHosts.any { host == it || host.endsWith(".$it") }) return true
        val clean = url.substringBefore('?').substringBefore('#').lowercase()
        return clean.endsWith(".m3u8") || clean.endsWith(".mpd")
    }

    suspend fun ensureInitialized(context: Context) = withContext(Dispatchers.IO) {
        if (initialized) return@withContext
        synchronized(this@YtDlpManager) {
            if (!initialized) {
                YoutubeDL.getInstance().init(context.applicationContext)
                FFmpeg.getInstance().init(context.applicationContext)
                initialized = true
            }
        }
    }

    fun installedVersion(context: Context): String? = runCatching {
        if (!initialized) return@runCatching null
        YoutubeDL.getInstance().version(context.applicationContext)
    }.getOrNull()

    suspend fun updateYtDlp(context: Context): String = withContext(Dispatchers.IO) {
        ensureInitialized(context)
        val status = YoutubeDL.getInstance().updateYoutubeDL(
            context.applicationContext,
            YoutubeDL.UpdateChannel.STABLE,
        )
        when (status) {
            YoutubeDL.UpdateStatus.DONE -> "yt-dlp updated to latest stable version"
            YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "yt-dlp is already up to date"
            else -> "yt-dlp update status: $status"
        }
    }

    suspend fun fetchInfo(
        context: Context,
        url: String,
        cookieFile: File? = null,
    ): Result<YtDlpVideoInfo> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized(context)
            val request = YoutubeDLRequest(url).apply {
                addOption("--no-playlist")
                if (cookieFile != null && cookieFile.exists()) {
                    addOption("--cookies", cookieFile.absolutePath)
                }
            }
            val info = YoutubeDL.getInstance().getInfo(request)
            YtDlpVideoInfo(
                title = info.title ?: "video_${System.currentTimeMillis()}",
                uploader = info.uploader,
                durationSec = info.duration.toLong(),
                presets = DEFAULT_PRESETS,
            )
        }
    }

    suspend fun download(
        context: Context,
        processId: String,
        url: String,
        outputDir: String,
        formatSelector: String,
        extractMp3: Boolean,
        customFileName: String? = null,
        cookieFile: File? = null,
        headers: Map<String, String> = emptyMap(),
        onProgress: (YtDlpProgressUpdate) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized(context)
            File(outputDir).mkdirs()
            val template = if (!customFileName.isNullOrBlank()) {
                val base = customFileName.substringBeforeLast('.')
                "$outputDir/$base.%(ext)s"
            } else {
                "$outputDir/%(title).120s.%(ext)s"
            }

            val request = YoutubeDLRequest(url).apply {
                addOption("-o", template)
                addOption("-f", formatSelector)
                addOption("--no-mtime")
                addOption("--newline")
                if (extractMp3) {
                    addOption("-x")
                    addOption("--audio-format", "mp3")
                } else {
                    addOption("--merge-output-format", "mp4")
                }
                if (cookieFile != null && cookieFile.exists()) {
                    addOption("--cookies", cookieFile.absolutePath)
                }
                headers.forEach { (k, v) ->
                    if (k.isNotBlank() && v.isNotBlank()) {
                        addOption("--add-header", "$k: $v")
                    }
                }
            }

            YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                val safePct = progress.coerceIn(0f, 100f)
                val parsedSpeed = parseBytesPerSec(line)
                val parsedTotal = parseTotalBytes(line)
                val parsedDone = if (parsedTotal > 0L) ((safePct / 100f) * parsedTotal).toLong() else -1L
                onProgress(
                    YtDlpProgressUpdate(
                        percent = safePct,
                        etaSeconds = etaInSeconds,
                        statusLine = line,
                        speedBytesPerSec = parsedSpeed,
                        totalBytes = parsedTotal,
                        downloadedBytes = parsedDone,
                    ),
                )
            }
            Unit
        }
    }

    private fun parseBytesPerSec(line: String): Long {
        val m = Regex("at\\s+([0-9.]+)\\s*([KMG]?i?B)/s", RegexOption.IGNORE_CASE).find(line) ?: return 0L
        val num = m.groupValues[1].toDoubleOrNull() ?: return 0L
        return toBytes(num, m.groupValues[2])
    }

    private fun parseTotalBytes(line: String): Long {
        val m = Regex("of\\s+~?\\s*([0-9.]+)\\s*([KMG]?i?B)", RegexOption.IGNORE_CASE).find(line) ?: return -1L
        val num = m.groupValues[1].toDoubleOrNull() ?: return -1L
        return toBytes(num, m.groupValues[2])
    }

    private fun toBytes(value: Double, unit: String): Long = when (unit.uppercase()) {
        "B" -> value.toLong()
        "KB", "KIB" -> (value * 1024.0).toLong()
        "MB", "MIB" -> (value * 1024.0 * 1024.0).toLong()
        "GB", "GIB" -> (value * 1024.0 * 1024.0 * 1024.0).toLong()
        else -> value.toLong()
    }

    fun cancel(processId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
    }
}
