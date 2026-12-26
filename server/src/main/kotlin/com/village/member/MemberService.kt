package com.village.member

import com.village.common.BizException
import com.village.model.AdminUser
import com.village.model.AuditGrantLog
import com.village.model.AuditLog
import com.village.model.Member
import com.village.repo.AuditGrantLogRepository
import com.village.repo.AuditLogRepository
import com.village.repo.DeviceRepository
import com.village.repo.MemberRepository
import com.village.repo.VGroupRepository
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 审核操作者抽象：既可以是 App 内被授权的审核员，也可以是 PC 后台管理员。
 * 超级管理员 scope 视为 ALL。
 */
data class Operator(
    val id: Long?,
    val actorType: String,          // MEMBER / ADMIN
    val scope: String?,             // ALL / GROUP
    val groups: Set<Long>,
    val label: String
) {
    fun canAudit(groupId: Long?): Boolean {
        if (scope == "ALL") return true
        if (groupId == null) return false
        return groups.contains(groupId)
    }

    companion object {
        fun of(m: Member) = Operator(
            id = m.id, actorType = "MEMBER", scope = m.auditorScope,
            groups = m.auditorGroups?.split(",")?.mapNotNull { it.trim().toLongOrNull() }?.toSet() ?: emptySet(),
            label = m.realName
        )

        fun of(a: AdminUser) = Operator(
            id = a.id, actorType = "ADMIN", scope = "ALL", groups = emptySet(), label = a.displayName
        )
    }
}

data class GrantReq(val scope: String = "GROUP", val groups: List<Long> = emptyList())

@Service
class MemberService(
    private val memberRepo: MemberRepository,
    private val deviceRepo: DeviceRepository,
    private val grantLogRepo: AuditGrantLogRepository,
    private val auditLogRepo: AuditLogRepository,
    private val groupRepo: VGroupRepository,
    private val memberUnitRepo: com.village.v2.repo.MemberUnitRepository
) {

    fun groupName(id: Long?): String =
        id?.let { groupRepo.findById(it).orElse(null)?.name } ?: "-"

    fun toCard(m: Member, fullName: Boolean = false): Map<String, Any?> = mapOf(
        "id" to m.id,
        "nickname" to m.nickname,
        "realName" to m.realName,
        "phoneMasked" to maskPhone(m.phone),
        "birthYear" to m.birthYear,
        "age" to (LocalDateTime.now().year - m.birthYear),
        "gender" to m.gender,
        "groupId" to m.groupId,
        "groupName" to groupName(m.groupId),
        "socialAccount" to m.socialAccount,
        "email" to m.email,
        "intro" to m.intro,
        "avatarUrl" to m.avatarUrl,
        "status" to m.status,
        "verifyMethod" to m.verifyMethod,
        "verifiedAt" to m.verifiedAt?.toString(),
        "isAuditor" to (m.isAuditor == 1),
        "auditorScope" to m.auditorScope,
        "auditorGroups" to m.auditorGroups,
        "createdAt" to m.createdAt.toString()
    )

    // ---------------- 待审核 ----------------

    fun pendingMembers(op: Operator): List<Map<String, Any?>> =
        memberRepo.findByStatusOrderByIdAsc("PENDING", PageRequest.of(0, 200)).content
            .filter { op.canAudit(it.groupId) }
            .map { toCard(it) }

    /** 待激活设备（老成员换机/重装） */
    fun pendingDevices(op: Operator): List<Map<String, Any?>> =
        deviceRepo.findAll()
            .filter { it.revoked == 1 }
            .mapNotNull { d ->
                val m = memberRepo.findById(d.memberId).orElse(null) ?: return@mapNotNull null
                if (m.status != "ACTIVE") return@mapNotNull null
                if (!op.canAudit(m.groupId)) return@mapNotNull null
                mapOf(
                    "memberId" to m.id,
                    "nickname" to m.nickname,
                    "realName" to m.realName,
                    "phoneMasked" to maskPhone(m.phone),
                    "groupName" to groupName(m.groupId),
                    "deviceId" to d.deviceId,
                    "deviceName" to d.deviceName,
                    "appliedAt" to d.boundAt.toString(),
                    "reason" to d.revokeReason
                )
            }

    @Transactional
    fun approve(memberId: Long, method: String, op: Operator): Map<String, Any?> {
        val m = memberRepo.findById(memberId).orElseThrow { BizException(404, "成员不存在") }
        if (!op.canAudit(m.groupId)) throw BizException(403, "该成员不在你的审核范围内")
        if (m.status == "ACTIVE") return mapOf("msg" to "该成员已通过审核")
        // 先落位、再开通：没有放进架构的注册申请不允许通过，避免"有名册没组织"
        val place = memberUnitRepo.findByMemberIdAndActive(m.id!!, 1)
        if (place.isEmpty()) throw BizException(400, "请先把该成员放入组织架构，再通过")

        m.status = "ACTIVE"
        m.groupId = place.first().unitId
        m.verifyMethod = method
        m.verifiedBy = op.id
        m.verifiedAt = LocalDateTime.now()
        m.rejectReason = null
        memberRepo.save(m)

        deviceRepo.findAll().filter { it.memberId == m.id && it.revoked == 1 }.forEach {
            it.revoked = 0
            it.boundAt = LocalDateTime.now()
            deviceRepo.save(it)
        }
        log(op, "APPROVE_MEMBER", "通过 ${m.realName}（${groupName(m.groupId)}）的注册，核验方式：$method")
        return mapOf("msg" to "已通过")
    }

    @Transactional
    fun reject(memberId: Long, reason: String, op: Operator): Map<String, Any?> {
        val m = memberRepo.findById(memberId).orElseThrow { BizException(404, "成员不存在") }
        if (!op.canAudit(m.groupId)) throw BizException(403, "该成员不在你的审核范围内")
        m.status = "DISABLED"
        m.rejectReason = reason
        memberRepo.save(m)
        log(op, "REJECT_MEMBER", "驳回 ${m.realName}：$reason")
        return mapOf("msg" to "已驳回")
    }

    @Transactional
    fun activateDevice(deviceId: String, op: Operator): Map<String, Any?> {
        val d = deviceRepo.findByDeviceId(deviceId) ?: throw BizException(404, "设备不存在")
        val m = memberRepo.findById(d.memberId).orElseThrow { BizException(404, "成员不存在") }
        if (!op.canAudit(m.groupId)) throw BizException(403, "不在你的审核范围内")
        d.revoked = 0
        d.boundAt = LocalDateTime.now()
        deviceRepo.save(d)
        log(op, "ACTIVATE_DEVICE", "为 ${m.realName} 激活新设备 ${d.deviceName ?: d.deviceId}")
        return mapOf("msg" to "已激活")
    }

    @Transactional
    fun disable(memberId: Long, op: Operator): Map<String, Any?> {
        val m = memberRepo.findById(memberId).orElseThrow { BizException(404, "成员不存在") }
        m.status = "DISABLED"
        memberRepo.save(m)
        deviceRepo.findByMemberIdAndRevoked(memberId, 0).forEach {
            it.revoked = 2
            it.revokeReason = "账号被停用"
            deviceRepo.save(it)
        }
        log(op, "DISABLE_MEMBER", "停用 ${m.realName}")
        return mapOf("msg" to "已停用")
    }

    // ---------------- 审核员授权（超级管理员） ----------------

    @Transactional
    fun grantAuditor(memberId: Long, req: GrantReq, op: Operator): Map<String, Any?> {
        val m = memberRepo.findById(memberId).orElseThrow { BizException(404, "成员不存在") }
        if (m.status != "ACTIVE") throw BizException(400, "该成员尚未通过审核，不能授权")
        if (req.scope !in listOf("ALL", "GROUP")) throw BizException(400, "授权范围不正确")
        if (req.scope == "GROUP" && req.groups.isEmpty()) throw BizException(400, "请选择授权的村民小组")

        m.isAuditor = 1
        m.auditorScope = req.scope
        m.auditorGroups = if (req.scope == "ALL") null else req.groups.joinToString(",")
        memberRepo.save(m)

        grantLogRepo.save(
            AuditGrantLog(
                memberId = memberId, action = "GRANT", scope = req.scope,
                groups = m.auditorGroups, operatorId = op.id ?: 0
            )
        )
        val names = if (req.scope == "ALL") "全村" else req.groups.joinToString("、") { groupName(it) }
        log(op, "GRANT_AUDITOR", "授予 ${m.realName} 审核权限（范围：$names）")
        return mapOf("msg" to "已授权")
    }

    @Transactional
    fun revokeAuditor(memberId: Long, op: Operator): Map<String, Any?> {
        val m = memberRepo.findById(memberId).orElseThrow { BizException(404, "成员不存在") }
        m.isAuditor = 0
        m.auditorScope = null
        m.auditorGroups = null
        memberRepo.save(m)
        grantLogRepo.save(AuditGrantLog(memberId = memberId, action = "REVOKE", operatorId = op.id ?: 0))
        log(op, "REVOKE_AUDITOR", "收回 ${m.realName} 的审核权限")
        return mapOf("msg" to "已收回")
    }

    fun auditors(): List<Map<String, Any?>> =
        memberRepo.findByIsAuditor(1).map { toCard(it) }

    fun grantLogs(memberId: Long): List<Map<String, Any?>> =
        grantLogRepo.findByMemberIdOrderByIdDesc(memberId).map {
            mapOf(
                "action" to it.action, "scope" to it.scope, "groups" to it.groups,
                "operatorId" to it.operatorId, "createdAt" to it.createdAt.toString()
            )
        }

    // ---------------- 检索与统计 ----------------

    fun search(status: String?, kw: String?): List<Map<String, Any?>> {
        val all = memberRepo.findAll()
        return all.asSequence()
            .filter { status.isNullOrBlank() || it.status == status }
            .filter { kw.isNullOrBlank() || it.nickname.contains(kw) || it.realName.contains(kw) || it.phone.contains(kw) }
            .sortedByDescending { it.id }
            .take(300)
            .map { toCard(it) }
            .toList()
    }

    fun stats(): Map<String, Any?> = mapOf(
        "total" to memberRepo.count(),
        "active" to memberRepo.countByStatus("ACTIVE"),
        "pending" to memberRepo.countByStatus("PENDING"),
        "disabled" to memberRepo.countByStatus("DISABLED"),
        "auditors" to memberRepo.findByIsAuditor(1).size
    )

    fun maskPhone(p: String): String =
        if (p.length >= 7) p.substring(0, 3) + "****" + p.substring(p.length - 4) else p

    private fun log(op: Operator, action: String, detail: String) {
        auditLogRepo.save(
            AuditLog(
                actorId = op.id, actorType = op.actorType, action = action,
                targetType = "MEMBER", detail = detail
            )
        )
    }
}
