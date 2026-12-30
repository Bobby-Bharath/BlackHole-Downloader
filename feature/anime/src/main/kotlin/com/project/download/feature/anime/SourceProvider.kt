package com.project.download.feature.anime

import com.project.download.core.network.HttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder

/**
 * Pluggable source provider contract.
 * Core app never hardcodes site scrapers — users configure RSS/Atom feed sources or modules.
 */
interface MediaSourceProvider {
    val name: String
    suspend fun search(query: String, maxPages: Int = 3): Result<List<SourceReleaseItem>>
}

/**
 * Generic RSS / Atom XML feed provider supporting any user-configured URL template.
 * Fetches multiple pages automatically (when pagination param `p=` is supported) and deduplicates results.
 */
class RssSourceProvider(
    override val name: String,
    private val feedUrlTemplate: String,
    private val client: OkHttpClient = HttpClientFactory.create(),
) : MediaSourceProvider {

    override suspend fun search(query: String, maxPages: Int): Result<List<SourceReleaseItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encoded = URLEncoder.encode(query.trim(), "UTF-8")
                val baseUrl = if (feedUrlTemplate.contains("{query}")) {
                    feedUrlTemplate.replace("{query}", encoded)
                } else {
                    feedUrlTemplate
                }

                val collected = mutableListOf<SourceReleaseItem>()
                val seenKeys = mutableSetOf<String>()

                for (page in 1..maxPages.coerceIn(1, 5)) {
                    val pageUrl = if (page == 1) {
                        baseUrl
                    } else {
                        appendPageParam(baseUrl, page) ?: break
                    }

                    val request = Request.Builder()
                        .url(pageUrl)
                        .header("User-Agent", HttpClientFactory.DEFAULT_USER_AGENT)
                        .get()
                        .build()

                    val pageItems = client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            if (page == 1) error("Source '$name' returned HTTP ${response.code}")
                            emptyList()
                        } else {
                            parseRssItems(response.body?.string().orEmpty(), name)
                        }
                    }

                    if (pageItems.isEmpty()) break
                    var addedNew = 0
                    pageItems.forEach { item ->
                        val dedupeKey = item.magnetUrl ?: item.downloadUrl
                        if (seenKeys.add(dedupeKey)) {
                            collected.add(item)
                            addedNew++
                        }
                    }
                    // If server ignored p= and returned identical items, stop paging immediately
                    if (addedNew == 0) break
                }

                collected
            }
        }

    private fun appendPageParam(baseUrl: String, page: Int): String? {
        val parsed = baseUrl.toHttpUrlOrNull() ?: return null
        return parsed.newBuilder()
            .setQueryParameter("p", page.toString())
            .build()
            .toString()
    }

    internal fun parseRssItems(xml: String, sourceName: String): List<SourceReleaseItem> {
        val itemRegex = Regex("<item[^>]*>(.*?)</item>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val results = mutableListOf<SourceReleaseItem>()

        itemRegex.findAll(xml).forEachIndexed { idx, match ->
            val block = match.groupValues[1]
            val title = extractTag(block, "title")?.let(::decodeXml) ?: return@forEachIndexed
            val infoHash = extractTag(block, "nyaa:infoHash")
                ?: extractTag(block, "infoHash")
            val magnetFromHash = infoHash?.takeIf { it.isNotBlank() }?.let { hash ->
                buildMagnetUri(hash.trim(), title)
            }
            val rawLink = extractTag(block, "link")?.let(::decodeXml)
                ?: extractAttr(block, "enclosure", "url")?.let(::decodeXml)
                ?: extractTag(block, "guid")?.let(::decodeXml)
                    ?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) || it.startsWith("magnet:", true) }

            val downloadUrl = rawLink ?: magnetFromHash ?: return@forEachIndexed
            val magnetUrl = when {
                downloadUrl.startsWith("magnet:", true) -> downloadUrl
                magnetFromHash != null -> magnetFromHash
                else -> null
            }

            val size = extractTag(block, "nyaa:size")
                ?: extractTag(block, "size")
            val seeders = extractTag(block, "nyaa:seeders")?.toIntOrNull()
                ?: extractTag(block, "seeders")?.toIntOrNull()
            val pubDate = extractTag(block, "pubDate")

            results.add(
                SourceReleaseItem(
                    id = "${sourceName}_${idx}_${infoHash ?: title.hashCode()}",
                    sourceName = sourceName,
                    title = title,
                    downloadUrl = downloadUrl,
                    magnetUrl = magnetUrl,
                    sizeText = size,
                    seeders = seeders,
                    publishedAt = pubDate,
                ),
            )
        }
        return results
    }

    private fun buildMagnetUri(infoHash: String, title: String): String {
        val dn = URLEncoder.encode(title, "UTF-8")
        return "magnet:?xt=urn:btih:$infoHash&dn=$dn"
    }

    private fun extractTag(block: String, tag: String): String? {
        val escaped = Regex.escape(tag)
        val match = Regex("<$escaped[^>]*>(.*?)</$escaped>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(block)?.groupValues?.getOrNull(1)?.trim() ?: return null
        return match
            .removePrefix("<![CDATA[")
            .removeSuffix("]]>")
            .trim()
            .takeIf { it.isNotEmpty() }
    }

    private fun extractAttr(block: String, tag: String, attr: String): String? {
        val match = Regex("<$tag[^>]*\\s$attr=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
            .find(block)?.groupValues?.getOrNull(1)?.trim()
        return match?.takeIf { it.isNotEmpty() }
    }

    private fun decodeXml(text: String): String = text
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
}
