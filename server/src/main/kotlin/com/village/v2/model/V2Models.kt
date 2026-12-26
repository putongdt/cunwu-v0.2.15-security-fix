package com.village.v2.model

import jakarta.persistence.*
import java.time.LocalDateTime

/**
 * 组织单元树（可编辑）
 *
 * 村（VILLAGE）之下可以挂：
 *  - SECTION：片区 / 大队
 *  - GROUP：村民小组
 *  - ORG：村党支部、村民委员会、农村集体经济组织、村务监督委员会，以及其他村级组织
 * 同一成员可同时挂在多个节点（交叉任职），见 [MemberUnit]。
 */
@Entity
@Table(name = "unit_node")
class UnitNode(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var name: String = "",
    /** VILLAGE / SECTION / GROUP / ORG */
    var type: String = "GROUP",
    var parentId: Long? = null,
    var sort: Int = 0,
    /** type=ORG 时的组织类别：PARTY / AUTONOMY / ECONOMIC / SUPERVISE / OTHER */
    var orgKind: String? = null,
    /** 是否集体经济组织（涉及成员资格与股权，与村民身份不是一回事） */
    var shareholding: Int = 0,
    var createdAt: LocalDateTime = LocalDateTime.now()
)

/** 成员在某组织单元中的位置与职务；职务只到村级（post 为空表示仅位置、不带职务） */
@Entity
@Table(name = "member_unit")
class MemberUnit(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var memberId: Long = 0,
    var unitId: Long = 0,
    var post: String? = null,
    var isLeader: Int = 0,
    /** 1=在任，0=已离任（留痕，不物理删除） */
    var active: Int = 1,
    var updatedAt: LocalDateTime = LocalDateTime.now()
)

/** 村级职务目录：只有村级组织才有职务名 */
@Entity
@Table(name = "post_catalog")
class PostCatalog(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var name: String = "",
    /** VILLAGE 固定；保留字段以便将来扩展，但业务上只允许村级 */
    var level: String = "VILLAGE",
    /** 一把手类岗位只坐一人：新任命自动让原任职者卸任 */
    var exclusive: Int = 0,
    var sort: Int = 0
)

/** 按职务授权：坐到这个位置自动拥有这些权限，换人不用重新点 */
@Entity
@Table(name = "role_perm")
class RolePerm(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var post: String = "",
    var perm: String = ""
)

/** 个人授权（追加在职务权限之上，两者取并集） */
@Entity
@Table(name = "member_perm")
class MemberPerm(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var memberId: Long = 0,
    var perm: String = "",
    var grantedBy: Long = 0,
    var grantedAt: LocalDateTime = LocalDateTime.now()
)

/**
 * 村务事项（公告 / 议事 / 红白事 / 公开 合并到一个栏目，按 programme 区分）
 * 发起到撤回全程有状态，撤回不删除记录（留痕）。
 */
@Entity
@Table(name = "feed_item")
class FeedItem(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    /** 归属小组 / 片区；null=全村 */
    var unitId: Long? = null,
    var orgId: Long? = null,
    /** NOTICE / AGENDA / WEDDING / FUNERAL / PUBLIC */
    var category: String = "NOTICE",
    /** NORMAL / IMPORTANT */
    var level: String = "NORMAL",
    @Column(length = 120)
    var title: String = "",
    @Column(columnDefinition = "TEXT")
    var body: String = "",
    /** DRAFT / OPEN / CLOSED / WITHDRAWN */
    var status: String = "OPEN",
    var needVote: Int = 0,
    var startAt: LocalDateTime? = null,
    var endAt: LocalDateTime? = null,
    var createdBy: Long = 0,
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var withdrawnAt: LocalDateTime? = null,
    var withdrawReason: String? = null
)

@Entity
@Table(name = "feed_option")
class FeedOption(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var feedId: Long = 0,
    var label: String = "",
    var sort: Int = 0
)

/** 表决 + 个人意见：意见在详情页下方实名公示 */
@Entity
@Table(
    name = "feed_vote",
    uniqueConstraints = [UniqueConstraint(name = "uk_feed_member", columnNames = ["feed_id", "member_id"])]
)
class FeedVote(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var feedId: Long = 0,
    var memberId: Long = 0,
    var optionId: Long = 0,
    @Column(length = 1000)
    var opinion: String? = null,
    var createdAt: LocalDateTime = LocalDateTime.now()
)

/** 仅发表意见不表决（想说话不想选项时） */
@Entity
@Table(name = "feed_opinion")
class FeedOpinion(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var feedId: Long = 0,
    var memberId: Long = 0,
    @Column(columnDefinition = "TEXT")
    var text: String = "",
    var createdAt: LocalDateTime = LocalDateTime.now()
)

/**
 * 水电与天气提示条：催缴电费 / 停水 / 断电 / 天气预警
 * names 是点名名单（逗号分隔），客户端据此在"与我相关"里提醒
 */
@Entity
@Table(name = "alert")
class Alert(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var unitId: Long? = null,
    /** ARREARS / WATER / POWER / WEATHER */
    var kind: String = "WEATHER",
    @Column(length = 120)
    var title: String = "",
    @Column(columnDefinition = "TEXT")
    var body: String = "",
    var names: String? = null,
    var active: Int = 1,
    var updatedBy: Long = 0,
    var updatedAt: LocalDateTime = LocalDateTime.now()
)

/** 意见箱：实名、纯文本、上限 500 字（不提供匿名） */
@Entity
@Table(name = "idea")
class Idea(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var memberId: Long = 0,
    /** SUGGEST / PROBLEM / OTHER */
    var kind: String = "SUGGEST",
    @Column(columnDefinition = "TEXT")
    var text: String = "",
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var deleted: Int = 0,
    var deletedBy: Long? = null,
    var deleteReason: String? = null
)

@Entity
@Table(name = "idea_comment")
class IdeaComment(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var ideaId: Long = 0,
    var memberId: Long = 0,
    @Column(columnDefinition = "TEXT")
    var text: String = "",
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var deleted: Int = 0
)

/**
 * 删除表决：删除他人意见 / 留言、删除成员，都必须过集体表决
 * targetType: IDEA / IDEA_COMMENT / MEMBER
 * required: 应到人数（意见箱与成员删除均为 6 人：村两委 5 人 + 监委会主任）
 */
@Entity
@Table(name = "del_request")
class DelRequest(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var targetType: String = "",
    var targetId: Long = 0,
    var required: Int = 6,
    /** PENDING / PASSED / REJECTED */
    var status: String = "PENDING",
    var reason: String? = null,
    var createdBy: Long = 0,
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var closedAt: LocalDateTime? = null
)

@Entity
@Table(
    name = "del_ballot",
    uniqueConstraints = [UniqueConstraint(name = "uk_request_member", columnNames = ["request_id", "member_id"])]
)
class DelBallot(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var requestId: Long = 0,
    var memberId: Long = 0,
    /** AGREE / REJECT */
    var decision: String = "AGREE",
    var createdAt: LocalDateTime = LocalDateTime.now()
)

/** 实名与年龄变更申请：本人不能直接改，须超管同意 */
@Entity
@Table(name = "edit_request")
class EditRequest(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var memberId: Long = 0,
    /** REAL_NAME / BIRTH_YEAR */
    var field: String = "",
    var oldValue: String? = null,
    var newValue: String = "",
    var reason: String = "",
    /** PENDING / APPROVED / REJECTED */
    var status: String = "PENDING",
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var handledBy: Long? = null,
    var handledAt: LocalDateTime? = null,
    var note: String? = null
)

/** 操作记录封存申请：任何人不得删除，只能申请封存（仍可依法调取） */
@Entity
@Table(name = "seal_request")
class SealRequest(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var logFrom: Long = 0,
    var logTo: Long = 0,
    var reason: String = "",
    /** PENDING / APPROVED / REJECTED */
    var status: String = "PENDING",
    var createdBy: Long = 0,
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var handledBy: Long? = null,
    var handledAt: LocalDateTime? = null,
    /** 封存公示截止（通过后公示 7 天再封存） */
    var publicUntil: LocalDateTime? = null
)

/**
 * 会话：一对一（SESSION）与群聊（GROUP）、全村广播（VILLAGE，不可退出）
 * 发起会话/群聊需对方同意 → state=PENDING，同意后 ACTIVE。
 * 退出后本机记录删除；服务器上群聊消息按缓存策略清理。
 */
@Entity
@Table(name = "chat_session")
class ChatSession(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    /** VILLAGE / GROUP / SESSION */
    var kind: String = "SESSION",
    var name: String = "",
    var ownerId: Long = 0,
    var peerId: Long? = null,
    var unitId: Long? = null,
    /** 会话对应的消息频道（chat_message.channel_id） */
    var channelId: Long? = null,
    /** PENDING / ACTIVE / CLOSED */
    var state: String = "PENDING",
    /** 1=全员必读、不可退出（全村广播） */
    var locked: Int = 0,
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var closedAt: LocalDateTime? = null
)

@Entity
@Table(
    name = "session_member",
    uniqueConstraints = [UniqueConstraint(name = "uk_session_member", columnNames = ["session_id", "member_id"])]
)
class SessionMember(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var sessionId: Long = 0,
    var memberId: Long = 0,
    /** INVITED / JOINED / LEFT / DECLINED */
    var state: String = "JOINED",
    var joinedAt: LocalDateTime = LocalDateTime.now()
)

/** 公开栏（财务、人事、项目、救助）：等效村委门口公示栏，支持表格导入后公示 */
@Entity
@Table(name = "ledger")
class Ledger(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var orgId: Long? = null,
    /** FINANCE / PERSONNEL / PROJECT / RELIEF */
    var kind: String = "FINANCE",
    var period: String? = null,
    @Column(length = 120)
    var title: String = "",
    /** 表格行的 JSON 数组：[{项目,金额,说明}] */
    @Column(columnDefinition = "TEXT")
    var rowsJson: String = "[]",
    var published: Int = 1,
    var createdBy: Long = 0,
    var createdAt: LocalDateTime = LocalDateTime.now()
)
