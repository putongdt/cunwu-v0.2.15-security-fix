package com.village.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

/**
 * 长连接：在线状态、群聊实时消息、私聊转发、离线补发。
 * 顶部状态条依据 connected 显示「在线 / 离线·只读缓存」。
 */
object Socket {
    var connected = MutableStateFlow(false)
    var onMessage: ((JSONObject) -> Unit)? = null

    private var ws: WebSocket? = null
    private var heartbeat: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)
    private var retry = true

    fun connect() {
        val token = Store.token ?: return
        retry = true
        closeQuietly()

        // 令牌不再拼在 URL query 里（会被代理日志、系统日志留下），改为连上后第一帧 AUTH
        val wsUrl = Store.baseUrl
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://") + "/ws"

        val req = Request.Builder().url(wsUrl).build()
        ws = Http.client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                // 第一帧鉴权：服务端在收到 AUTH 之前不接受任何 CHAT/DM
                val auth = JSONObject()
                    .put("type", "AUTH")
                    .put("token", Store.token ?: "")
                webSocket.send(auth.toString())
                connected.value = true
                startHeartbeat()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val o = JSONObject(text)
                    if (o.optString("type") == "PONG") return
                    if (o.optString("type") == "ERROR") {
                        // 服务端拒绝（禁言/越权/会话已解散等）：交给上层提示，不当成新消息
                        onMessage?.invoke(o)
                        return
                    }
                    onMessage?.invoke(o)
                } catch (_: Exception) { }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                connected.value = false
                stopHeartbeat()
                if (retry) scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                connected.value = false
                stopHeartbeat()
                if (retry) scheduleReconnect()
            }
        })
    }

    fun send(obj: JSONObject): Boolean = ws?.send(obj.toString()) ?: false

    fun disconnect() {
        retry = false
        stopHeartbeat()
        closeQuietly()
        connected.value = false
    }

    private fun startHeartbeat() {
        stopHeartbeat()
        heartbeat = scope.launch {
            while (true) {
                delay(25_000)
                ws?.send("""{"type":"PING"}""")
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeat?.cancel(); heartbeat = null
    }

    private fun scheduleReconnect() {
        scope.launch {
            delay(5_000)
            if (retry && Store.token != null) connect()
        }
    }

    private fun closeQuietly() {
        try { ws?.close(1000, "bye") } catch (_: Exception) { }
        ws = null
    }
}
