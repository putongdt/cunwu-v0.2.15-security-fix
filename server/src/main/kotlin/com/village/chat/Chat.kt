package com.village.chat

import com.fasterxml.jackson.databind.ObjectMapper
import com.village.auth.TokenService
import com.village.model.ChatMessage
import com.village.repo.ChatMessageRepository
import com.village.repo.ChannelRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketSession
import org.springframework.web.socket.config.annotation.EnableWebSocket
import org.springframework.web.socket.config.annotation.WebSocketConfigurer
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry
import org.springframework.web.socket.handler.TextWebSocketHandler
import org.springframework.context.annotation.Configuration
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

/** 在线会话表：一台设备一条连接 */
@Component
class SessionRegistry {
    private val map = ConcurrentHashMap<Long, MutableSet<WebSocketSession>>()

    fun add(memberId: Long, s: WebSocketSession) {
        map.computeIfAbsent(memberId) { CopyOnWriteArraySet() }.add(s)
    }

    fun remove(memberId: Long, s: WebSocketSession) {
        map[memberId]?.let {
            it.remove(s)
            if (it.isEmpty()) map.remove(memberId)
        }
    }

    fun send(memberId: Long, payload: String): Boolean {
        val set = map[memberId] ?: return false
        var ok = false
        set.forEach { s ->
            try {
                if (s.isOpen) { s.sendMessage(TextMessage(payload)); ok = true }
            } catch (_: Exception) { }
        }
        return ok
    }

    fun isConnected(memberId: Long) = map.containsKey(memberId)
    fun onlineCount() = map.size
    fun onlineIds(): Set<Long> = map.keys
}

/**
 * 聊天服务（v1.0）
 *
 * 数据边界（与需求一致）：
 * - 群聊、村广播：落服务器，村广播只缓存最近 90 天、其他群聊最近 30 天，由 [com.village.config.QuotaService] 定时清理
 * - 单聊（一对一）：服务器不保存。仅当双方都在线时实时转发；对方不在线则如实告知"未送达"，不落库、不排队
 * - 单条消息 2000 字上限；附件另走 /api/files，单文件 10MB 上限
 */
@Service
class ChatService(
    private val messageRepo: ChatMessageRepository,
    private val channelRepo: ChannelRepository,
    private val registry: SessionRegistry,
    private val mapper: ObjectMapper
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** 心跳有效期：超过 90 秒未收到 PING 视为离线（WebSocket 断线检测的兜底） */
    private val lastSeen = ConcurrentHashMap<Long, Long>()
    private val onlineTtlMs = 90_000L

    fun markOnline(memberId: Long) {
        lastSeen[memberId] = System.currentTimeMillis()
    }

    fun markOffline(memberId: Long) {
        if (!registry.isConnected(memberId)) lastSeen.remove(memberId)
    }

    fun isOnline(memberId: Long): Boolean {
        val ts = lastSeen[memberId] ?: return false
        return registry.isConnected(memberId) && System.currentTimeMillis() - ts <= onlineTtlMs
    }

    fun onlineCount(): Int = registry.onlineCount()

    // ---------------- 群聊（落库） ----------------

    fun postChannel(memberId: Long, channelId: Long, msgType: String, content: String): ChatMessage {
        val ch = channelRepo.findById(channelId).orElseThrow { IllegalStateException("频道不存在") }
        val m = ChatMessage(
            channelId = channelId, senderId = memberId, msgType = msgType,
            content = content.take(2000), createdAt = LocalDateTime.now()
        )
        messageRepo.save(m)
        val payload = mapper.writeValueAsString(
            mapOf(
                "type" to "CHAT", "channelId" to channelId, "msgId" to m.id,
                "senderId" to memberId, "msgType" to msgType, "content" to m.content,
                "ts" to m.createdAt.toString()
            )
        )
        // 只推给能读这个频道的在线成员，不再"全站在线者都收到"
        val targets = if (ch.type == "VILLAGE") registry.onlineIds() else sessionMemberIds(channelId)
        targets.forEach { registry.send(it, payload) }
        return m
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private var ctx: org.springframework.context.ApplicationContext? = null

    private fun sessionMemberIds(channelId: Long): Set<Long> {
        val c = ctx ?: return emptySet()
        val session = c.getBean(com.village.v2.repo.ChatSessionRepository::class.java)
            .findByChannelId(channelId) ?: return emptySet()
        return c.getBean(com.village.v2.repo.SessionMemberRepository::class.java)
            .findBySessionIdAndState(session.id!!, "JOINED")
            .mapNotNull { it.memberId }.toSet()
    }

    fun history(channelId: Long, beforeId: Long, size: Int): List<Map<String, Any?>> {
        val list = if (beforeId > 0) {
            messageRepo.findTop50ByChannelIdAndIdLessThanOrderByIdDesc(channelId, beforeId)
        } else {
            messageRepo.findTop50ByChannelIdOrderByIdDesc(channelId)
        }
        return list.reversed().take(size).map {
            mapOf(
                "id" to it.id, "channelId" to it.channelId, "senderId" to it.senderId,
                "msgType" to it.msgType,
                // 管理员删除过的消息：正文不再下发，只给占位说明
                "content" to if (it.deleted == 1) "" else it.content,
                "deleted" to (it.deleted == 1),
                "deletedReason" to it.deletedReason,
                "deletedBy" to it.deletedBy,
                "ts" to it.createdAt.toString()
            )
        }
    }

    // ---------------- 单聊（不落库、不排队，只在线实时转发） ----------------

    fun sendDm(fromMemberId: Long, fromNick: String, toMemberId: Long, content: String): Map<String, Any?> {
        if (!isOnline(toMemberId)) {
            return mapOf(
                "delivered" to false,
                "msg" to "对方当前不在线。单聊内容只在本机保存，服务器不代为保存，请稍后再发或改用群发通知"
            )
        }
        val payload = mapper.writeValueAsString(
            mapOf(
                "type" to "DM", "fromId" to fromMemberId, "fromNick" to fromNick,
                "content" to content.take(1000), "ts" to LocalDateTime.now().toString()
            )
        )
        val delivered = registry.send(toMemberId, payload)
        return mapOf("delivered" to delivered, "msg" to if (delivered) "已送达" else "对方刚离线，未送达")
    }
}

@Configuration
@EnableWebSocket
class WsConfig(
    private val handler: ChatWsHandler,
    @org.springframework.beans.factory.annotation.Value("\${app.cors-origins:}")
    private val corsOrigins: String
) : WebSocketConfigurer {
    override fun registerWebSocketHandlers(registry: WebSocketHandlerRegistry) {
        val origins = corsOrigins.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            .ifEmpty { listOf("http://localhost", "http://127.0.0.1") }
        registry.addHandler(handler, "/ws").setAllowedOrigins(*origins.toTypedArray())
    }
}

@Component
class ChatWsHandler(
    private val tokenService: TokenService,
    private val chatService: ChatService,
    private val registry: SessionRegistry,
    private val mapper: ObjectMapper,
    private val access: ChannelAccess,
    private val memberRepo: com.village.repo.MemberRepository,
    private val moderation: com.village.v2.ModerationController
) : TextWebSocketHandler() {

    private val memberKey = "memberId"

    /**
     * 连接建立后不立刻信任任何人：客户端必须在 5 秒内发第一帧 {"type":"AUTH","token":"..."}。
     * 令牌不再放在 URL query 里（会被 nginx access log、浏览器历史记录留下）。
     */
    override fun afterConnectionEstablished(session: WebSocketSession) {
        session.attributes["authedAt"] = System.currentTimeMillis()
    }

    override fun handleTextMessage(session: WebSocketSession, message: TextMessage) {
        val memberId = session.attributes[memberKey] as? Long
        val body = try {
            mapper.readTree(message.payload)
        } catch (_: Exception) { return }

        if (memberId == null) {
            val type = body.path("type").asText()
            if (type == "AUTH") {
                val device = tokenService.resolveDevice(body.path("token").asText(""))
                val member = device?.let { tokenService.resolveMember(it) }
                if (member == null) {
                    session.close(CloseStatus.NOT_ACCEPTABLE.withReason("鉴权失败"))
                    return
                }
                session.attributes[memberKey] = member.id!!
                registry.add(member.id!!, session)
                chatService.markOnline(member.id!!)
                session.sendMessage(
                    TextMessage(mapper.writeValueAsString(mapOf("type" to "WELCOME", "memberId" to member.id)))
                )
            } else {
                session.close(CloseStatus.NOT_ACCEPTABLE.withReason("请先发送 AUTH 帧鉴权"))
            }
            return
        }

        when (body.path("type").asText()) {
            "PING" -> {
                chatService.markOnline(memberId)
                session.sendMessage(TextMessage("""{"type":"PONG","ts":${System.currentTimeMillis()}}"""))
            }
            "CHAT" -> {
                val channelId = body.path("channelId").asLong()
                val content = body.path("content").asText("")
                val msgType = body.path("msgType").asText("TEXT")
                if (channelId > 0 && content.isNotBlank()) {
                    val r = access.check(channelId, memberId)
                    when {
                        !r.ok -> session.sendMessage(err(r.reason))
                        !r.writable -> session.sendMessage(err(r.reason))
                        isBanned(memberId) != null -> session.sendMessage(err(isBanned(memberId)!!))
                        else -> chatService.postChannel(memberId, channelId, msgType, content.take(2000))
                    }
                }
            }
            "DM" -> {
                val to = body.path("toMemberId").asLong()
                val content = body.path("content").asText("")
                val nick = body.path("fromNick").asText("村民")
                when {
                    to <= 0 || content.isBlank() -> {}
                    to == memberId -> session.sendMessage(err("不能给自己发消息"))
                    isBanned(memberId) != null -> session.sendMessage(err(isBanned(memberId)!!))
                    memberRepo.findById(to).orElse(null)?.status != "ACTIVE" ->
                        session.sendMessage(err("对方账号不可接收消息"))
                    else -> chatService.sendDm(memberId, nick, to, content.take(1000))
                }
            }
        }
    }

    private fun err(msg: String): TextMessage =
        TextMessage(mapper.writeValueAsString(mapOf("type" to "ERROR", "msg" to msg)))

    /** 返回禁言原因文本；未禁言返回 null */
    private fun isBanned(memberId: Long): String? =
        moderation.activeBans(memberId)
            .firstOrNull { it.kind == "禁言全部聊天" || it.kind == "禁言广播" }
            ?.let { "你已被限制发言（${it.kind}，截至 ${it.untilAt.toLocalDate()}）：${it.reason}" }

    override fun afterConnectionClosed(session: WebSocketSession, status: CloseStatus) {
        val memberId = session.attributes[memberKey] as? Long ?: return
        registry.remove(memberId, session)
        chatService.markOffline(memberId)
    }

    override fun handleTransportError(session: WebSocketSession, exception: Throwable) {
        val memberId = session.attributes[memberKey] as? Long ?: return
        registry.remove(memberId, session)
        chatService.markOffline(memberId)
    }
}
