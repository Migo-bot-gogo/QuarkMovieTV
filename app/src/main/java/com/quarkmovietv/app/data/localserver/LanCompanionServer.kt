package com.quarkmovietv.app.data.localserver

import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.Executors

/**
 * 极简零依赖局域网手机助手 HTTP 服务：
 * 手机与极米投影仪连同一 Wi-Fi，扫码打开网页即可：
 * 1. 手机远程输入片名搜片
 * 2. 粘贴夸克分享链接推送到投影仪一键转存
 * 3. 添加自定义 PanSou 搜索源地址
 */
class LanCompanionServer(
    private val port: Int = 8900,
    private val onSearchPush: (String) -> Unit,
    private val onLinkPush: (String) -> Unit,
    private val onSourcePush: (String, String) -> Unit
) {
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var running = false
    private val executor = Executors.newCachedThreadPool()

    fun start(): String? {
        if (running) return getServerUrl()
        return runCatching {
            val socket = ServerSocket(port)
            serverSocket = socket
            running = true
            executor.execute {
                while (running) {
                    try {
                        val client = socket.accept()
                        executor.execute { handleClient(client) }
                    } catch (_: Exception) {
                        if (!running) break
                    }
                }
            }
            getServerUrl()
        }.onFailure {
            Log.e("LanCompanionServer", "Start failed", it)
        }.getOrNull()
    }

    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    fun getServerUrl(): String {
        val ip = getLocalIpAddress() ?: "127.0.0.1"
        return "http://$ip:$port"
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            s.soTimeout = 5000
            val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0]
            val path = parts[1]

            var contentLength = 0
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                if (line.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                }
            }

            val bodyChars = CharArray(contentLength.coerceIn(0, 65536))
            var read = 0
            while (read < bodyChars.size) {
                val n = reader.read(bodyChars, read, bodyChars.size - read)
                if (n <= 0) break
                read += n
            }
            val body = String(bodyChars, 0, read)

            val responseBody: String
            val contentType: String
            if (method == "POST" && path == "/api/action") {
                val params = parseFormUrlEncoded(body)
                val type = params["type"].orEmpty()
                val value = params["value"].orEmpty().trim()
                val extra = params["extra"].orEmpty().trim()
                responseBody = when (type) {
                    "search" -> {
                        if (value.isNotEmpty()) {
                            onSearchPush(value)
                            """{"ok":true,"msg":"已推送搜索「$value」到投影仪"}"""
                        } else """{"ok":false,"msg":"请输入片名"}"""
                    }
                    "link" -> {
                        if (value.contains("pan.quark.cn/s/")) {
                            onLinkPush(value)
                            """{"ok":true,"msg":"已推送夸克链接到投影仪，请在投影仪确认转存"}"""
                        } else """{"ok":false,"msg":"请粘贴包含 pan.quark.cn/s/ 的夸克链接"}"""
                    }
                    "source" -> {
                        if (value.startsWith("http")) {
                            onSourcePush(extra.ifBlank { "自定义盘搜源" }, value)
                            """{"ok":true,"msg":"已添加搜索源并立即生效！"}"""
                        } else """{"ok":false,"msg":"请输入 http/https 开头的 PanSou API 地址"}"""
                    }
                    else -> """{"ok":false,"msg":"未知操作"}"""
                }
                contentType = "application/json; charset=utf-8"
            } else {
                responseBody = companionHtml()
                contentType = "text/html; charset=utf-8"
            }

            val bytes = responseBody.toByteArray(Charsets.UTF_8)
            val header = "HTTP/1.1 200 OK\r\n" +
                "Content-Type: $contentType\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Connection: close\r\n\r\n"
            s.getOutputStream().apply {
                write(header.toByteArray(Charsets.UTF_8))
                write(bytes)
                flush()
            }
        }
    }

    private fun parseFormUrlEncoded(body: String): Map<String, String> {
        if (body.isBlank()) return emptyMap()
        return body.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            }
        }.toMap()
    }

    private fun getLocalIpAddress(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val ni = interfaces.nextElement()
                if (!ni.isUp || ni.isLoopback) continue
                val addrs = ni.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            return ip
                        }
                    }
                }
            }
            null
        }.getOrNull()
    }

    private fun companionHtml(): String = """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>夸克影搜 TV 手机助手</title>
<style>
  body { background:#0b0e14; color:#f1f5f9; font-family:-apple-system,sans-serif; margin:0; padding:18px; }
  h2 { color:#60a5fa; margin:0 0 16px; font-size:20px; }
  .card { background:#151b26; border:1px solid #263145; border-radius:14px; padding:16px; margin-bottom:14px; }
  .card h3 { margin:0 0 10px; font-size:15px; color:#fbbf24; }
  input, textarea { width:100%; box-sizing:border-box; background:#0b0e14; color:#fff; border:1px solid #334155; border-radius:10px; padding:10px; font-size:14px; margin-bottom:10px; }
  button { width:100%; background:#3b82f6; color:#fff; border:none; border-radius:10px; padding:11px; font-size:15px; font-weight:600; cursor:pointer; }
  button:active { opacity:0.85; }
  #toast { position:fixed; bottom:20px; left:20px; right:20px; background:#10b981; color:#042f2e; padding:12px 16px; border-radius:10px; font-weight:600; display:none; text-align:center; }
</style>
</head>
<body>
  <h2>🎬 夸克影搜 TV · 手机遥控助手</h2>

  <div class="card">
    <h3>1. 手机打字搜片</h3>
    <input id="kw" placeholder="输入电影/剧集名称，如：流浪地球" />
    <button onclick="send('search', document.getElementById('kw').value)">推送到投影仪搜索</button>
  </div>

  <div class="card">
    <h3>2. 推送夸克分享链接一键转存</h3>
    <textarea id="link" rows="2" placeholder="粘贴包含 pan.quark.cn/s/ 的分享文案或链接"></textarea>
    <button onclick="send('link', document.getElementById('link').value)">发送到投影仪转存</button>
  </div>

  <div class="card">
    <h3>3. 添加 PanSou 搜索源 API</h3>
    <input id="srcName" placeholder="源名称，如：自建盘搜" />
    <input id="srcUrl" placeholder="https://xxx/api/search" />
    <button onclick="send('source', document.getElementById('srcUrl').value, document.getElementById('srcName').value)">添加搜索源</button>
  </div>

  <div id="toast"></div>
<script>
async function send(type, value, extra='') {
  const body = 'type=' + encodeURIComponent(type) + '&value=' + encodeURIComponent(value) + '&extra=' + encodeURIComponent(extra);
  const res = await fetch('/api/action', { method:'POST', headers:{'Content-Type':'application/x-www-form-urlencoded'}, body });
  const data = await res.json();
  const t = document.getElementById('toast');
  t.style.background = data.ok ? '#34d399' : '#f87171';
  t.textContent = data.msg;
  t.style.display = 'block';
  setTimeout(() => t.style.display = 'none', 3200);
}
</script>
</body>
</html>
    """.trimIndent()
}
