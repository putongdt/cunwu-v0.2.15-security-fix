package com.village.model

import jakarta.persistence.*
import java.time.LocalDateTime

/** 成员档案。注意：全表无身份证号字段，实名仅以「已核验」+ 审核留痕体现 */
@Entity
@Table(
    name = "member",
    uniqueConstraints = [UniqueConstraint(name = "uk_member_phone", columnNames = ["phone"])]
)
class Member(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var groupId: Long? = null,
    var householdId: Long? = null,

    var nickname: String = "",
    var realName: String = "",
    var phone: String = "",
    var birthYear: Int = 1970,
    var gender: Int = 0,
    var socialAccount: String? = null,
    var email: String? = null,
    var avatarUrl: String? = null,
    var intro: String? = null,

    /** PENDING / ACTIVE / DISABLED */
    var status: String = "PENDING",
    /** MANUAL(当面) / PHONE(电话) */
    var verifyMethod: String? = null,
    var verifiedBy: Long? = null,
    var verifiedAt: LocalDateTime? = null,
    var rejectReason: String? = null,

    /** 审核员授权：0 普通成员，1 审核员 */
    var isAuditor: Int = 0,
    /** ALL 全村 / GROUP 指定组 */
    var auditorScope: String? = null,
    var auditorGroups: String? = null,

    var createdAt: LocalDateTime = LocalDateTime.now(),
    var updatedAt: LocalDateTime = LocalDateTime.now()
) {
    /** 是否属于某个组的可审核范围 */
    fun canAuditGroup(gid: Long?): Boolean {
        if (isAuditor != 1) return false
        if (auditorScope == "ALL") return true
        if (gid == null) return false
        val list = auditorGroups?.split(",")?.mapNotNull { it.trim().toLongOrNull() } ?: return false
        return list.contains(gid)
    }
}

@Entity
@Table(name = "audit_grant_log")
class AuditGrantLog(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var memberId: Long = 0,
    /** GRANT / REVOKE */
    var action: String = "GRANT",
    var scope: String? = null,
    var groups: String? = null,
    var operatorId: Long = 0,
    var createdAt: LocalDateTime = LocalDateTime.now()
)
