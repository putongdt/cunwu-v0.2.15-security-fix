package com.village.chat

import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.R
import com.village.common.ok
import com.village.repo.ChannelRepository
import com.village.repo.MemberRepository
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api")
class ChatController(
    private val channelRepo: ChannelRepository,
    private val chatService: ChatService,
    private val memberRepo: MemberRepository,
    private val access: ChannelAccess,
    private val moderation: com.village.v2.ModerationController
) {

    /** 我的频道：全村广播 + 本组群 */
    @GetMapping("/channels")
    fun channels(): R<List<Map<String, Any?>>> {
        val me = AuthContext.get().requireDeviceMember()
        val list = channelRepo.findByVillageIdOrderByIdAsc(me.villageId)
            .filter { ch -> access.check(ch.id!!, me.id!!, me.villageId).ok }
            .map { mapOf("id" to it.id, "name" to it.name, "type" to it.type, "groupId" to it.groupId) }
        return ok(list)
    }

    @GetMapping("/channels/{id}/messages")
    fun messages(
        @PathVariable id: Long,
        @RequestParam(defaultValue = "0") beforeId: Long,
        @RequestParam(defaultValue = "50") size: Int
    ): R<List<Map<String, Any?>>> {
        val me = AuthContext.get().requireDeviceMember()
        val r = access.check(id, me.id!!, me.villageId)
        if (!r.ok) throw BizException(403, r.reason)
        return ok(chatService.history(id, beforeId, size))
    }

    /** 离线/弱网时的兜底发送通道（与 WebSocket 等价） */
    @PostMapping("/channels/{id}/messages")
    fun send(@PathVariable id: Long, @RequestBody body: Map<String, String?>): R<Map<String, Any?>> {
        val me = AuthContext.get().requireDeviceMember()
        val r = access.check(id, me.id!!, me.villageId)
        if (!r.ok) throw BizException(403, r.reason)
        if (!r.writable) throw BizException(403, r.reason.ifBlank { "该频道当前不可发言" })
        // 禁言：广播类频道按"禁言广播"，其他按"禁言全部聊天"
        val bans = moderation.activeBans(me.id!!)
        val broadcastLike = channelRepo.findById(id).orElse(null)?.type == "VILLAGE"
        val hit = bans.firstOrNull { it.kind == "禁言全部聊天" || (broadcastLike && it.kind == "禁言广播") }
        if (hit != null) throw BizException(403, "你已被限制发言（${hit.kind}，截至 ${hit.untilAt.toLocalDate()}）：${hit.reason}")
        val content = body["content"]?.trim().orEmpty()
        if (content.isBlank()) throw BizException(400, "消息不能为空")
        val m = chatService.postChannel(me.id!!, id, body["msgType"] ?: "TEXT", content)
        return ok(mapOf("id" to m.id, "ts" to m.createdAt.toString()))
    }

    /** 私聊：服务器只转发，不落库 */
    @PostMapping("/dm/{toMemberId}")
    fun dm(@PathVariable toMemberId: Long, @RequestBody body: Map<String, String?>): R<Map<String, Any?>> {
        val me = AuthContext.get().requireDeviceMember()
        val content = body["content"]?.trim().orEmpty()
        if (content.isBlank()) throw BizException(400, "消息不能为空")
        if (toMemberId == me.id) throw BizException(400, "不能给自己发消息")
        val myBans = moderation.activeBans(me.id!!)
        myBans.firstOrNull { it.kind == "禁言全部聊天" || it.kind == "禁止发起会话" }?.let {
            throw BizException(403, "你已被限制发起会话/发言（${it.kind}）：${it.reason}")
        }
        val target = memberRepo.findById(toMemberId).orElseThrow { BizException(404, "对方不存在") }
        if (target.status != "ACTIVE") throw BizException(400, "对方账号不可用")
        return ok(chatService.sendDm(me.id!!, me.nickname, toMemberId, content))
    }

    /** 在线状态查询（用于列表上的绿点/最后在线） */
    @GetMapping("/presence")
    fun presence(@RequestParam ids: String): R<Map<String, Any?>> {
        AuthContext.get().requireDeviceMember()
        val map = ids.split(",").mapNotNull { it.trim().toLongOrNull() }
            .associateWith { chatService.isOnline(it) }
        return ok(mapOf("online" to map))
    }

    @GetMapping("/presence/summary")
    fun summary(): R<Map<String, Any?>> {
        AuthContext.get().requireDeviceMember()
        return ok(mapOf("online" to chatService.onlineCount()))
    }
}
