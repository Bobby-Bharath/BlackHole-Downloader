package com.project.download.engine.http

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URI

object GoogleDriveHelper {

    fun isGoogleDriveUrl(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
        return host == "drive.google.com" || host == "drive.usercontent.google.com"
    }

    fun extractFileId(url: String): String? {
        val filePathMatch = Regex("/file/d/([a-zA-Z0-9_-]+)").find(url)
        if (filePathMatch != null) return filePathMatch.groupValues[1]
        val parsed = url.toHttpUrlOrNull() ?: return null
        return parsed.queryParameter("id")?.takeIf { it.isNotBlank() }
    }

    /**
     * Converts Drive share/view links into direct download URLs with confirm=t.
     * IMPORTANT: If the URL is already a `drive.usercontent.google.com/download` link with
     * signed parameters (`uuid`, `at`, `authuser`), preserve ALL query parameters untouched!
     */
    fun normalizeDirectUrl(url: String): String {
        if (!isGoogleDriveUrl(url)) return url
        val parsed = url.toHttpUrlOrNull() ?: return url
        val host = parsed.host.lowercase()

        if (host == "drive.usercontent.google.com" && parsed.encodedPath.contains("/download")) {
            // Keep existing signed tokens (`at`, `uuid`, `authuser`, `id`, etc.)
            return if (parsed.queryParameter("confirm") == null) {
                parsed.newBuilder().setQueryParameter("confirm", "t").build().toString()
            } else {
                url
            }
        }

        val id = extractFileId(url) ?: return url
        val authUser = parsed.queryParameter("authuser")
        val builder = "https://drive.usercontent.google.com/download".toHttpUrlOrNull()!!.newBuilder()
            .addQueryParameter("id", id)
            .addQueryParameter("export", "download")
            .addQueryParameter("confirm", "t")
        if (!authUser.isNullOrBlank()) {
            builder.addQueryParameter("authuser", authUser)
        }
        parsed.queryParameter("uuid")?.takeIf { it.isNotBlank() }?.let {
            builder.addQueryParameter("uuid", it)
        }
        parsed.queryParameter("at")?.takeIf { it.isNotBlank() }?.let {
            builder.addQueryParameter("at", it)
        }
        return builder.build().toString()
    }

    /**
     * Extracts the confirmed download URL from Google Drive's large-file virus-scan HTML page.
     * Handles both `name="..." value="..."` and `value="..." name="..."` attribute orderings.
     */
    fun extractConfirmedUrlFromHtml(html: String): String? {
        val formAction = Regex("<form[^>]*id=\"download-form\"[^>]*action=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)
            ?: Regex("<form[^>]*action=\"(https://drive\\.usercontent\\.google\\.com/download[^\"]*)\"", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)

        if (formAction != null) {
            val builder = formAction.replace("&amp;", "&").toHttpUrlOrNull()?.newBuilder()
            if (builder != null) {
                val inputTagRegex = Regex("<input[^>]+>", RegexOption.IGNORE_CASE)
                val nameRegex = Regex("name=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                val valueRegex = Regex("value=\"([^\"]*)\"", RegexOption.IGNORE_CASE)

                inputTagRegex.findAll(html).forEach { tagMatch ->
                    val tag = tagMatch.value
                    val name = nameRegex.find(tag)?.groupValues?.getOrNull(1) ?: return@forEach
                    val value = valueRegex.find(tag)?.groupValues?.getOrNull(1) ?: return@forEach
                    if (name in setOf("id", "export", "authuser", "confirm", "uuid", "at")) {
                        builder.setQueryParameter(name, value)
                    }
                }
                return builder.build().toString()
            }
        }

        // Legacy confirm link fallback
        val legacyLink = Regex("href=\"(/uc\\?export=download[^\"]+)\"", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)
        if (legacyLink != null) {
            return "https://drive.google.com${legacyLink.replace("&amp;", "&")}"
        }
        return null
    }
}
