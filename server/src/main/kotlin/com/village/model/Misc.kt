package com.village.model

import jakarta.persistence.*
import java.time.LocalDate
import java.time.LocalDateTime

@Entity
@Table(name = "archive_batch")
class ArchiveBatch(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    /** 按组织分卷归档，审计时不混档 */
    var orgId: Long? = null,
    var batchNo: String = "",
    var fromTime: LocalDateTime = LocalDateTime.now().minusYears(1),
    var toTime: LocalDateTime = LocalDateTime.now(),
    var fileCount: Int = 0,
    var sizeBytes: Long = 0,
    var checksum: String? = null,
    /** EXPORTED / VERIFIED / PURGED */
    var status: String = "EXPORTED",
    var exportedBy: Long = 0,
    var exportedAt: LocalDateTime = LocalDateTime.now(),
    var purgeAt: LocalDateTime? = null
)

@Entity
@Table(name = "audit_log")
class AuditLog(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var actorId: Long? = null,
    /** MEMBER / ADMIN / SYSTEM */
    var actorType: String = "MEMBER",
    /** 以哪个组织身份办理（交叉任职时区分责任） */
    var actingOrgId: Long? = null,
    var actingPost: String? = null,
    var action: String = "",
    var targetType: String? = null,
    var targetId: Long? = null,
    @Column(length = 1000)
    var detail: String? = null,
    var ip: String? = null,
    var createdAt: LocalDateTime = LocalDateTime.now()
)

@Entity
@Table(name = "application")
class Application(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var memberId: Long = 0,
    var type: String = "",
    @Column(columnDefinition = "TEXT")
    var formJson: String = "{}",
    var status: String = "SUBMITTED",
    var assigneeId: Long? = null,
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var doneAt: LocalDateTime? = null,
    var remark: String? = null
)

@Entity
@Table(name = "event_report")
class EventReport(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var memberId: Long = 0,
    /** WEDDING / FUNERAL */
    var eventType: String = "",
    var eventDate: LocalDate = LocalDate.now(),
    var place: String? = null,
    var tables: Int? = null,
    var standard: String? = null,
    var status: String = "SUBMITTED",
    var reviewerId: Long? = null,
    var reviewNote: String? = null,
    var createdAt: LocalDateTime = LocalDateTime.now()
)

@Entity
@Table(name = "population_event")
class PopulationEvent(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var memberId: Long? = null,
    var type: String = "",
    var personName: String = "",
    var happenDate: LocalDate = LocalDate.now(),
    var note: String? = null,
    var reporterId: Long = 0,
    var createdAt: LocalDateTime = LocalDateTime.now()
)
