package com.village.v2

import com.village.repo.ChatMessageRepository
import com.village.v2.model.ModAction
import com.village.v2.repo.ChatSessionRepository
import com.village.v2.repo.ModActionRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 定时巡检（每天 03:20，与缓存清理错开）
 *
 * 1. 临时群静默解散：非固定的群聊（kind=GROUP、非村级广播）连续 30 天没有新消息，
 *    自动解散并整群清除服务器缓存。固定群与村广播不受影响。
 * 2. 禁言到期：把到期的禁言置为失效（本人侧不依赖定时任务，查询时已过滤）。
 *
 * 每次解散都写一条处置记录（actor=SYSTEM），管理员在「言论管理」里能看到。
 */
@Service
class Housekeeping(
    private val sessionRepo: ChatSessionRepository,
    private val messageRepo: ChatMessageRepository,
    private val actionRepo: ModActionRepository,
    private val banRepo: com.village.v2.repo.ModBanRepository,
    @Value("\${app.temp-group-idle-days:30}") private val idleDays: Long
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(cron = "0 20 3 * * *")
    @Transactional
    fun dissolveIdleGroups() {
        val now = LocalDateTime.now()
        var n = 0
        sessionRepo.findByVillageIdOrderByIdDesc(1)
            .filter { it.kind == "GROUP" && it.locked != 1 && it.state in setOf("ACTIVE", "PENDING") }
            .forEach { sess ->
                // 注意：不能用 chatService.history(...,1)，它内部是"倒序取最近 N 条再反转取前 N 条"，
                // 拿到的是**最旧**一条，会让静默天数虚高、误解散活跃群。这里直接查最后一条。
                val last = sess.channelId
                    ?.let { messageRepo.findTop1ByChannelIdOrderByIdDesc(it) }
                    ?.createdAt
                    ?: sess.createdAt
                val quietDays = java.time.Duration.between(last, now).toDays()
                if (quietDays >= idleDays) {
                    sess.channelId?.let { messageRepo.deleteByChannel(it) }
                    sess.state = "DISSOLVED"
                    sess.closedAt = now
                    sessionRepo.save(sess)
                    actionRepo.save(
                        ModAction(
                            actorId = 0, actorName = "系统",
                            action = "DISSOLVE_IDLE_GROUP", targetType = "SESSION",
                            targetId = sess.id ?: 0L,
                            targetLabel = sess.name,
                            reason = "$idleDays 天无新聊天，自动解散并清除服务器缓存"
                        )
                    )
                    n += 1
                }
            }
        log.info("临时群巡检：解散 {} 个静默满 {} 天的群", n, idleDays)
    }

    @Scheduled(cron = "0 25 3 * * *")
    @Transactional
    fun expireBans() {
        val now = LocalDateTime.now()
        val expired = banRepo.findByActive(1).filter { !it.untilAt.isAfter(now) }
        expired.forEach { it.active = 0 }
        if (expired.isNotEmpty()) banRepo.saveAll(expired)
        log.info("禁言巡检：{} 条到期自动失效", expired.size)
    }
}
