package com.village.model

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 组织：村党组织 / 村民委员会 / 农村集体经济组织 / 村务监督委员会。
 * 四类组织共存，职能独立，人员交叉任职。
 */
@Entity
@Table(name = "org")
class Org(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    /** PARTY / VC / COLLECTIVE / SUPERVISE */
    var code: String = "",
    var name: String = "",
    /** PARTY / AUTONOMY / ECONOMIC / SUPERVISE */
    var orgType: String = "",
    var legalPersonId: Long? = null,
    var foundedAt: LocalDate? = null,
    var status: String = "ACTIVE"
)

/**
 * 任职关系。同一自然人可有多条（交叉任职），
 * 集体经济组织的成员资格与股权在此单独记录，与"村民"身份不等价。
 */
@Entity
@Table(name = "org_member")
class OrgMember(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var orgId: Long = 0,
    var memberId: Long = 0,
    var post: String = "",
    var isLeader: Int = 0,
    var isShareholder: Int = 0,
    var memberNo: String? = null,
    var shareCount: BigDecimal? = null,
    var termStart: LocalDate? = null,
    var termEnd: LocalDate? = null,
    var status: String = "ACTIVE"
)

/** 财务公开：按组织分账，绝不混账 */
@Entity
@Table(name = "finance_item")
class FinanceItem(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var orgId: Long = 0,
    var period: String = "",
    /** INCOME / EXPENSE / BALANCE */
    var kind: String = "INCOME",
    var category: String? = null,
    var amount: BigDecimal = BigDecimal.ZERO,
    var summary: String? = null,
    var attachmentId: Long? = null,
    var published: Int = 1,
    var createdBy: Long = 0,
    var createdAt: LocalDateTime = LocalDateTime.now()
)

/** 村民小组。注册时选组，审核员按组授权，公告/频道也按组归属。 */
@Entity
@Table(name = "vgroup")
class VGroup(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var name: String = "",
    var sort: Int = 0
)
