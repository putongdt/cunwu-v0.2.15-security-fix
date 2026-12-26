package com.village.v2

import com.village.chat.ChatService
import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.R
import com.village.common.ok
import com.village.model.ChatMessage
import com.village.repo.ChatMessageRepository
import com.village.v2.model.ChatSession
import com.village.v2.model.ModAction
import com.village.v2.model.ModBan
import com.village.v2.repo.ChatSessionRepository
import com.village.v2.repo.ModActionRepository
import com.village.v2.repo.ModBanRepository
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*
import java.time.LocalDateTime

/**
 * 言论管理（与正式版安卓客户端 v0.2.14 的「言论管理」页一一对应）
 *
 * 边界（写死在这里，不改）：
 *  1. 只处置言论与发言权，不因观点不同处置任何人
 *  2. 每次处置必须写原因，本人登录后能看到「自己被限制了什么、到哪天、为什么」
 *  3. 删消息不删留痕：正文对全员隐藏，摘要与原因进处置记录，管理员可核查
 *  4. 本人有异议可到意见箱实名反映，由村两委 5 人 + 监委会主任共 6 人复核
 */
@RestController
@RequestMapping("/api")
class ModerationController(
    private val banRepo: ModBanRepository,
    private val actionRepo: ModActionRepository,
    private val messageRepo: ChatMessageRepository,
    private val sessionRepo: ChatSessionRepository,
    private val chatService: ChatService,
    private val channelRepo: com.village.repo.ChannelRepository,
    private val s: Support
) {

    private fun channelName(channelId: Long): String =
        channelRepo.findById(channelId).orElse(null)?.let { it.name.ifBlank { "群聊" } } ?: "群聊"

    companion object {
        const val MUTE_BROADCAST = "禁言广播"
        const val MUTE_ALL = "禁言全部聊天"
        const val NO_NEW_SESSION = "禁止发起会话"
        val KINDS = listOf(MUTE_BROADCAST, MUTE_ALL, NO_NEW_SESSION)
        val DAYS = listOf(1, 3, 7, 30)
    }

    // ---------------- 供发消息处调用：能不能说 ----------------

    /** 当前生效的禁言（自动跳过已到期的，不依赖定时任务） */
    fun activeBans(memberId: Long): List<ModBan> =
        banRepo.findByMemberIdAndActive(memberId, 1).filter { it.untilAt.isAfter(LocalDateTime.now()) }

    /** 这个人在这个会话里还能不能发言 */
    fun canSpeak(session: ChatSession, memberId: Long): Boolean {
        val bans = activeBans(memberId)
        if (bans.any { it.kind == MUTE_ALL }) return false
        if (session.locked == 1 && bans.any { it.kind == MUTE_BROADCAST }) return false
        return true
    }

    /** 能不能发起新会话（单聊或拉群） */
    fun canStartSession(memberId: Long): Boolean =
        activeBans(memberId).none { it.kind == NO_NEW_SESSION }

    private fun banTip(b: ModBan): String =
        "你已被管理员限制发言（${b.kind}），截至 ${b.untilAt.toLocalDate()}。原因：${b.reason}。有异议可到意见箱实名反映。"

    private fun record(action: String, targetType: String, targetId: Long, label: String, reason: String, excerpt: String? = null) {
        val a = AuthContext.get().admin
        actionRepo.save(
            ModAction(
                actorId = a?.id ?: 0, actorName = a?.displayName ?: "管理员",
                action = action, targetType = targetType, targetId = targetId,
                targetLabel = label, reason = reason, excerpt = excerpt
            )
        )
    }

    // ---------------- 我的受限状态（成员侧） ----------------

    @GetMapping("/me/moderation")
    fun mine(): R<Map<String, Any?>> {
        val me = AuthContext.get().requireMember().id!!
        val bans = activeBans(me)
        return ok(
            mapOf(
                "bans" to bans.map {
                    mapOf(
                        "id" to it.id, "kind" to it.kind, "reason" to it.reason,
                        "until" to it.untilAt.toLocalDate().toString(),
                        "tip" to banTip(it)
                    )
                },
                "canSpeakBroadcast" to bans.none { it.kind == MUTE_ALL || it.kind == MUTE_BROADCAST },
                "canSpeakAny" to bans.none { it.kind == MUTE_ALL },
                "canStartSession" to bans.none { it.kind == NO_NEW_SESSION },
                "policy" to mapOf(
                    "kinds" to KINDS,
                    "days" to DAYS,
                    "boundary" to "只处置言论与发言权，不因观点不同处置任何人；每次处置必须写原因，本人可见；删消息不删留痕。"
                )
            )
        )
    }

    // ---------------- 管理员：禁言 ----------------

    @GetMapping("/admin/bans")
    fun list(): R<List<Map<String, Any?>>> {
        AuthContext.get().requireAdmin()
        val now = LocalDateTime.now()
        return ok(banRepo.findByVillageIdOrderByIdDesc(1).map {
            mapOf(
                "id" to it.id,
                "memberId" to it.memberId,
                "member" to s.nameOf(it.memberId),
                "unit" to s.unitPath(s.homeUnit(it.memberId)?.unitId),
                "kind" to it.kind,
                "reason" to it.reason,
                "days" to it.days,
                "from" to it.startAt.toLocalDate().toString(),
                "until" to it.untilAt.toLocalDate().toString(),
                "by" to it.byName,
                "active" to (it.active == 1 && it.untilAt.isAfter(now)),
                "liftedAt" to it.liftedAt?.toString(),
                "liftNote" to it.liftNote
            )
        })
    }

    @PostMapping("/admin/bans")
    @Transactional
    fun ban(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val admin = AuthContext.get().requireAdmin()
        val memberId = (body["memberId"] as? Number)?.toLong() ?: throw BizException(400, "请选择成员")
        val kind = (body["kind"] as? String) ?: MUTE_BROADCAST
        if (kind !in KINDS) throw BizException(400, "处置类型只能是：${KINDS.joinToString("、")}")
        val reason = (body["reason"] as? String)?.trim().orEmpty()
        if (reason.length < 4) throw BizException(400, "必须写清原因（至少 4 个字），本人会看到")
        val days = (body["days"] as? Number)?.toInt() ?: 7
        if (days !in DAYS) throw BizException(400, "期限只能是 ${DAYS.joinToString("、")} 天")
        s.member(memberId) ?: throw BizException(404, "成员不存在")

        val now = LocalDateTime.now()
        val b = banRepo.save(
            ModBan(
                memberId = memberId, kind = kind, reason = reason, days = days,
                startAt = now, untilAt = now.plusDays(days.toLong()),
                byAdminId = admin.id ?: 0, byName = admin.displayName
            )
        )
        record("MUTE", "MEMBER", memberId, "${s.nameOf(memberId)} · $kind", reason)
        s.log("言论管理", "MEMBER", memberId, "$kind（$days 天）：$reason")
        return ok(mapOf("id" to b.id, "tip" to banTip(b)))
    }

    @DeleteMapping("/admin/bans/{id}")
    @Transactional
    fun lift(
        @PathVariable id: Long,
        @RequestBody(required = false) body: Map<String, Any?>?
    ): R<Map<String, Any?>> {
        val admin = AuthContext.get().requireAdmin()
        val b = banRepo.findById(id).orElseThrow { BizException(404, "限制不存在或已解除") }
        if (b.active == 0) return ok(mapOf("msg" to "已经解除过了"))
        b.active = 0
        b.liftedAt = LocalDateTime.now()
        b.liftNote = (body?.get("note") as? String)?.ifBlank { "经核实后解除" } ?: "经核实后解除"
        banRepo.save(b)
        record("UNMUTE", "MEMBER", b.memberId, "${s.nameOf(b.memberId)} · ${b.kind}", b.liftNote!!)
        s.log("解除限制", "MEMBER", b.memberId, b.kind)
        return ok(mapOf("msg" to "已解除"))
    }

    // ---------------- 管理员：删除具体某条消息 ----------------

    /**
     * 删除某条消息（村广播与任意群聊都适用）
     * 正文被替换为「已删除」占位，摘要与原因写入处置记录，原始内容不再对成员下发。
     */
    @PostMapping("/admin/messages/{messageId}/delete")
    @Transactional
    fun deleteMessage(@PathVariable messageId: Long, @RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val admin = AuthContext.get().requireAdmin()
        val reason = (body["reason"] as? String)?.trim().orEmpty()
        if (reason.length < 4) throw BizException(400, "必须写清原因（至少 4 个字）")
        val m: ChatMessage = messageRepo.findById(messageId).orElseThrow { BizException(404, "消息不存在") }
        val channelName = channelName(m.channelId)
        val sender = s.nameOf(m.senderId)
        val excerpt = m.content.take(200)
        m.deleted = 1
        m.deletedReason = reason
        m.deletedBy = admin.displayName
        m.deletedAt = LocalDateTime.now()
        // 正文清空，避免被任何接口再次取出
        m.content = ""
        messageRepo.save(m)
        record("DELETE_MESSAGE", "MESSAGE", m.id ?: 0, "$sender · $channelName", reason, excerpt)
        s.log("删除消息", "MESSAGE", m.id, "$sender · $channelName：$reason")
        return ok(mapOf("msg" to "已删除该消息并留痕"))
    }

    @GetMapping("/admin/mod-actions")
    fun actions(): R<List<Map<String, Any?>>> {
        AuthContext.get().requireAdmin()
        return ok(actionRepo.findTop100ByVillageIdOrderByIdDesc(1).map {
            mapOf(
                "id" to it.id, "at" to it.at.toString(), "actor" to it.actorName,
                "action" to it.action, "target" to it.targetLabel, "reason" to it.reason,
                "excerpt" to it.excerpt
            )
        })
    }

    // ---------------- 管理员：手动解散群（静默解散由 Housekeeping 自动做） ----------------

    @PostMapping("/admin/sessions/{id}/dissolve")
    @Transactional
    fun dissolve(@PathVariable id: Long, @RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val admin = AuthContext.get().requireAdmin()
        val sess = sessionRepo.findById(id).orElseThrow { BizException(404, "会话不存在") }
        if (sess.locked == 1) throw BizException(400, "全村广播不可解散")
        if (sess.state == "DISSOLVED") return ok(mapOf("msg" to "已经解散过了"))
        val reason = (body["reason"] as? String)?.trim().orEmpty().ifBlank { "管理员手动解散" }
        sess.channelId?.let { messageRepo.deleteByChannel(it) }
        sess.state = "DISSOLVED"
        sess.closedAt = LocalDateTime.now()
        sessionRepo.save(sess)
        record("DISSOLVE_GROUP", "SESSION", id, sess.name, reason)
        s.log("解散群聊", "SESSION", id, reason)
        return ok(mapOf("msg" to "已解散并清除服务器缓存"))
    }
}

