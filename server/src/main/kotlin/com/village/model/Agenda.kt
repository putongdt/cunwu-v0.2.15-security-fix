package com.village.model

import jakarta.persistence.*
import java.time.LocalDateTime

/**
 * 议题。结果仅具参考价值，不具行政效力，
 * disclaimer 字段在每张议题与结果页固定返回。
 */
@Entity
@Table(name = "agenda")
class Agenda(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    /** 议题归属组织：2=村委会（村务事项） 3=集体经济组织（集体资产事项） */
    var orgId: Long? = null,
    @Column(length = 120)
    var title: String = "",
    @Column(columnDefinition = "TEXT")
    var content: String = "",
    /** GENERAL / ASSET / RULE / EVENT / BUDGET */
    var category: String = "GENERAL",
    /** 表决权池：VILLAGER 全村18岁以上 / ORG_MEMBER 本组织成员(股东) / REPRESENTATIVE 代表 */
    var voterScope: String = "VILLAGER",
    var createdBy: Long = 0,
    var startAt: LocalDateTime = LocalDateTime.now(),
    var endAt: LocalDateTime = LocalDateTime.now().plusDays(7),
    /** DRAFT / OPEN / CLOSED */
    var status: String = "OPEN",
    var disclaimer: String = "本次表决为协商性意见收集，不构成村民会议或村民代表会议决议，不作为村务决策的法定依据。",
    var createdAt: LocalDateTime = LocalDateTime.now()
)

@Entity
@Table(name = "agenda_option")
class AgendaOption(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var agendaId: Long = 0,
    var label: String = "",
    var sort: Int = 0
)

@Entity
@Table(
    name = "vote",
    uniqueConstraints = [UniqueConstraint(name = "uk_agenda_member", columnNames = ["agenda_id", "member_id"])]
)
class Vote(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var agendaId: Long = 0,
    var memberId: Long = 0,
    var optionId: Long = 0,
    var deviceId: String? = null,
    var ip: String? = null,
    var createdAt: LocalDateTime = LocalDateTime.now()
)
