package com.quarkmovietv.app.data.network

import com.quarkmovietv.app.data.model.CustomSearchSource
import com.quarkmovietv.app.data.model.LinkStatus
import com.quarkmovietv.app.data.model.QuarkSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.net.URLEncoder

object SearchEngine {
    private val json = Json { ignoreUnknownKeys = true }
    private val quarkLinkRegex = Regex("https?://pan\\.quark\\.cn/s/([a-zA-Z0-9]{8,20})")
    private val bareQuarkRegex = Regex("pan\\.quark\\.cn/s/([a-zA-Z0-9]{8,20})")

    suspend fun searchAll(
        keyword: String,
        customSources: List<CustomSearchSource>
    ): List<QuarkSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        // Direct Quark URL pasted into search box
        QuarkApi.extractPwdId(trimmed)?.let { pwdId ->
            val passcode = QuarkApi.extractPasscode(trimmed)
            return@withContext listOf(
                QuarkSearchResult(
                    pwdId = pwdId,
                    shareUrl = "https://pan.quark.cn/s/$pwdId",
                    title = "直达夸克分享 ($pwdId)",
                    sourceName = "链接直达",
                    passcode = passcode,
                    tags = listOf("直达链接")
                )
            )
        }

        coroutineScope {
            val jobs = mutableListOf(
                async { searchWebEngineBaidu(trimmed) },
                async { searchWebEngine360(trimmed) },
                async { searchWebSite("夸克4K", "https://quark4k.com/?s=${encode(trimmed)}") },
                async { searchWebSite("盘搜VIP", "https://www.pansou.vip/s/${encode(trimmed)}") },
                async { searchWebSite("KK盘搜", "https://kkpans.com/search?k=${encode(trimmed)}") }
            )

            customSources.filter { it.enabled }.forEach { src ->
                jobs += async { searchPanSouApi(src, trimmed) }
            }

            val combined = jobs.awaitAll().flatten()
            val deduped = linkedMapOf<String, QuarkSearchResult>()
            for (item in combined) {
                val existing = deduped[item.pwdId]
                if (existing == null || item.title.length > existing.title.length) {
                    deduped[item.pwdId] = item.copy(
                        tags = extractQualityTags(item.title)
                    )
                }
            }
            deduped.values.toList()
        }
    }

    suspend fun verifyResult(
        item: QuarkSearchResult,
        cookie: String = ""
    ): QuarkSearchResult = withContext(Dispatchers.IO) {
        val tokenRes = QuarkApi.getShareToken(item.pwdId, item.passcode, cookie)
        if (tokenRes.status != LinkStatus.VALID || tokenRes.stoken.isBlank()) {
            return@withContext item.copy(status = tokenRes.status)
        }
        val files = QuarkApi.getShareFiles(item.pwdId, tokenRes.stoken, "0", cookie).getOrDefault(emptyList())
        val totalSize = files.sumOf { it.size }
        val videoCount = files.count { it.isVideoOrSubtitle }
        val bestTitle = tokenRes.title.takeIf { it.isNotBlank() } ?: item.title
        item.copy(
            status = LinkStatus.VALID,
            stoken = tokenRes.stoken,
            verifiedTitle = bestTitle,
            fileCount = files.size,
            videoCount = videoCount,
            totalSizeBytes = totalSize,
            tags = extractQualityTags("$bestTitle ${files.joinToString(" ") { it.fileName }}")
        )
    }

    private fun searchPanSouApi(source: CustomSearchSource, keyword: String): List<QuarkSearchResult> {
        return runCatching {
            val baseUrl = source.apiUrl.toHttpUrlOrNull() ?: return emptyList()
            val url = baseUrl.newBuilder()
                .addQueryParameter("kw", keyword)
                .addQueryParameter("cloud_types", "quark")
                .build()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", HttpClients.DESKTOP_UA)
                .build()

            HttpClients.defaultClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val data = root["data"]?.jsonObject ?: root
                val list = mutableListOf<QuarkSearchResult>()

                // Format A: data.merged_by_type.quark
                val mergedQuark = data["merged_by_type"]?.jsonObject?.get("quark")?.jsonArray
                mergedQuark?.forEach { elem ->
                    val obj = elem.jsonObject
                    val shareUrl = obj["url"]?.jsonPrimitive?.content.orEmpty()
                    val pwdId = QuarkApi.extractPwdId(shareUrl) ?: return@forEach
                    val title = obj["note"]?.jsonPrimitive?.content
                        ?: obj["title"]?.jsonPrimitive?.content
                        ?: keyword
                    val pass = obj["password"]?.jsonPrimitive?.content.orEmpty()
                    list += QuarkSearchResult(
                        pwdId = pwdId,
                        shareUrl = "https://pan.quark.cn/s/$pwdId",
                        title = title,
                        sourceName = source.name,
                        passcode = pass,
                        tags = extractQualityTags(title)
                    )
                }

                // Format B: data.results / list
                val genericList = data["results"]?.jsonArray ?: data["list"]?.jsonArray
                genericList?.forEach { elem ->
                    val obj = elem.jsonObject
                    val rawUrl = obj["url"]?.jsonPrimitive?.content
                        ?: obj["link"]?.jsonPrimitive?.content.orEmpty()
                    val pwdId = QuarkApi.extractPwdId(rawUrl) ?: return@forEach
                    val title = obj["title"]?.jsonPrimitive?.content
                        ?: obj["name"]?.jsonPrimitive?.content
                        ?: obj["note"]?.jsonPrimitive?.content
                        ?: keyword
                    val pass = obj["password"]?.jsonPrimitive?.content
                        ?: obj["code"]?.jsonPrimitive?.content.orEmpty()
                    list += QuarkSearchResult(
                        pwdId = pwdId,
                        shareUrl = "https://pan.quark.cn/s/$pwdId",
                        title = title,
                        sourceName = source.name,
                        passcode = pass,
                        tags = extractQualityTags(title)
                    )
                }
                list
            }
        }.getOrDefault(emptyList())
    }

    private fun searchWebSite(sourceName: String, url: String): List<QuarkSearchResult> {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", HttpClients.DESKTOP_UA)
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .build()
            HttpClients.defaultClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val html = unescapeHtml(resp.body?.string().orEmpty())
                extractResultsFromHtml(html, sourceName)
            }
        }.getOrDefault(emptyList())
    }

    private fun searchWebEngineBaidu(keyword: String): List<QuarkSearchResult> {
        val url = "https://m.baidu.com/s?word=${encode("$keyword pan.quark.cn/s/")}"
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", HttpClients.MOBILE_UA)
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .build()
            HttpClients.defaultClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val html = unescapeHtml(resp.body?.string().orEmpty())
                extractResultsFromHtml(html, "聚合检索A")
            }
        }.getOrDefault(emptyList())
    }

    private fun searchWebEngine360(keyword: String): List<QuarkSearchResult> {
        val url = "https://m.so.com/s?q=${encode("$keyword 夸克网盘 pan.quark.cn/s/")}"
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", HttpClients.MOBILE_UA)
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .build()
            HttpClients.defaultClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val html = unescapeHtml(resp.body?.string().orEmpty())
                extractResultsFromHtml(html, "聚合检索B")
            }
        }.getOrDefault(emptyList())
    }

    private fun extractResultsFromHtml(html: String, sourceName: String): List<QuarkSearchResult> {
        val results = mutableListOf<QuarkSearchResult>()
        val seen = hashSetOf<String>()

        val matches = quarkLinkRegex.findAll(html) + bareQuarkRegex.findAll(html)
        for (match in matches) {
            val pwdId = match.groupValues[1]
            if (!seen.add(pwdId)) continue
            val start = (match.range.first - 180).coerceAtLeast(0)
            val end = (match.range.last + 120).coerceAtMost(html.length)
            val context = html.substring(start, end)
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            val passcode = QuarkApi.extractPasscode(context)
            val title = context.take(48).ifBlank { "夸克网盘资源 ($pwdId)" }
            results += QuarkSearchResult(
                pwdId = pwdId,
                shareUrl = "https://pan.quark.cn/s/$pwdId",
                title = title,
                sourceName = sourceName,
                passcode = passcode,
                tags = extractQualityTags(context)
            )
            if (results.size >= 15) break
        }
        return results
    }

    fun extractQualityTags(text: String): List<String> {
        val tags = mutableListOf<String>()
        val upper = text.uppercase()
        if (upper.contains("4K") || upper.contains("2160P") || text.contains("超清")) tags += "4K"
        if (upper.contains("HDR") || text.contains("高动态")) tags += "HDR"
        if (upper.contains("DV") || text.contains("杜比")) tags += "杜比"
        if (upper.contains("REMUX") || upper.contains("BLURAY") || text.contains("蓝光") || text.contains("原盘")) tags += "蓝光原盘"
        if (upper.contains("60FPS") || text.contains("60帧") || text.contains("高帧")) tags += "60帧"
        if (upper.contains("1080P") && "4K" !in tags) tags += "1080P"
        if (text.contains("全集") || text.contains("更至")) tags += "全集/连载"
        if (text.contains("国粤") || text.contains("双语") || text.contains("中字")) tags += "中字/双语"
        return tags.take(4)
    }

    private fun unescapeHtml(raw: String): String {
        return raw
            .replace("\\/", "/")
            .replace("&#x2F;", "/")
            .replace("&#47;", "/")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
    }

    private fun encode(s: String): String = URLEncoder.encode(s, "UTF-8")
}
