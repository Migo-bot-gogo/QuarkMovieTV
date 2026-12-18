package com.quarkmovietv.app.data.network

import com.quarkmovietv.app.data.model.DoubanItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

object DoubanApi {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchSubjects(
        type: String,
        tag: String,
        limit: Int = 18
    ): List<DoubanItem> = withContext(Dispatchers.IO) {
        val url = "https://movie.douban.com/j/search_subjects".toHttpUrl().newBuilder()
            .addQueryParameter("type", type)
            .addQueryParameter("tag", tag)
            .addQueryParameter("sort", "recommend")
            .addQueryParameter("page_limit", limit.toString())
            .addQueryParameter("page_start", "0")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", HttpClients.DESKTOP_UA)
            .header("Referer", "https://movie.douban.com/")
            .build()

        runCatching {
            HttpClients.defaultClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val subjects = root["subjects"]?.jsonArray ?: return@use emptyList()
                subjects.mapNotNull { elem ->
                    val obj = elem.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val title = obj["title"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val rate = obj["rate"]?.jsonPrimitive?.content ?: ""
                    val cover = obj["cover"]?.jsonPrimitive?.content ?: ""
                    val isNew = obj["is_new"]?.jsonPrimitive?.booleanOrNull ?: false
                    val episodes = obj["episodes_info"]?.jsonPrimitive?.content ?: ""
                    DoubanItem(
                        id = id,
                        title = title,
                        rate = rate,
                        cover = cover,
                        isNew = isNew,
                        episodesInfo = episodes
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
