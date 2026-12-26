package com.village.v2

import com.village.common.AuthContext
import com.village.model.AuditLog
import com.village.model.Member
import com.village.repo.AuditLogRepository
import com.village.repo.MemberRepository
import com.village.v2.model.MemberUnit
import com.village.v2.repo.MemberPermRepository
import com.village.v2.repo.MemberUnitRepository
import com.village.v2.repo.RolePermRepository
import com.village.v2.repo.UnitNodeRepository
import org.springframework.stereotype.Component
import java.time.LocalDateTime

/**
 * 权限项清单：与客户端「职务与小组权限」页一一对应。
 * 前 13 项为村级/管理类，最后 3 项只发给村民小组（村级以下不设职务，只授权限）。
 */
object Perms {
    const val POST_NOTICE = "发起公告"
    const val POST_AGENDA = "发起议事"
    const val POST_EVENT = "发起红白事"
    const val PUBLISH_PUBLIC = "发布公开"
    const val REVIEW_REGISTER = "审核注册"
    const val BROADCAST = "群发通知"
    const val EXPORT_ARCHIVE = "导出归档"
    const val MANAGE_FILE = "管理文件"
    const val VIEW_LOGS = "查看操作记录"
    const val EDIT_UNITS = "调整组织架构"
    const val SET_POST = "设置职务"
    const val MOVE_MEMBER = "调整成员位置"
    const val REVIEW_SEAL = "审核封存申请"
    const val GROUP_NOTICE = "发起本组公告"
    const val GROUP_AGENDA = "发起本组议事"
    const val GROUP_BROADCAST = "本组群发"

    val ALL = listOf(
        POST_NOTICE, POST_AGENDA, POST_EVENT, PUBLISH_PUBLIC, REVIEW_REGISTER,
        BROADCAST, EXPORT_ARCHIVE, MANAGE_FILE, VIEW_LOGS,
        EDIT_UNITS, SET_POST, MOVE_MEMBER, REVIEW_SEAL,
        GROUP_NOTICE, GROUP_AGENDA, GROUP_BROADCAST
    )

    /** 村级以下只发这三项 */
    val GROUP_ONLY = listOf(GROUP_NOTICE, GROUP_AGENDA, GROUP_BROADCAST)

    /** 管理类权限默认只给超管，这里用于判断"是否需要超管" */
    val SUPER_ONLY = setOf(EDIT_UNITS, SET_POST, MOVE_MEMBER, REVIEW_SEAL, EXPORT_ARCHIVE)
}

/** 与客户端演示版一致的免责声明，所有议事详情原样下发 */
const val DISCLAIMER =
    "本次表决为协商性意见收集，不构成村民会议或村民代表会议决议，不作为村务决策的法定依据。"

@Component
class Support(
    private val memberRepo: MemberRepository,
    private val unitRepo: UnitNodeRepository,
    private val memberUnitRepo: MemberUnitRepository,
    private val rolePermRepo: RolePermRepository,
    private val memberPermRepo: MemberPermRepository,
    private val auditRepo: AuditLogRepository
) {

    fun units(): List<com.village.v2.model.UnitNode> = unitRepo.findByVillageIdOrderBySortAscIdAsc(1)

    fun unitName(id: Long?): String =
        if (id == null) "全村" else unitRepo.findById(id).orElse(null)?.name ?: "未知单元"

    /** 单元全路径：东片 / 一组 */
    fun unitPath(id: Long?): String {
        if (id == null) return "全村"
        val list = units().associateBy { it.id }
        val parts = mutableListOf<String>()
        var cur = list[id]
        var guard = 0
        while (cur != null && guard++ < 8) {
            parts.add(0, cur.name)
            cur = cur.parentId?.let { list[it] }
        }
        return parts.joinToString(" / ")
    }

    fun posts(memberId: Long): List<MemberUnit> =
        memberUnitRepo.findByMemberIdAndActive(memberId, 1).filter { !it.post.isNullOrBlank() }

    fun homeUnit(memberId: Long): MemberUnit? =
        memberUnitRepo.findByMemberIdAndActive(memberId, 1).firstOrNull { it.post.isNullOrBlank() }
            ?: memberUnitRepo.findByMemberIdAndActive(memberId, 1).firstOrNull()

    /** 职务权限 ∪ 个人权限 */
    fun permsOf(memberId: Long): Set<String> {
        val fromPosts = posts(memberId).flatMap { mu ->
            mu.post?.let { p -> rolePermRepo.findByPost(p).map { it.perm } } ?: emptyList()
        }.toMutableSet()
        memberPermRepo.findByMemberId(memberId).forEach { fromPosts.add(it.perm) }
        return fromPosts
    }

    fun hasPerm(memberId: Long, perm: String): Boolean = permsOf(memberId).contains(perm)

    fun member(id: Long): Member? = memberRepo.findById(id).orElse(null)

    fun nameOf(id: Long?): String = id?.let { member(it)?.realName?.takeIf { n -> n.isNotBlank() } ?: member(it)?.nickname } ?: "（未知）"

    /** 成员卡：真名对外脱敏（只显示姓 + 称呼），管理员接口可传 full 取全名 */
    fun card(m: Member, full: Boolean = false): Map<String, Any?> {
        val hu = homeUnit(m.id!!)
        val postNames = posts(m.id!!).mapNotNull { it.post }
        return mapOf(
            "id" to m.id,
            "nickname" to m.nickname,
            "name" to if (full) m.realName else maskName(m.realName),
            "birthYear" to m.birthYear,
            "age" to (LocalDateTime.now().year - m.birthYear),
            "gender" to m.gender,
            "phone" to if (full) m.phone else maskPhone(m.phone),
            "social" to m.socialAccount,
            "email" to m.email,
            "avatar" to m.avatarUrl,
            "intro" to m.intro,
            "status" to m.status,
            "unitId" to hu?.unitId,
            "unitName" to unitPath(hu?.unitId),
            "posts" to postNames,
            "orgs" to memberUnitRepo.findByMemberIdAndActive(m.id!!, 1)
                .filter { !it.post.isNullOrBlank() || unitOf(it.unitId)?.type == "ORG" }
                .map { mapOf("unitId" to it.unitId, "unitName" to unitName(it.unitId), "post" to it.post) }
        )
    }

    fun unitOf(id: Long) = unitRepo.findById(id).orElse(null)

    fun maskName(n: String): String =
        if (n.length <= 1) n else n.substring(0, 1) + "*".repeat(n.length - 1)

    fun maskPhone(p: String): String =
        if (p.length >= 7) p.substring(0, 3) + "****" + p.substring(p.length - 4) else p

    /** 操作记录：任何管理动作都留痕，且记录只可封存、不可删除 */
    fun log(action: String, targetType: String? = null, targetId: Long? = null, detail: String? = null) {
        val c = AuthContext.get()
        val actorId = c.member?.id ?: c.admin?.memberId
        val seat = c.member?.let { posts(it.id!!).firstOrNull()?.post }
        auditRepo.save(
            AuditLog(
                actorId = actorId,
                actorType = when {
                    c.admin != null -> "ADMIN"
                    c.member != null -> "MEMBER"
                    else -> "SYSTEM"
                },
                actingPost = seat,
                action = action,
                targetType = targetType,
                targetId = targetId,
                detail = detail,
                ip = c.ip
            )
        )
    }

    /** 是否为超级管理员席位（管理员登录后以 AdminUser.isSuper=1 标记） */
    fun isSuper(): Boolean = AuthContext.get().isSuper
}
