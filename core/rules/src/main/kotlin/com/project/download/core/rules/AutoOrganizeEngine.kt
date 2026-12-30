package com.project.download.core.rules

import com.project.download.core.model.DownloadCategory
import com.project.download.core.model.OrganizationRule
import java.io.File
import java.net.URI

data class ResolvedDestination(
    val category: DownloadCategory,
    val directory: String,
    val fileName: String,
    val matchedRuleName: String? = null,
)

object AutoOrganizeEngine {

    private val extensionCategories: Map<String, DownloadCategory> = mapOf(
        // Video
        "mp4" to DownloadCategory.VIDEO,
        "mkv" to DownloadCategory.VIDEO,
        "webm" to DownloadCategory.VIDEO,
        "avi" to DownloadCategory.VIDEO,
        "mov" to DownloadCategory.VIDEO,
        "flv" to DownloadCategory.VIDEO,
        "wmv" to DownloadCategory.VIDEO,
        "m4v" to DownloadCategory.VIDEO,
        // Audio
        "mp3" to DownloadCategory.AUDIO,
        "flac" to DownloadCategory.AUDIO,
        "m4a" to DownloadCategory.AUDIO,
        "aac" to DownloadCategory.AUDIO,
        "ogg" to DownloadCategory.AUDIO,
        "opus" to DownloadCategory.AUDIO,
        "wav" to DownloadCategory.AUDIO,
        // APK / Installers
        "apk" to DownloadCategory.APK,
        "apks" to DownloadCategory.APK,
        "xapk" to DownloadCategory.APK,
        "apkm" to DownloadCategory.APK,
        // Archives
        "zip" to DownloadCategory.ARCHIVE,
        "rar" to DownloadCategory.ARCHIVE,
        "7z" to DownloadCategory.ARCHIVE,
        "tar" to DownloadCategory.ARCHIVE,
        "gz" to DownloadCategory.ARCHIVE,
        "bz2" to DownloadCategory.ARCHIVE,
        "xz" to DownloadCategory.ARCHIVE,
        "iso" to DownloadCategory.ARCHIVE,
        // Documents
        "pdf" to DownloadCategory.DOCUMENT,
        "doc" to DownloadCategory.DOCUMENT,
        "docx" to DownloadCategory.DOCUMENT,
        "xls" to DownloadCategory.DOCUMENT,
        "xlsx" to DownloadCategory.DOCUMENT,
        "ppt" to DownloadCategory.DOCUMENT,
        "pptx" to DownloadCategory.DOCUMENT,
        "txt" to DownloadCategory.DOCUMENT,
        "epub" to DownloadCategory.DOCUMENT,
        "csv" to DownloadCategory.DOCUMENT,
        "md" to DownloadCategory.DOCUMENT,
        // Images
        "jpg" to DownloadCategory.IMAGE,
        "jpeg" to DownloadCategory.IMAGE,
        "png" to DownloadCategory.IMAGE,
        "webp" to DownloadCategory.IMAGE,
        "gif" to DownloadCategory.IMAGE,
        "bmp" to DownloadCategory.IMAGE,
        "svg" to DownloadCategory.IMAGE,
        "heic" to DownloadCategory.IMAGE,
        // Subtitles
        "srt" to DownloadCategory.SUBTITLE,
        "ass" to DownloadCategory.SUBTITLE,
        "ssa" to DownloadCategory.SUBTITLE,
        "vtt" to DownloadCategory.SUBTITLE,
        // Torrents
        "torrent" to DownloadCategory.TORRENT,
    )

    fun categorize(fileName: String, mimeType: String? = null): DownloadCategory {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        extensionCategories[ext]?.let { return it }

        val mime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        return when {
            mime.startsWith("video/") -> DownloadCategory.VIDEO
            mime.startsWith("audio/") -> DownloadCategory.AUDIO
            mime.startsWith("image/") -> DownloadCategory.IMAGE
            mime == "application/vnd.android.package-archive" -> DownloadCategory.APK
            mime == "application/x-bittorrent" -> DownloadCategory.TORRENT
            mime == "application/pdf" || mime.startsWith("text/") -> DownloadCategory.DOCUMENT
            mime in setOf("application/zip", "application/x-7z-compressed", "application/x-rar-compressed", "application/x-tar", "application/gzip") -> DownloadCategory.ARCHIVE
            else -> DownloadCategory.OTHER
        }
    }

    fun resolve(
        baseDownloadDir: String,
        url: String,
        rawFileName: String,
        mimeType: String?,
        explicitCategory: DownloadCategory?,
        explicitDir: String?,
        rules: List<OrganizationRule>,
    ): ResolvedDestination {
        val safeName = sanitizeFileName(rawFileName)
        val ext = safeName.substringAfterLast('.', "").lowercase()
        val host = runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("")

        val matchedRule = rules
            .filter { it.enabled }
            .sortedBy { it.priority }
            .firstOrNull { rule -> matchesRule(rule, ext, host, safeName) }

        val category = explicitCategory
            ?: matchedRule?.targetCategory
            ?: categorize(safeName, mimeType)

        val finalDir = when {
            !explicitDir.isNullOrBlank() -> explicitDir
            !matchedRule?.customSubfolder.isNullOrBlank() ->
                File(File(baseDownloadDir, category.folderName), matchedRule!!.customSubfolder!!.trim('/', '\\')).path
            else -> File(baseDownloadDir, category.folderName).path
        }

        val finalName = if (!matchedRule?.renameTemplate.isNullOrBlank()) {
            applyRenameTemplate(matchedRule!!.renameTemplate!!, safeName, category, host)
        } else {
            safeName
        }

        return ResolvedDestination(
            category = category,
            directory = finalDir,
            fileName = sanitizeFileName(finalName),
            matchedRuleName = matchedRule?.name,
        )
    }

    private fun matchesRule(
        rule: OrganizationRule,
        ext: String,
        host: String,
        fileName: String,
    ): Boolean {
        val hasAnyCondition = rule.extensions.isNotEmpty() ||
            !rule.domainContains.isNullOrBlank() ||
            !rule.filenameRegex.isNullOrBlank()
        if (!hasAnyCondition) return false

        val extOk = rule.extensions.isEmpty() || ext in rule.extensions.map { it.trimStart('.').lowercase() }
        val domainOk = rule.domainContains.isNullOrBlank() || host.contains(rule.domainContains!!.lowercase())
        val regexOk = rule.filenameRegex.isNullOrBlank() || runCatching {
            Regex(rule.filenameRegex!!, RegexOption.IGNORE_CASE).containsMatchIn(fileName)
        }.getOrDefault(false)

        return extOk && domainOk && regexOk
    }

    private fun applyRenameTemplate(
        template: String,
        fileName: String,
        category: DownloadCategory,
        host: String,
    ): String {
        val base = fileName.substringBeforeLast('.', fileName)
        val ext = fileName.substringAfterLast('.', "")
        val group = Regex("^\\[([^\\]]{1,40})\\]").find(base)?.groupValues?.getOrNull(1).orEmpty()
        val res = Regex("\\b(2160p|4K|1080p|720p|540p|480p)\\b", RegexOption.IGNORE_CASE).find(base)?.groupValues?.getOrNull(1).orEmpty()
        val codec = Regex("\\b(HEVC|x265|H\\.?265|AV1|x264|H\\.?264)\\b", RegexOption.IGNORE_CASE).find(base)?.groupValues?.getOrNull(1).orEmpty()
        val ep = Regex("(?:[-\\s]+(?:E|EP|Episode)?\\s*(\\d{1,3})(?:v\\d)?)(?=\\s*[\\[(]|$)", RegexOption.IGNORE_CASE).find(base)?.groupValues?.getOrNull(1).orEmpty()
        val clean = base
            .replace(Regex("\\[[^\\]]*\\]"), "")
            .replace(Regex("\\([^\\)]*\\)"), "")
            .replace('_', ' ')
            .replace(Regex("\\s{2,}"), " ")
            .trim(' ', '-', '.')
            .ifBlank { base }

        val rendered = template
            .replace("{name}", base)
            .replace("{clean}", clean)
            .replace("{ext}", ext)
            .replace("{category}", category.folderName)
            .replace("{domain}", host)
            .replace("{group}", group)
            .replace("{ep}", ep)
            .replace("{res}", res)
            .replace("{codec}", codec)
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (ext.isNotEmpty() && !rendered.endsWith(".$ext", ignoreCase = true) && !template.contains("{ext}")) {
            "$rendered.$ext"
        } else {
            rendered
        }
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .trim('.')
        return if (cleaned.isEmpty()) "download_${System.currentTimeMillis()}" else cleaned.take(180)
    }

    fun ensureUniqueFileName(directory: String, desiredName: String): String {
        val dir = File(directory)
        if (!dir.exists()) return desiredName
        val candidate = File(dir, desiredName)
        if (!candidate.exists()) return desiredName

        val base = desiredName.substringBeforeLast('.', desiredName)
        val ext = desiredName.substringAfterLast('.', "")
        var index = 1
        while (index < 10_000) {
            val numbered = if (ext.isNotEmpty()) "$base ($index).$ext" else "$base ($index)"
            if (!File(dir, numbered).exists()) return numbered
            index++
        }
        return "${System.currentTimeMillis()}_$desiredName"
    }
}
