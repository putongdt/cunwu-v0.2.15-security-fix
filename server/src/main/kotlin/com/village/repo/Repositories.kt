package com.village.repo

import com.village.model.*
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface VGroupRepository : JpaRepository<VGroup, Long> {
    fun findAllByOrderBySortAsc(): List<VGroup>
}

interface MemberRepository : JpaRepository<Member, Long> {
    fun findByPhone(phone: String): Member?
    fun existsByPhone(phone: String): Boolean
    fun findByStatusOrderByIdAsc(status: String, pageable: Pageable): Page<Member>
    fun countByStatus(status: String): Long
    fun findByIsAuditor(isAuditor: Int): List<Member>
}

interface DeviceRepository : JpaRepository<Device, Long> {
    fun findByTokenHashAndRevoked(tokenHash: String, revoked: Int): Device?
    fun findByDeviceId(deviceId: String): Device?
    fun findByMemberIdAndRevoked(memberId: Long, revoked: Int): List<Device>
}

interface MigrateCodeRepository : JpaRepository<MigrateCode, Long> {
    fun findTopByMemberIdAndUsedOrderByIdDesc(memberId: Long, used: Int): MigrateCode?
}

interface AdminUserRepository : JpaRepository<AdminUser, Long> {
    fun findByUsername(username: String): AdminUser?
}

interface AuditGrantLogRepository : JpaRepository<AuditGrantLog, Long> {
    fun findByMemberIdOrderByIdDesc(memberId: Long): List<AuditGrantLog>
}

interface NoticeRepository : JpaRepository<Notice, Long> {
    fun findByVillageIdOrderByPublishedAtDesc(villageId: Long, pageable: Pageable): Page<Notice>
}

interface NoticeReadRepository : JpaRepository<NoticeRead, Long> {
    fun existsByNoticeIdAndMemberId(noticeId: Long, memberId: Long): Boolean
    fun countByNoticeId(noticeId: Long): Long
}

interface AttachmentRepository : JpaRepository<Attachment, Long> {
    @Query("select coalesce(sum(a.fileSize),0) from Attachment a where a.archiveBatchId is null")
    fun sumActiveSize(): Long

    @Query("select count(a) from Attachment a where a.archiveBatchId is null")
    fun countActive(): Long

    /** 真实占用：所有附件都算（归档只代表"已导出"，文件还在盘上） */
    @Query("select coalesce(sum(a.fileSize),0) from Attachment a")
    fun sumAllSize(): Long

    fun findByArchiveBatchId(archiveBatchId: Long): List<Attachment>
    fun findByBizTypeAndBizIdOrderByIdDesc(bizType: String, bizId: Long): List<Attachment>

    fun findByArchiveBatchIdIsNull(): List<Attachment>
    fun findByBizTypeAndBizId(bizType: String, bizId: Long): List<Attachment>
}

interface ChannelRepository : JpaRepository<Channel, Long> {
    fun findByVillageIdOrderByIdAsc(villageId: Long): List<Channel>
    fun findByGroupId(groupId: Long): List<Channel>
}

interface ChatMessageRepository : JpaRepository<ChatMessage, Long> {
    fun findTop50ByChannelIdAndIdLessThanOrderByIdDesc(channelId: Long, beforeId: Long): List<ChatMessage>
    fun findTop50ByChannelIdOrderByIdDesc(channelId: Long): List<ChatMessage>

    /** 缓存到期清理：村广播 90 天、其他群聊 30 天（单聊不落库，无需清理） */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("delete from ChatMessage m where m.createdAt < :before and m.channelId in :channelIds")
    fun purgeBefore(channelIds: List<Long>, before: java.time.LocalDateTime): Int

    fun countByChannelIdIn(channelIds: List<Long>): Long

    fun findFirstByOrderByIdAsc(): ChatMessage?

    /** 取频道最后一条消息：静默解散判断用（不能用 history，它返回的是最旧一条） */
    fun findTop1ByChannelIdOrderByIdDesc(channelId: Long): ChatMessage?

    /** 解散群：整群清缓存（服务器不再保留任何该群消息） */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("delete from ChatMessage m where m.channelId = :channelId")
    fun deleteByChannel(channelId: Long): Int
}

interface AgendaRepository : JpaRepository<Agenda, Long> {
    fun findByVillageIdOrderByIdDesc(villageId: Long): List<Agenda>
}

interface AgendaOptionRepository : JpaRepository<AgendaOption, Long> {
    fun findByAgendaIdOrderBySortAsc(agendaId: Long): List<AgendaOption>
}

interface VoteRepository : JpaRepository<Vote, Long> {
    fun existsByAgendaIdAndMemberId(agendaId: Long, memberId: Long): Boolean
    fun findByAgendaIdAndMemberId(agendaId: Long, memberId: Long): Vote?
    fun countByAgendaId(agendaId: Long): Long
    @Query("select v.optionId, count(v) from Vote v where v.agendaId = :agendaId group by v.optionId")
    fun countGroupByOption(agendaId: Long): List<Array<Any>>
}

interface ArchiveBatchRepository : JpaRepository<ArchiveBatch, Long> {
    fun findAllByOrderByIdDesc(): List<ArchiveBatch>
}

interface AuditLogRepository : JpaRepository<AuditLog, Long> {
    fun findAllByOrderByIdDesc(pageable: org.springframework.data.domain.Pageable):
        org.springframework.data.domain.Page<AuditLog>
    fun findByActorIdOrderByIdDesc(actorId: Long, pageable: org.springframework.data.domain.Pageable):
        org.springframework.data.domain.Page<AuditLog>

    fun saveAndFlush(log: AuditLog): AuditLog
}

interface ApplicationRepository : JpaRepository<Application, Long> {
    fun findByMemberIdOrderByIdDesc(memberId: Long): List<Application>
}

interface EventReportRepository : JpaRepository<EventReport, Long> {
    fun findByVillageIdOrderByIdDesc(villageId: Long): List<EventReport>
}

interface PopulationEventRepository : JpaRepository<PopulationEvent, Long>

interface OrgRepository : JpaRepository<Org, Long> {
    fun findByVillageIdOrderByIdAsc(villageId: Long): List<Org>
    fun findByCode(code: String): Org?
}

interface OrgMemberRepository : JpaRepository<OrgMember, Long> {
    fun findByMemberIdAndStatus(memberId: Long, status: String): List<OrgMember>
    fun findByOrgIdAndStatus(orgId: Long, status: String): List<OrgMember>
    fun existsByOrgIdAndMemberId(orgId: Long, memberId: Long): Boolean
    fun countByOrgIdAndStatus(orgId: Long, status: String): Long
}

interface FinanceItemRepository : JpaRepository<FinanceItem, Long> {
    fun findByOrgIdAndPublishedOrderByIdDesc(orgId: Long, published: Int): List<FinanceItem>
    fun findByPublishedOrderByIdDesc(published: Int): List<FinanceItem>
}
