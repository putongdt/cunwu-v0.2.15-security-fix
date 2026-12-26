package com.village.chat

import com.village.repo.ChannelRepository
import com.village.v2.repo.ChatSessionRepository
import com.village.v2.repo.SessionMemberRepository
import org.springframework.stereotype.Component

/**
 * 频道访问控制（2026-12-27 新增）
 *
 * 之前的 /api/channels/{id}/messages 只要登录就能读写任意频道；WebSocket 的 CHAT 也能往任意 channelId 发。
 * 这里统一收口，规则：
 *  - VILLAGE 类型频道（全村广播）：本村所有成员可读；发消息还要过禁言检查
 *  - 其他频道：必须是某个会话（chat_session）的频道，且调用者是该会话 JOINED 成员
 *  - 会话已 CLOSED / DISSOLVED：可读历史（管理员与成员），不可再写
 */
@Component
class ChannelAccess(
    private val channelRepo: ChannelRepository,
    private val sessionRepo: ChatSessionRepository,
    private val sessionMemberRepo: SessionMemberRepository
) {

    data class Result(val ok: Boolean, val writable: Boolean, val sessionId: Long? = null, val reason: String = "")

    fun check(channelId: Long, memberId: Long, villageId: Long = 1): Result {
        val ch = channelRepo.findById(channelId).orElse(null)
            ?: return Result(false, false, null, "频道不存在")
        if (ch.villageId != villageId) return Result(false, false, null, "频道不属于本村")
        if (ch.type == "VILLAGE") {
            return Result(true, true, sessionRepo.findByChannelId(channelId)?.id, "")
        }
        val sess = sessionRepo.findByChannelId(channelId)
            ?: return Result(false, false, null, "频道没有对应的会话，不能访问")
        if (sess.locked == 1) return Result(true, true, sess.id, "")
        val sm = sessionMemberRepo.findBySessionIdAndMemberId(sess.id!!, memberId)
            ?: return Result(false, false, sess.id, "你不在这个会话里，不能查看或发言")
        if (sm.state != "JOINED") return Result(false, false, sess.id, "你尚未同意加入这个会话")
        if (sess.state == "DISSOLVED") return Result(true, false, sess.id, "该群已解散，只能查看历史")
        if (sess.state == "CLOSED") return Result(true, false, sess.id, "该群已关闭，只能查看历史")
        if (sess.state != "ACTIVE") return Result(true, false, sess.id, "会话还未建立，不能发言")
        return Result(true, true, sess.id, "")
    }
}
