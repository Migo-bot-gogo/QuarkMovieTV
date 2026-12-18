package com.quarkmovietv.app.data.network

import com.quarkmovietv.app.data.model.LinkStatus
import com.quarkmovietv.app.data.model.QuarkDriveFolder
import com.quarkmovietv.app.data.model.QuarkShareFile
import com.quarkmovietv.app.data.model.QuarkUserInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.serialization.json.contentOrNull

object QuarkApi {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val VIDEO_AND_SUB_EXTS = setOf(
        "mp4", "mkv", "avi", "mov", "wmv", "flv", "ts", "m2ts", "rmvb", "webm", "iso", "mpg", "mpeg", "m4v",
        "srt", "ass", "ssa", "vtt", "sub", "idx"
    )

    private val AD_KEYWORDS = listOf(
        "公众号", "二维码", "防走丢", "更多资源", "免责声明", "加群", "微信", "推广", "必看", "说明.txt", "网址", "福利"
    )

    data class QrLoginSession(
        val token: String,
        val qrContent: String
    )

    sealed class QrPollResult {
        data object Waiting : QrPollResult()
        data object Expired : QrPollResult()
        data class Success(val serviceTicket: String) : QrPollResult()
        data class Error(val message: String) : QrPollResult()
    }

    data class ShareTokenResult(
        val status: LinkStatus,
        val stoken: String = "",
        val title: String = "",
        val message: String = ""
    )

    data class TransferResult(
        val success: Boolean,
        val message: String,
        val taskId: String = ""
    )

    fun extractPwdId(input: String): String? {
        val regex = Regex("pan\\.quark\\.cn/s/([a-zA-Z0-9]{8,20})")
        return regex.find(input)?.groupValues?.getOrNull(1)
    }

    fun extractPasscode(input: String): String {
        val regex = Regex("(?:提取码|密码|pwd|code)[：:\\s]*([a-zA-Z0-9]{4})", RegexOption.IGNORE_CASE)
        return regex.find(input)?.groupValues?.getOrNull(1) ?: ""
    }

    suspend fun createQrLoginSession(): Result<QrLoginSession> = withContext(Dispatchers.IO) {
        runCatching {
            val url = QuarkQr.requestUrl()
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", HttpClients.DESKTOP_UA)
                .header("Referer", "https://pan.quark.cn/")
                .build()

            HttpClients.defaultClient.newCall(request).execute().use { resp ->
                check(resp.isSuccessful) { "二维码请求失败（HTTP ${resp.code}）" }
                parseQrSession(resp.body?.string().orEmpty())
            }
        }
    }

    internal fun parseQrSession(body: String): QrLoginSession {
        val root = json.parseToJsonElement(body).jsonObject
        val status = root["status"]?.jsonPrimitive?.intOrNull
        check(status == 2000000) { "请求二维码失败（${status ?: "响应异常"}）" }
        val token = root["data"]?.jsonObject?.get("members")?.jsonObject
            ?.get("token")?.jsonPrimitive?.takeIf { it.isString }?.contentOrNull
        check(!token.isNullOrBlank()) { "未取得有效二维码" }
        return QrLoginSession(token, QuarkQr.scanUrl(token))
    }

    internal fun parseQrStatus(body: String): QrPollResult {
        val root = json.parseToJsonElement(body).jsonObject
        return when (val status = root["status"]?.jsonPrimitive?.intOrNull) {
            50004001 -> QrPollResult.Waiting
            50004002 -> QrPollResult.Expired
            2000000 -> {
                val ticket = root["data"]?.jsonObject?.get("members")?.jsonObject
                    ?.get("service_ticket")?.jsonPrimitive?.takeIf { it.isString }?.contentOrNull
                if (ticket.isNullOrBlank()) QrPollResult.Error("未收到登录确认")
                else QrPollResult.Success(ticket)
            }
            else -> QrPollResult.Error("登录请求异常（${status ?: "未知状态"}）")
        }
    }

    suspend fun pollQrLoginStatus(token: String): QrPollResult = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(QuarkQr.requestUrl(token))
                .header("User-Agent", HttpClients.DESKTOP_UA)
                .header("Referer", "https://pan.quark.cn/")
                .build()
            HttpClients.defaultClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) QrPollResult.Error("网络异常（HTTP ${resp.code}）")
                else parseQrStatus(resp.body?.string().orEmpty())
            }
        }.getOrElse { QrPollResult.Error("无法获取扫码状态") }
    }

    suspend fun exchangeCookie(serviceTicket: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cookieMap = linkedMapOf<String, String>()

            fun absorbCookies(headers: List<String>) {
                headers.forEach { raw ->
                    val pair = raw.substringBefore(';').trim()
                    val eq = pair.indexOf('=')
                    if (eq > 0) {
                        val k = pair.substring(0, eq).trim()
                        val v = pair.substring(eq + 1).trim()
                        if (v.isNotEmpty() && v != "deleted") {
                            cookieMap[k] = v
                        }
                    }
                }
            }

            fun buildCookieHeader(): String = cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }

            // Step 1: Exchange st on pan.quark.cn/account/info
            val infoUrl = "https://pan.quark.cn/account/info".toHttpUrl().newBuilder()
                .addQueryParameter("st", serviceTicket)
                .addQueryParameter("lw", "scan")
                .build()
            val req1 = Request.Builder()
                .url(infoUrl)
                .header("User-Agent", HttpClients.DESKTOP_UA)
                .header("Referer", "https://pan.quark.cn/")
                .build()
            HttpClients.noRedirectClient.newCall(req1).execute().use { resp ->
                absorbCookies(resp.headers("Set-Cookie"))
            }

            // Step 2: Touch drive-pc config/sort to ensure __puus is issued
            val req2 = Request.Builder()
                .url("https://drive-pc.quark.cn/1/clouddrive/file/sort?pr=ucpro&fr=pc&pdir_fid=0&_page=1&_size=1")
                .header("User-Agent", HttpClients.DESKTOP_UA)
                .header("Referer", "https://pan.quark.cn/")
                .header("Cookie", buildCookieHeader())
                .build()
            HttpClients.noRedirectClient.newCall(req2).execute().use { resp ->
                absorbCookies(resp.headers("Set-Cookie"))
            }

            val finalCookie = buildCookieHeader()
            if (finalCookie.isBlank()) {
                error("登录未完成，请重新扫码")
            }
            finalCookie
        }
    }

    suspend fun fetchUserInfo(cookie: String): Result<QuarkUserInfo> = withContext(Dispatchers.IO) {
        runCatching {
            if (cookie.isBlank()) error("未登录")
            var nickname = "夸克用户"
            var avatar = ""

            // Account info
            val req1 = Request.Builder()
                .url("https://pan.quark.cn/account/info?fr=pc&platform=pc")
                .header("User-Agent", HttpClients.DESKTOP_UA)
                .header("Referer", "https://pan.quark.cn/")
                .header("Cookie", cookie)
                .build()
            HttpClients.defaultClient.newCall(req1).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val data = root["data"]?.jsonObject
                if (data == null || data["nickname"] == null) {
                    error("登录已失效，请重新扫码登录")
                }
                nickname = data["nickname"]?.jsonPrimitive?.content ?: nickname
                avatar = data["avatarUri"]?.jsonPrimitive?.content ?: ""
            }

            // Capacity & VIP info
            var isVip = false
            var used = 0L
            var total = 0L
            runCatching {
                val req2 = Request.Builder()
                    .url("https://drive-pc.quark.cn/1/clouddrive/member?pr=ucpro&fr=pc&fetch_subscribe=true")
                    .header("User-Agent", HttpClients.DESKTOP_UA)
                    .header("Referer", "https://pan.quark.cn/")
                    .header("Cookie", cookie)
                    .build()
                HttpClients.defaultClient.newCall(req2).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    val data = json.parseToJsonElement(body).jsonObject["data"]?.jsonObject
                    if (data != null) {
                        val memberType = data["member_type"]?.jsonPrimitive?.content ?: ""
                        isVip = memberType.contains("VIP", ignoreCase = true) && !memberType.equals("NORMAL", true)
                        used = data["use_capacity"]?.jsonPrimitive?.longOrNull ?: 0L
                        total = data["total_capacity"]?.jsonPrimitive?.longOrNull ?: 0L
                    }
                }
            }

            QuarkUserInfo(
                nickname = nickname,
                avatarUrl = avatar,
                isVip = isVip,
                usedBytes = used,
                totalBytes = total
            )
        }
    }

    suspend fun listMyFolders(cookie: String, pdirFid: String = "0"): Result<List<QuarkDriveFolder>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://drive-pc.quark.cn/1/clouddrive/file/sort".toHttpUrl().newBuilder()
                    .addQueryParameter("pr", "ucpro")
                    .addQueryParameter("fr", "pc")
                    .addQueryParameter("pdir_fid", pdirFid)
                    .addQueryParameter("_page", "1")
                    .addQueryParameter("_size", "100")
                    .addQueryParameter("_fetch_total", "1")
                    .addQueryParameter("_sort", "file_type:asc,file_name:asc")
                    .build()

                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", HttpClients.DESKTOP_UA)
                    .header("Referer", "https://pan.quark.cn/")
                    .header("Cookie", cookie)
                    .build()

                HttpClients.defaultClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    val root = json.parseToJsonElement(body).jsonObject
                    if (root["code"]?.jsonPrimitive?.intOrNull != 0) {
                        error(root["message"]?.jsonPrimitive?.content ?: "读取目录失败")
                    }
                    val list = root["data"]?.jsonObject?.get("list")?.jsonArray ?: return@use emptyList()
                    list.mapNotNull { elem ->
                        val obj = elem.jsonObject
                        val isDir = obj["dir"]?.jsonPrimitive?.content == "true" ||
                            obj["file_type"]?.jsonPrimitive?.intOrNull == 0
                        if (!isDir) return@mapNotNull null
                        val fid = obj["fid"]?.jsonPrimitive?.content ?: return@mapNotNull null
                        val name = obj["file_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                        QuarkDriveFolder(fid = fid, name = name)
                    }
                }
            }
        }

    suspend fun createFolder(cookie: String, parentFid: String, folderName: String): Result<QuarkDriveFolder> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = buildJsonObject {
                    put("pdir_fid", parentFid)
                    put("file_name", folderName.trim())
                    put("dir_path", "")
                    put("dir_init_lock", false)
                }
                val req = Request.Builder()
                    .url("https://drive-pc.quark.cn/1/clouddrive/file?pr=ucpro&fr=pc")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .header("User-Agent", HttpClients.DESKTOP_UA)
                    .header("Referer", "https://pan.quark.cn/")
                    .header("Cookie", cookie)
                    .build()

                HttpClients.defaultClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    val root = json.parseToJsonElement(body).jsonObject
                    if (root["code"]?.jsonPrimitive?.intOrNull != 0) {
                        error(root["message"]?.jsonPrimitive?.content ?: "创建文件夹失败")
                    }
                    val fid = root["data"]?.jsonObject?.get("fid")?.jsonPrimitive?.content
                        ?: error("未返回新建目录 FID")
                    QuarkDriveFolder(fid = fid, name = folderName.trim())
                }
            }
        }

    suspend fun getShareToken(
        pwdId: String,
        passcode: String = "",
        cookie: String = ""
    ): ShareTokenResult = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildJsonObject {
                put("pwd_id", pwdId)
                put("passcode", passcode)
            }
            val builder = Request.Builder()
                .url("https://drive-pc.quark.cn/1/clouddrive/share/sharepage/token?pr=ucpro&fr=pc&uc_param_str=")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .header("User-Agent", HttpClients.DESKTOP_UA)
                .header("Referer", "https://pan.quark.cn/")
            if (cookie.isNotBlank()) {
                builder.header("Cookie", cookie)
            }

            HttpClients.defaultClient.newCall(builder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val code = root["code"]?.jsonPrimitive?.intOrNull ?: -1
                val msg = root["message"]?.jsonPrimitive?.content.orEmpty()
                when (code) {
                    0 -> {
                        val data = root["data"]?.jsonObject
                        val stoken = data?.get("stoken")?.jsonPrimitive?.content.orEmpty()
                        val title = data?.get("title")?.jsonPrimitive?.content.orEmpty()
                        ShareTokenResult(LinkStatus.VALID, stoken = stoken, title = title)
                    }
                    41008, 41009, 41010 -> ShareTokenResult(LinkStatus.NEED_PASSCODE, message = "需要提取码")
                    else -> {
                        val status = if (msg.contains("提取码") || msg.contains("密码")) {
                            LinkStatus.NEED_PASSCODE
                        } else {
                            LinkStatus.INVALID
                        }
                        ShareTokenResult(status, message = msg.ifBlank { "分享链接已失效" })
                    }
                }
            }
        }.getOrElse {
            ShareTokenResult(LinkStatus.INVALID, message = it.message ?: "网络请求失败")
        }
    }

    suspend fun getShareFiles(
        pwdId: String,
        stoken: String,
        pdirFid: String = "0",
        cookie: String = ""
    ): Result<List<QuarkShareFile>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://drive-pc.quark.cn/1/clouddrive/share/sharepage/detail".toHttpUrl().newBuilder()
                .addQueryParameter("pr", "ucpro")
                .addQueryParameter("fr", "pc")
                .addQueryParameter("ver", "2")
                .addQueryParameter("pwd_id", pwdId)
                .addQueryParameter("stoken", stoken)
                .addQueryParameter("pdir_fid", pdirFid)
                .addQueryParameter("force", "0")
                .addQueryParameter("_page", "1")
                .addQueryParameter("_size", "100")
                .addQueryParameter("_fetch_banner", "1")
                .addQueryParameter("_fetch_share", "1")
                .addQueryParameter("_sort", "file_type:asc,file_name:asc")
                .build()

            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", HttpClients.DESKTOP_UA)
                .header("Referer", "https://pan.quark.cn/")
            if (cookie.isNotBlank()) {
                builder.header("Cookie", cookie)
            }

            HttpClients.defaultClient.newCall(builder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                if (root["code"]?.jsonPrimitive?.intOrNull != 0) {
                    error(root["message"]?.jsonPrimitive?.content ?: "获取分享文件列表失败")
                }
                val list = root["data"]?.jsonObject?.get("list")?.jsonArray ?: return@use emptyList()
                list.mapNotNull { elem ->
                    val obj = elem.jsonObject
                    val fid = obj["fid"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val name = obj["file_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val fileType = obj["file_type"]?.jsonPrimitive?.intOrNull ?: 1
                    val isDir = obj["dir"]?.jsonPrimitive?.content == "true" || fileType == 0
                    val size = obj["size"]?.jsonPrimitive?.longOrNull ?: 0L
                    val fidToken = obj["share_fid_token"]?.jsonPrimitive?.content.orEmpty()
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val isAd = AD_KEYWORDS.any { name.contains(it, ignoreCase = true) }
                    val isUseful = if (isDir) !isAd else (ext in VIDEO_AND_SUB_EXTS && !isAd)
                    QuarkShareFile(
                        fid = fid,
                        fileName = name,
                        isDir = isDir,
                        size = size,
                        shareFidToken = fidToken,
                        isVideoOrSubtitle = isUseful
                    )
                }
            }
        }
    }

    suspend fun saveShareFiles(
        cookie: String,
        pwdId: String,
        stoken: String,
        files: List<QuarkShareFile>,
        targetDirFid: String
    ): TransferResult = withContext(Dispatchers.IO) {
        if (cookie.isBlank()) {
            return@withContext TransferResult(false, "请先在右上角「设置」中登录夸克网盘账号")
        }
        if (files.isEmpty()) {
            return@withContext TransferResult(false, "未选择要转存的文件")
        }
        runCatching {
            val payload = JsonObject(
                mapOf(
                    "fid_list" to JsonArray(files.map { JsonPrimitive(it.fid) }),
                    "fid_token_list" to JsonArray(files.map { JsonPrimitive(it.shareFidToken) }),
                    "to_pdir_fid" to JsonPrimitive(targetDirFid.ifBlank { "0" }),
                    "pwd_id" to JsonPrimitive(pwdId),
                    "stoken" to JsonPrimitive(stoken),
                    "pdir_fid" to JsonPrimitive("0"),
                    "scene" to JsonPrimitive("link")
                )
            )
            val req = Request.Builder()
                .url("https://drive-pc.quark.cn/1/clouddrive/share/sharepage/save?pr=ucpro&fr=pc&uc_param_str=")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .header("User-Agent", HttpClients.DESKTOP_UA)
                .header("Referer", "https://pan.quark.cn/")
                .header("Cookie", cookie)
                .build()

            HttpClients.defaultClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val code = root["code"]?.jsonPrimitive?.intOrNull ?: -1
                if (code == 0) {
                    val taskId = root["data"]?.jsonObject?.get("task_id")?.jsonPrimitive?.content.orEmpty()
                    TransferResult(true, "已成功导入到你的夸克网盘！", taskId)
                } else {
                    val msg = root["message"]?.jsonPrimitive?.content.orEmpty()
                    val friendly = when {
                        code == 41017 || msg.contains("容量") -> "夸克网盘剩余容量不足，请清理后重试"
                        code == 41003 || msg.contains("登录") -> "夸克登录状态已过期，请前往设置重新扫码"
                        else -> msg.ifBlank { "转存失败 (code=$code)" }
                    }
                    TransferResult(false, friendly)
                }
            }
        }.getOrElse {
            TransferResult(false, "转存请求异常：${it.message}")
        }
    }
}
