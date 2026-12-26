package com.village.app.data

import androidx.compose.runtime.getValue
import com.village.app.BuildConfig
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * 页面状态机：boot → register → pending → main
 * 全部网络调用在 IO 线程；失败时优先展示本地缓存（离线可读）。
 */
class VM : ViewModel() {

    var screen by mutableStateOf("boot")
        private set
    var busy by mutableStateOf(false)
    var tip by mutableStateOf<String?>(null)
    var offline by mutableStateOf(false)

    var me: JSONObject? by mutableStateOf(null)
    var pendingMsg by mutableStateOf("已提交，等待村干部审核…")

    val notices = mutableStateListOf<JSONObject>()
    val agendas = mutableStateListOf<JSONObject>()
    val channels = mutableStateListOf<JSONObject>()
    val messages = mutableStateListOf<JSONObject>()
    val pendingMembers = mutableStateListOf<JSONObject>()
    val pendingDevices = mutableStateListOf<JSONObject>()
    var currentChannelId by mutableStateOf(0L)

    var agendaDetail by mutableStateOf<JSONObject?>(null)
    var noticeDetail by mutableStateOf<JSONObject?>(null)
    var migrateCode by mutableStateOf<String?>(null)

    var onlineCount by mutableStateOf(0)

    private var pollJob: Job? = null

    init {
        Socket.onMessage = { o ->
            when (o.optString("type")) {
                "CHAT" -> {
                    if (o.optLong("channelId") == currentChannelId) {
                        messages.add(o)
                    }
                }
                "DM" -> tip = "${o.optString("fromNick")}：${o.optString("content")}"
            }
        }
        if (!BuildConfig.DEMO) {
            viewModelScope.launch {
                Socket.connected.collect { offline = !it }
            }
        }
    }

    fun boot() {
        if (BuildConfig.DEMO) { loadMe(); return }
        if (Store.token.isNullOrBlank()) {
            screen = "register"
        } else {
            loadMe()
        }
    }

    // ---------------- 注册 / 审核 ----------------

    fun register(
        nickname: String, realName: String, phone: String, birthYear: Int,
        gender: Int, groupId: Long, social: String, email: String
    ) {
        busy = true
        viewModelScope.launch {
            try {
                val body = JSONObject().apply {
                    put("nickname", nickname); put("realName", realName); put("phone", phone)
                    put("birthYear", birthYear); put("gender", gender); put("groupId", groupId)
                    put("socialAccount", social); put("email", email)
                    put("deviceId", Store.deviceId); put("deviceName", Store.deviceName)
                }
                val d = io { Http.post("/api/auth/register", body) }
                pendingMsg = d.optString("msg", "已提交，等待审核")
                screen = "pending"
                startPolling()
            } catch (e: Exception) {
                tip = e.message
            } finally { busy = false }
        }
    }

    fun reverify(phone: String) {
        busy = true
        viewModelScope.launch {
            try {
                val body = JSONObject().apply {
                    put("phone", phone); put("deviceId", Store.deviceId)
                    put("deviceName", Store.deviceName)
                }
                val d = io { Http.post("/api/auth/reverify", body) }
                pendingMsg = d.optString("msg", "已提交，等待审核")
                screen = "pending"
                startPolling()
            } catch (e: Exception) {
                tip = e.message
            } finally { busy = false }
        }
    }

    fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (true) {
                delay(4000)
                try {
                    val d = io { Http.get("/api/auth/status?deviceId=${Store.deviceId}") }
                    when (d.str("status")) {
                        "ACTIVE" -> {
                            Store.token = d.str("token")
                            Store.myMemberId = d.long("memberId")
                            loadMe()
                            return@launch
                        }
                        "DISABLED" -> { pendingMsg = d.str("msg"); pollJob?.cancel() }
                        else -> pendingMsg = d.str("msg")
                    }
                } catch (_: Exception) { /* 网络抖动继续轮询 */ }
            }
        }
    }

    /** 新机输入迁移码 */
    fun migrate(phone: String, code: String) {
        busy = true
        viewModelScope.launch {
            try {
                val body = JSONObject().apply {
                    put("phone", phone); put("code", code)
                    put("deviceId", Store.deviceId); put("deviceName", Store.deviceName)
                }
                val d = io { Http.post("/api/auth/migrate", body) }
                Store.token = d.str("token")
                Store.myMemberId = d.long("memberId")
                loadMe()
            } catch (e: Exception) {
                tip = e.message
            } finally { busy = false }
        }
    }

    fun genMigrateCode() {
        viewModelScope.launch {
            try {
                val d = io { Http.post("/api/auth/migrate-code") }
                migrateCode = d.str("code")
            } catch (e: Exception) { tip = e.message }
        }
    }

    // ---------------- 数据加载 ----------------

    fun loadMe() {
        viewModelScope.launch {
            try {
                val d = io { Http.get("/api/me") }
                me = d
                Store.myMemberId = d.long("id")
                Store.myNickname = d.str("nickname")
                screen = "main"
                if (!BuildConfig.DEMO) Socket.connect() else offline = false
                refreshAll()
            } catch (e: Exception) {
                when (e) {
                    is ApiException -> {
                        if (e.message?.contains("登录") == true || e.message?.contains("核验") == true) {
                            Store.clearLogin(); screen = "register"
                        }
                        tip = e.message
                    }
                    is IOException -> { offline = true; screen = "main" }
                    else -> tip = e.message
                }
            }
        }
    }

    fun refreshAll() {
        loadNotices(); loadAgendas(); loadChannels()
        loadReview()
        viewModelScope.launch {
            try {
                val d = io { Http.get("/api/presence/summary") }
                onlineCount = d.int("online")
            } catch (_: Exception) { }
        }
    }

    fun loadNotices() {
        viewModelScope.launch {
            try {
                val d = io { Http.get("/api/notices") }
                val list = d.arr("list")
                Store.cache("notices", list.toString())
                fill(notices, list)
            } catch (e: Exception) {
                Store.cached("notices")?.let { fill(notices, JSONArray(it)) }
                if (e is IOException) offline = true
            }
        }
    }

    fun openNotice(id: Long) {
        viewModelScope.launch {
            try {
                noticeDetail = io { Http.get("/api/notices/$id") }
                io { Http.post("/api/notices/$id/read") }
                loadNotices()
            } catch (e: Exception) { tip = e.message }
        }
    }

    fun loadAgendas() {
        viewModelScope.launch {
            try {
                val d = io { Http.get("/api/agendas") }
                val arr = d.arr("list")
                Store.cache("agendas", arr.toString())
                fill(agendas, arr)
            } catch (e: Exception) {
                Store.cached("agendas")?.let { fill(agendas, JSONArray(it)) }
            }
        }
    }

    fun openAgenda(id: Long) {
        viewModelScope.launch {
            try {
                agendaDetail = io { Http.get("/api/agendas/$id") }
            } catch (e: Exception) { tip = e.message }
        }
    }

    fun vote(agendaId: Long, optionId: Long) {
        viewModelScope.launch {
            try {
                val body = JSONObject().apply { put("optionId", optionId) }
                io { Http.post("/api/agendas/$agendaId/vote", body) }
                openAgenda(agendaId)
                loadAgendas()
            } catch (e: Exception) { tip = e.message }
        }
    }

    fun loadChannels() {
        viewModelScope.launch {
            try {
                val d = io { Http.get("/api/channels") }
                val arr = d.arr("list")
                Store.cache("channels", arr.toString())
                fill(channels, arr)
            } catch (e: Exception) {
                Store.cached("channels")?.let { fill(channels, JSONArray(it)) }
            }
        }
    }

    fun openChannel(id: Long) {
        currentChannelId = id
        messages.clear()
        Store.cached("msg_$id")?.let { fill(messages, JSONArray(it)) }
        viewModelScope.launch {
            try {
                val d = io { Http.get("/api/channels/$id/messages") }
                val arr = d.arr("list")
                Store.cache("msg_$id", arr.toString())
                fill(messages, arr)
            } catch (e: Exception) { if (e is IOException) offline = true }
        }
    }

    /** 发送消息：在线走长连接，离线进本地待发队列（这里简化为提示 + 重试入口） */
    fun sendMessage(text: String) {
        if (text.isBlank() || currentChannelId == 0L) return
        val msg = JSONObject().apply {
            put("type", "CHAT"); put("channelId", currentChannelId)
            put("content", text); put("msgType", "TEXT")
        }
        val sent = Socket.send(msg)
        if (!sent) {
            // 离线兜底：走 HTTP，队列失败则提示
            viewModelScope.launch {
                try {
                    val body = JSONObject().apply { put("content", text); put("msgType", "TEXT") }
                    io { Http.post("/api/channels/$currentChannelId/messages", body) }
                    openChannel(currentChannelId)
                } catch (e: Exception) {
                    tip = "当前离线，消息将在恢复连接后发送失败，请重试"
                }
            }
        }
    }

    // ---------------- 审核员 ----------------

    fun loadReview() {
        viewModelScope.launch {
            try {
                val p = io { Http.get("/api/review/pending") }
                fill(pendingMembers, p.arr("list"))
                val dv = io { Http.get("/api/review/pending-devices") }
                fill(pendingDevices, dv.arr("list"))
            } catch (_: Exception) { /* 非审核员会 403，忽略 */ }
        }
    }

    fun approve(memberId: Long) {
        viewModelScope.launch {
            try {
                io { Http.post("/api/review/$memberId/approve?method=MANUAL") }
                tip = "已通过"
                loadReview()
            } catch (e: Exception) { tip = e.message }
        }
    }

    fun reject(memberId: Long, reason: String) {
        viewModelScope.launch {
            try {
                val body = JSONObject().apply { put("reason", reason) }
                io { Http.post("/api/review/$memberId/reject", body) }
                tip = "已驳回"
                loadReview()
            } catch (e: Exception) { tip = e.message }
        }
    }

    fun activateDevice(deviceId: String) {
        viewModelScope.launch {
            try {
                io { Http.post("/api/review/device/$deviceId/activate") }
                tip = "设备已激活"
                loadReview()
            } catch (e: Exception) { tip = e.message }
        }
    }

    // ---------------- 其他 ----------------

    fun setServer(url: String) {
        Store.baseUrl = url
        tip = "服务器地址已更新"
    }

    fun logout() {
        if (BuildConfig.DEMO) { tip = "演示版固定身份，正式版才可解绑"; return }
        viewModelScope.launch {
            try { io { Http.post("/api/auth/logout") } } catch (_: Exception) { }
            Socket.disconnect()
            Store.clearLogin()
            screen = "register"
        }
    }

    fun resetToRegister() {
        pollJob?.cancel()
        screen = "register"
    }

    fun back() {
        agendaDetail = null
        noticeDetail = null
        currentChannelId = 0
    }

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

    private fun fill(target: MutableList<JSONObject>, arr: JSONArray) {
        target.clear()
        for (i in 0 until arr.length()) target.add(arr.optJSONObject(i) ?: continue)
    }
}
