package com.village.v2

import com.village.repo.AttachmentRepository
import com.village.repo.ChannelRepository
import com.village.repo.ChatMessageRepository
import com.village.v2.repo.AlertRepository
import com.village.v2.repo.FeedItemRepository
import com.village.v2.repo.IdeaRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 配额与缓存管理（每天 03:10 执行）
 *
 * - 群聊缓存到期清理：全村广播 90 天、其他群聊 30 天；一对一本就不落库
 * - 存储用量统计：服务器公共数据上限 2GB，超 1.6GB 提示管理员导出归档
 * - 结果写入 [AdminOpsController.storageStats]，供 /api/admin/storage 读取
 */
@Service
class QuotaService(
    private val channelRepo: ChannelRepository,
    private val messageRepo: ChatMessageRepository,
    private val attachmentRepo: AttachmentRepository,
    private val feedRepo: FeedItemRepository,
    private val ideaRepo: IdeaRepository,
    private val alertRepo: AlertRepository,
    @Value("\${app.data-limit-bytes:2147483648}") private val limitBytes: Long,
    @Value("\${app.archive-trigger-bytes:1717986918}") private val triggerBytes: Long,
    @Value("\${app.cache-broadcast-days:90}") private val broadcastDays: Long,
    @Value("\${app.cache-chat-days:30}") private val chatDays: Long
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(cron = "0 10 3 * * *")
    @Transactional
    fun purgeExpiredMessages() {
        val channels = channelRepo.findByVillageIdOrderByIdAsc(1)
        val broadcast = channels.filter { it.type == "VILLAGE" }.map { it.id!! }
        val others = channels.filter { it.type != "VILLAGE" }.map { it.id!! }
        var removed = 0
        if (broadcast.isNotEmpty()) {
            removed += messageRepo.purgeBefore(broadcast, LocalDateTime.now().minusDays(broadcastDays))
        }
        if (others.isNotEmpty()) {
            removed += messageRepo.purgeBefore(others, LocalDateTime.now().minusDays(chatDays))
        }
        log.info("缓存清理完成：删除 {} 条超期群聊消息（村广播 {} 天 / 其他 {} 天）", removed, broadcastDays, chatDays)
        refreshStats()
    }

    @Scheduled(fixedDelay = 10 * 60 * 1000L)
    fun refreshStats() {
        // 归档只是"已经导出过"，文件还在盘上，必须计入真实占用（原实现按"未归档"统计，导出后用量假性归零）
        val fileBytes = attachmentRepo.sumAllSize()
        val channels = channelRepo.findByVillageIdOrderByIdAsc(1).mapNotNull { it.id }
        val msgCount = if (channels.isEmpty()) 0 else messageRepo.countByChannelIdIn(channels)
        // 文字与结构化数据按每条约 300 字节估算，实际值以附件统计为准
        val used = fileBytes + msgCount * 300L
        val percent = if (limitBytes <= 0) 0.0 else used.toDouble() / limitBytes * 100
        AdminOpsController.storageStats = mapOf(
            "usedBytes" to used,
            "limitBytes" to limitBytes,
            "triggerBytes" to triggerBytes,
            "percent" to String.format("%.1f", percent).toDouble(),
            "fileCount" to attachmentRepo.count(),
            "messageCount" to msgCount,
            "overLimit" to (used >= limitBytes),
            "needArchive" to (used >= triggerBytes),
            "feedCount" to feedRepo.count(),
            "ideaCount" to ideaRepo.count(),
            "alertCount" to alertRepo.count(),
            "checkedAt" to LocalDateTime.now().toString()
        )
    }
}
