package com.project.download.feature.anime

import com.project.download.core.network.HttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class AniListMedia(
    val id: Int,
    val title: String,
    val coverUrl: String?,
    val totalEpisodes: Int?,
    val status: String?,
    val averageScore: Int?,
)

/**
 * Clean AniList GraphQL client.
 * - `searchAnime()` works with NO login required.
 * - `syncProgress()` updates watched episode count when user provides an AniList OAuth token.
 */
class AniListClient(
    private val client: OkHttpClient = HttpClientFactory.create(),
) {
    companion object {
        private const val ENDPOINT = "https://graphql.anilist.co"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun searchAnime(query: String): Result<List<AniListMedia>> = withContext(Dispatchers.IO) {
        runCatching {
            val gql = """
                query (${'$'}search: String) {
                  Page(page: 1, perPage: 15) {
                    media(search: ${'$'}search, type: ANIME, sort: POPULARITY_DESC) {
                      id
                      title { romaji english }
                      coverImage { medium }
                      episodes
                      status
                      averageScore
                    }
                  }
                }
            """.trimIndent()

            val body = buildJsonObject {
                put("query", gql)
                put("variables", buildJsonObject { put("search", query.trim()) })
            }.toString()

            val resp = executeGraphQl(body, accessToken = null)
            val mediaArray = resp["data"]?.jsonObject?.get("Page")?.jsonObject?.get("media")?.jsonArray
                ?: return@runCatching emptyList()

            mediaArray.mapNotNull { elem ->
                val obj = elem.jsonObject
                val id = obj["id"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val titleObj = obj["title"]?.jsonObject
                val english = titleObj?.get("english")?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
                val romaji = titleObj?.get("romaji")?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
                val cover = obj["coverImage"]?.jsonObject?.get("medium")?.jsonPrimitive?.content?.takeIf { it != "null" }
                val episodes = obj["episodes"]?.jsonPrimitive?.intOrNull
                val status = obj["status"]?.jsonPrimitive?.content?.takeIf { it != "null" }
                val score = obj["averageScore"]?.jsonPrimitive?.intOrNull
                AniListMedia(
                    id = id,
                    title = english ?: romaji ?: "Anime #$id",
                    coverUrl = cover,
                    totalEpisodes = episodes,
                    status = status,
                    averageScore = score,
                )
            }
        }
    }

    suspend fun syncProgress(
        accessToken: String,
        mediaId: Int,
        progress: Int,
        status: String = "CURRENT",
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val gql = """
                mutation (${'$'}mediaId: Int, ${'$'}progress: Int, ${'$'}status: MediaListStatus) {
                  SaveMediaListEntry(mediaId: ${'$'}mediaId, progress: ${'$'}progress, status: ${'$'}status) {
                    id
                    progress
                  }
                }
            """.trimIndent()

            val body = buildJsonObject {
                put("query", gql)
                put(
                    "variables",
                    buildJsonObject {
                        put("mediaId", mediaId)
                        put("progress", progress)
                        put("status", status)
                    },
                )
            }.toString()

            val resp = executeGraphQl(body, accessToken = accessToken.trim())
            resp["data"]?.jsonObject?.get("SaveMediaListEntry")?.jsonObject?.get("progress")?.jsonPrimitive?.intOrNull
                ?: progress
        }
    }

    private fun executeGraphQl(payload: String, accessToken: String?): JsonObject {
        val builder = Request.Builder()
            .url(ENDPOINT)
            .header("Accept", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA))
        if (!accessToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $accessToken")
        }
        client.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("AniList HTTP ${response.code}: $raw")
            }
            return json.parseToJsonElement(raw).jsonObject
        }
    }
}
