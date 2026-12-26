package com.village.v2

import com.village.chat.ChatService
import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.R
import com.village.common.ok
import com.village.model.Channel
import com.village.repo.ChannelRepository
import com.village.v2.model.ChatSession
import com.village.v2.model.SessionMember
import com.village.v2.repo.ChatSessionRepository
import com.village.v2.repo.SessionMemberRepository
import org.springframework.web.bind.annotation.*
import java.time.LocalDateTime

/**
 * 会话：一对一 / 群聊 / 全村广播
 *
 * 规则：
 * - 全村广播（kind=VILLAGE）全员必读，不可退出、不可删除
 * - 发起一对一或群聊需对方同意（PENDING → ACTIVE），不同意则不建立
 * - 退出后服务端标记 LEFT，客户端删除本机记录；群聊消息仍按缓存策略（90/30 天）在服务器过期
 * - 消息内容：群聊落库；一对一不落服务器，只在线实时转发（见 ChatService.sendDm）
 */
@RestController
@RequestMapping("/api")
class SessionController(
    private val sessionRepo: ChatSessionRepository,
    private val memberRepo2: SessionMemberRepository,
    private val channelRepo: ChannelRepository,
    private val chatService: ChatService,
    private val mod: ModerationController,
    private val s: Support
) {

    private fun mine(): Long = AuthContext.get().requireDeviceMember().id!!

    @GetMapping("/sessions")
    fun list(): R<List<Map<String, Any?>>> {
        val me = mine()
        val joined = memberRepo2.findByMemberIdAndState(me, "JOINED").map { it.sessionId }.toSet()
        val all = sessionRepo.findByVillageIdOrderByIdDesc(1)
        val visible = all.filter { it.locked == 1 || it.id in joined || it.ownerId == me }
        return ok(visible.map { dto(it, me, joined) })
    }

    private fun dto(sess: ChatSession, me: Long, joined: Set<Long>): Map<String, Any?> {
        val members = memberRepo2.findBySessionIdAndState(sess.id!!, "JOINED")
        val last = sess.channelId?.let { cid ->
            chatService.history(cid, 0, 1).lastOrNull()
        }
        return mapOf(
            "id" to sess.id,
            "kind" to sess.kind,
            "name" to sess.name,
            "state" to sess.state,
            "locked" to (sess.locked == 1),
            "iJoined" to (sess.id in joined || sess.locked == 1),
            "ownerId" to sess.ownerId,
            "owner" to s.nameOf(sess.ownerId),
            "peerId" to sess.peerId,
            "channelId" to sess.channelId,
            "memberCount" to members.size,
            "members" to members.take(30).map { mapOf("id" to it.memberId, "name" to s.nameOf(it.memberId)) },
            "lastMessage" to last?.get("content"),
            "lastAt" to last?.get("ts"),
            "createdAt" to sess.createdAt.toString()
        )
    }

    /** 发起会话 / 群聊：需对方同意 */
    @PostMapping("/sessions")
    fun create(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val me = mine()
        if (!mod.canStartSession(me)) throw BizException(403, "你已被限制发起会话，暂时不能新建单聊或群聊")
        val kind = if ((body["kind"] as? String) == "GROUP") "GROUP" else "SESSION"
        val peerId = (body["peerId"] as? Number)?.toLong()
        @Suppress("UNCHECKED_CAST")
        val ids = (body["memberIds"] as? List<Any?>)?.mapNotNull { (it as? Number)?.toLong() } ?: emptyList()
        if (kind == "SESSION" && (peerId == null || peerId == me)) throw BizException(400, "请选择一位村民发起会话")
        if (kind == "GROUP" && ids.isEmpty()) throw BizException(400, "请至少选择一位成员")

        val targets = if (kind == "SESSION") listOf(peerId!!) else ids.filter { it != me }.distinct()
        val name = when {
            kind == "SESSION" -> "与 ${s.nameOf(peerId)} 的对话"
            (body["name"] as? String)?.isNotBlank() == true -> body["name"] as String
            else -> targets.take(3).joinToString("、") { s.nameOf(it) } + if (targets.size > 3) " 等${targets.size}人" else ""
        }
        val ch = channelRepo.save(
            Channel(villageId = 1, name = name, type = if (kind == "GROUP") "GROUP" else "SESSION")
        )
        val sess = sessionRepo.save(
            ChatSession(
                villageId = 1, kind = kind, name = name, ownerId = me,
                peerId = peerId, channelId = ch.id, state = "PENDING"
            )
        )
        memberRepo2.save(SessionMember(sessionId = sess.id!!, memberId = me, state = "JOINED"))
        targets.forEach { memberRepo2.save(SessionMember(sessionId = sess.id!!, memberId = it, state = "INVITED")) }
        s.log("发起会话", "SESSION", sess.id, "$name，待对方同意")
        return ok(dto(sess, me, setOf(sess.id!!)))
    }

    /** 被邀请：同意 / 拒绝 */
    @PostMapping("/sessions/{id}/accept")
    fun accept(@PathVariable id: Long): R<Map<String, Any?>> {
        val me = mine()
        val sess = sessionRepo.findById(id).orElseThrow { BizException(404, "会话不存在") }
        val sm = memberRepo2.findBySessionIdAndMemberId(id, me) ?: throw BizException(403, "你不在邀请名单里")
        if (sess.kind == "SESSION") {
            // 一对一：一人同意即建立
            sm.state = "JOINED"
            memberRepo2.save(sm)
            sess.state = "ACTIVE"
        } else {
            sm.state = "JOINED"
            memberRepo2.save(sm)
            val joined = memberRepo2.findBySessionIdAndState(id, "JOINED")
            sess.state = if (joined.size >= 2) "ACTIVE" else "PENDING"
        }
        sessionRepo.save(sess)
        s.log("同意会话", "SESSION", id, sess.name)
        return ok(mapOf("state" to sess.state))
    }

    @PostMapping("/sessions/{id}/decline")
    fun decline(@PathVariable id: Long): R<Nothing> {
        val me = mine()
        val sess = sessionRepo.findById(id).orElseThrow { BizException(404, "会话不存在") }
        if (sess.locked == 1) throw BizException(400, "全村广播不可退出")
        memberRepo2.findBySessionIdAndMemberId(id, me)?.let {
            it.state = "DECLINED"
            memberRepo2.save(it)
        }
        val active = memberRepo2.findBySessionIdAndState(id, "JOINED")
        if (active.size <= 1) {
            sess.state = "CLOSED"
            sess.closedAt = LocalDateTime.now()
            sessionRepo.save(sess)
        }
        s.log("拒绝/退出会话", "SESSION", id, sess.name)
        return ok(null)
    }

    /** 退出会话（村广播不可退），退出后客户端删除本机记录 */
    @PostMapping("/sessions/{id}/leave")
    fun leave(@PathVariable id: Long): R<Nothing> {
        val me = mine()
        val sess = sessionRepo.findById(id).orElseThrow { BizException(404, "会话不存在") }
        if (sess.locked == 1) throw BizException(400, "全村广播不可退出")
        memberRepo2.findBySessionIdAndMemberId(id, me)?.let {
            it.state = "LEFT"
            memberRepo2.save(it)
        }
        val active = memberRepo2.findBySessionIdAndState(id, "JOINED")
        if (active.isEmpty()) {
            sess.state = "CLOSED"
            sess.closedAt = LocalDateTime.now()
            sessionRepo.save(sess)
        }
        s.log("退出会话", "SESSION", id, sess.name)
        return ok(null)
    }

    /** 群主或超管关闭整个会话 */
    @PostMapping("/sessions/{id}/close")
    fun close(@PathVariable id: Long): R<Nothing> {
        val me = mine()
        val sess = sessionRepo.findById(id).orElseThrow { BizException(404, "会话不存在") }
        if (sess.locked == 1) throw BizException(400, "全村广播不可关闭")
        if (sess.ownerId != me && !s.isSuper()) throw BizException(403, "只有群主或超级管理员可关闭")
        sess.state = "CLOSED"
        sess.closedAt = LocalDateTime.now()
        sessionRepo.save(sess)
        s.log("关闭会话", "SESSION", id, sess.name)
        return ok(null)
    }

    // ---------------- 群聊消息 ----------------

    @GetMapping("/sessions/{id}/messages")
    fun messages(
        @PathVariable id: Long,
        @RequestParam(defaultValue = "0") beforeId: Long,
        @RequestParam(defaultValue = "50") size: Int
    ): R<List<Map<String, Any?>>> {
        val me = mine()
        val sess = sessionRepo.findById(id).orElseThrow { BizException(404, "会话不存在") }
        if (sess.locked != 1) {
            val sm = memberRepo2.findBySessionIdAndMemberId(id, me)
            if (sm == null || sm.state == "JOINED") {
                if (sm == null || sm.state != "JOINED") throw BizException(403, "你不在这个会话里")
            }
        }
        val cid = sess.channelId ?: return ok(emptyList())
        return ok(chatService.history(cid, beforeId, size.coerceIn(1, 100)))
    }

    @PostMapping("/sessions/{id}/messages")
    fun send(@PathVariable id: Long, @RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val me = mine()
        val sess = sessionRepo.findById(id).orElseThrow { BizException(404, "会话不存在") }
        if (sess.locked != 1) {
            val sm = memberRepo2.findBySessionIdAndMemberId(id, me)
            if (sm == null || sm.state != "JOINED") throw BizException(403, "还没同意加入这个会话")
        }
        // 已解散/已关闭的会话不能再写（原实现只挡了"没加入"，解散后仍能入站）
        if (sess.state == "DISSOLVED") throw BizException(403, "该群已解散，只能查看历史")
        if (sess.state == "CLOSED") throw BizException(403, "该会话已关闭，只能查看历史")

        // 禁言必须在分支之前判断：原来单聊在 canSpeak 之前就 return，导致"单聊完全绕过禁言"
        val banned = mod.activeBans(me).firstOrNull {
            it.kind == "禁言全部聊天" || (sess.kind == "SESSION" && it.kind == "禁止发起会话")
        }
        if (banned != null) {
            throw BizException(403, "你已被限制发言（${banned.kind}，截至 ${banned.untilAt.toLocalDate()}）：${banned.reason}")
        }

        val content = (body["content"] as? String)?.trim().orEmpty()
        if (content.isBlank()) throw BizException(400, "消息不能为空")

        if (sess.kind == "SESSION") {
            // 一对一不落服务器：只在线转发（对方账号必须可用）
            val peer = sess.peerId ?: 0L
            val peerMember = s.member(peer)
            if (peerMember == null || peerMember.status != "ACTIVE") throw BizException(400, "对方账号当前不可接收消息")
            val r = chatService.sendDm(me, s.nameOf(me), peer, content.take(1000))
            return ok(r + mapOf("stored" to false))
        }
        if (!mod.canSpeak(sess, me)) {
            val tip = mod.activeBans(me).firstOrNull()
            throw BizException(403, "你已被限制在这里发言" + (tip?.let { "（${it.kind}，截至 ${it.untilAt.toLocalDate()}）：${it.reason}" } ?: ""))
        }
        val m = chatService.postChannel(me, sess.channelId!!, (body["msgType"] as? String) ?: "TEXT", content)
        return ok(mapOf("id" to m.id, "ts" to m.createdAt.toString(), "stored" to true))
    }
}
