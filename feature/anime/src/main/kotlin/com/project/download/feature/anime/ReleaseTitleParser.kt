package com.project.download.feature.anime

data class ParsedRelease(
    val rawTitle: String,
    val cleanTitle: String,
    val releaseGroup: String,
    val episode: String?,
    val resolution: String?,
    val sourceType: String?,   // BluRay / WEB-DL / WEBRip
    val codec: String?,        // HEVC / AV1 / x264
    val bitDepth: String?,     // 10bit / 8bit
    val audioFormat: String?,  // FLAC / OPUS / AAC / DDP / DTS
    val audioTag: String?,     // Dual Audio / Multi Audio / Multi Sub / DUB / SUB
    val isBatch: Boolean,
) {
    val badges: List<String>
        get() = buildList {
            episode?.let { add(if (isBatch) "Batch $it" else "Ep $it") }
            if (episode == null && isBatch) add("Batch")
            resolution?.let { add(it) }
            sourceType?.let { add(it) }
            codec?.let { add(it) }
            bitDepth?.let { add(it) }
            audioFormat?.let { add(it) }
            audioTag?.let { add(it) }
        }
}

data class SourceReleaseItem(
    val id: String,
    val sourceName: String,
    val title: String,
    val downloadUrl: String, // .torrent HTTP URL or direct link
    val magnetUrl: String? = null, // magnet: URI built from infoHash if provided
    val sizeText: String?,
    val seeders: Int? = null,
    val publishedAt: String? = null,
    val parsed: ParsedRelease = ReleaseTitleParser.parse(title),
)

/**
 * Lightweight Anitopy-inspired release title parser.
 * Extracts [Group], Title, Episode/Batch, Quality, Compression/Codec, Bit Depth, and Sound Formats.
 */
object ReleaseTitleParser {

    private val groupRegex = Regex("^\\[([^\\]]{1,40})\\]")
    private val resolutionRegex = Regex("\\b(2160p|4K|1080p|720p|540p|480p)\\b", RegexOption.IGNORE_CASE)
    private val sourceTypeRegex = Regex("\\b(Blu[- ]?Ray|BDRip|BD|WEB[- ]?DL|WEBRip|HDTV)\\b", RegexOption.IGNORE_CASE)
    private val codecRegex = Regex("\\b(HEVC|x265|H\\.?265|AV1|x264|H\\.?264)\\b", RegexOption.IGNORE_CASE)
    private val bitDepthRegex = Regex("\\b(10[- ]?bit|8[- ]?bit|HDR10\\+?|HDR)\\b", RegexOption.IGNORE_CASE)
    private val audioFormatRegex = Regex("\\b(FLAC|OPUS|EAC3|E-AC-3|DDP(?:5\\.1|2\\.0)?|AC3|DD(?:5\\.1|2\\.0)?|AAC(?:2\\.0)?|DTS(?:-HD)?|TRUEHD)\\b", RegexOption.IGNORE_CASE)
    private val audioTagRegex = Regex("\\b(Dual[- ]?Audio|Multi[- ]?Audio|Multi[- ]?Sub|DUB|SUB)\\b", RegexOption.IGNORE_CASE)
    private val batchRegex = Regex("\\b(batch|complete|S\\d{1,2}(?:\\s*-\\s*S\\d{1,2})?|\\d{1,3}\\s*-\\s*\\d{1,3})\\b", RegexOption.IGNORE_CASE)
    private val episodeRangeRegex = Regex("\\b(\\d{1,3}\\s*-\\s*\\d{1,3})\\b")
    private val episodeRegex = Regex("(?:[-\\s]+(?:E|EP|Episode)?\\s*(\\d{1,3})(?:v\\d)?)(?=\\s*[\\[(]|\\s*\\.mkv|\\s*\\.mp4|$)", RegexOption.IGNORE_CASE)

    fun parse(raw: String): ParsedRelease {
        val trimmed = raw.trim()
        val group = groupRegex.find(trimmed)?.groupValues?.getOrNull(1)?.trim() ?: "Unknown"

        val resolution = resolutionRegex.find(trimmed)?.groupValues?.getOrNull(1)?.uppercase()
            ?.replace("4K", "2160p")

        val sourceType = sourceTypeRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let {
            when {
                it.contains("blu", true) || it.equals("bdrip", true) || it.equals("bd", true) -> "BluRay"
                it.contains("web-dl", true) || it.contains("web dl", true) -> "WEB-DL"
                it.contains("webrip", true) -> "WEBRip"
                else -> "HDTV"
            }
        }

        val codec = codecRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let {
            when {
                it.equals("x265", true) || it.contains("265") || it.equals("hevc", true) -> "HEVC"
                it.equals("av1", true) -> "AV1"
                else -> "x264"
            }
        }

        val bitDepth = bitDepthRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let {
            when {
                it.contains("10") && it.contains("hdr", true) -> "HDR10"
                it.contains("hdr", true) -> "HDR"
                it.contains("10") -> "10bit"
                else -> "8bit"
            }
        }

        val audioFormat = audioFormatRegex.find(trimmed)?.groupValues?.getOrNull(1)?.uppercase()
            ?.replace("E-AC-3", "EAC3")
            ?.replace("EAC3", "DDP")

        val audioTag = audioTagRegex.find(trimmed)?.groupValues?.getOrNull(1)
            ?.replace(Regex("[- ]+"), " ")
            ?.trim()

        val isBatch = batchRegex.containsMatchIn(trimmed)
        val epRange = episodeRangeRegex.find(trimmed)?.groupValues?.getOrNull(1)?.replace(" ", "")
        val singleEp = if (epRange == null) {
            episodeRegex.find(trimmed)?.groupValues?.getOrNull(1)
        } else {
            null
        }

        val cleanTitle = trimmed
            .replace(groupRegex, "")
            .replace(Regex("\\[[^\\]]*\\]"), "")
            .replace(Regex("\\([^\\)]*\\)"), "")
            .replace(Regex("\\.(mkv|mp4|avi|torrent)$", RegexOption.IGNORE_CASE), "")
            .replace('_', ' ')
            .replace(Regex("\\s{2,}"), " ")
            .trim(' ', '-', '.')

        return ParsedRelease(
            rawTitle = trimmed,
            cleanTitle = cleanTitle.ifBlank { trimmed },
            releaseGroup = group,
            episode = epRange ?: singleEp,
            resolution = resolution,
            sourceType = sourceType,
            codec = codec,
            bitDepth = bitDepth,
            audioFormat = audioFormat,
            audioTag = audioTag,
            isBatch = isBatch,
        )
    }

    /**
     * Groups releases by release group name so users can browse all options from each group together.
     */
    fun groupByReleaseGroup(items: List<SourceReleaseItem>): Map<String, List<SourceReleaseItem>> {
        return items
            .groupBy { it.parsed.releaseGroup }
            .toList()
            .sortedByDescending { (_, list) -> list.size }
            .toMap()
    }
}
