package com.village.v2.model

import jakarta.persistence.*
import java.time.LocalDateTime

/**
 * 言论处置（禁言）
 *
 * 三种口径与客户端「言论管理」一一对应：
 *  - 禁言广播：可以在小组群与单聊发言，不能在村广播发言
 *  - 禁言全部聊天：所有聊天都不能发言，仍可查看
 *  - 禁止发起会话：不能新建单聊或拉群，别人拉他进群仍可接收
 *
 * 处置只针对言论与发言权，不因观点不同处置任何人；每次处置必须写原因，本人可见；
 * 解除后 active=0，保留记录（不物理删除）。
 */
@Entity
@Table(name = "mod_ban")
class ModBan(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var memberId: Long = 0,
    /** MUTE_BROADCAST / MUTE_ALL / NO_NEW_SESSION */
    var kind: String = "MUTE_BROADCAST",
    @Column(columnDefinition = "TEXT")
    var reason: String = "",
    var days: Int = 7,
    var startAt: LocalDateTime = LocalDateTime.now(),
    var untilAt: LocalDateTime = LocalDateTime.now(),
    var byAdminId: Long = 0,
    var byName: String = "",
    /** 1=生效中，0=已解除/已到期 */
    var active: Int = 1,
    var liftedAt: LocalDateTime? = null,
    var liftNote: String? = null
)

/**
 * 处置留痕（删消息、禁言、解除、删群）
 *
 * 与操作记录（audit_log）分开存：这里给「言论管理」页用，字段更贴近处置场景；
 * 两条记录同时写，任何一方都不可删除。
 */
@Entity
@Table(name = "mod_action")
class ModAction(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var at: LocalDateTime = LocalDateTime.now(),
    var actorId: Long = 0,
    var actorName: String = "",
    /** DELETE_MESSAGE / MUTE / UNMUTE / DISSOLVE_IDLE_GROUP */
    var action: String = "",
    var targetType: String = "",
    var targetId: Long = 0,
    var targetLabel: String = "",
    @Column(columnDefinition = "TEXT")
    var reason: String = "",
    /** 被删除消息的原文摘要（仅管理员可见，用于事后核查），最长 200 字 */
    @Column(columnDefinition = "TEXT")
    var excerpt: String? = null
)

/**
 * 超管密码重置申请：必须两名超管（发起 + 确认）才生效，单人无法重置自己
 */
@Entity
@Table(name = "admin_pass_reset")
class PassReset(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var targetAdminId: Long = 0,
    var targetName: String = "",
    var requestedBy: Long = 0,
    var requestedByName: String = "",
    var requestedAt: LocalDateTime = LocalDateTime.now(),
    var confirmedBy: Long? = null,
    var confirmedByName: String? = null,
    var confirmedAt: LocalDateTime? = null,
    /** PENDING / DONE / CANCELLED */
    var state: String = "PENDING",
    /** 重置后的临时密码哈希（BCrypt），本人下次登录必须再改 */
    var tempHash: String? = null
)
