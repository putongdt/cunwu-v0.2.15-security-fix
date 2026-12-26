package com.village.org

import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.R
import com.village.common.ok
import com.village.model.AuditLog
import com.village.model.FinanceItem
import com.village.model.OrgMember
import com.village.repo.AuditLogRepository
import com.village.repo.FinanceItemRepository
import com.village.repo.MemberRepository
import com.village.repo.OrgMemberRepository
import com.village.repo.OrgRepository
import org.springframework.web.bind.annotation.*
import java.math.BigDecimal
import java.time.LocalDate

/**
 * 组织与财务：
 * - 村委会办村务（自治事务），集体经济组织办集体资产（经营与分配）
 * - 同一人可交叉任职，但每笔业务都要标明「以哪个组织身份」办理
 * - 两套账分账公示，不合并
 */
@RestController
@RequestMapping("/api")
class OrgController(
    private val orgRepo: OrgRepository,
    private val orgMemberRepo: OrgMemberRepository,
    private val memberRepo: MemberRepository,
    private val financeRepo: FinanceItemRepository,
    private val auditLogRepo: AuditLogRepository
) {

    /** 本村组织一览（含我的任职，交叉任职会返回多条） */
    @GetMapping("/orgs")
    fun orgs(): R<List<Map<String, Any?>>> {
        val me = AuthContext.get().requireMember()
        val mine = orgMemberRepo.findByMemberIdAndStatus(me.id!!, "ACTIVE").associateBy { it.orgId }
        return ok(
            orgRepo.findByVillageIdOrderByIdAsc(me.villageId).map { o ->
                val my = mine[o.id]
                mapOf(
                    "id" to o.id, "code" to o.code, "name" to o.name, "orgType" to o.orgType,
                    "legalPersonId" to o.legalPersonId,
                    "myPost" to my?.post,
                    "myShareholder" to (my?.isShareholder == 1),
                    "myShareCount" to my?.shareCount
                )
            }
        )
    }

    /** 组织成员名单（职务公开，股权只对本人与管理员可见） */
    @GetMapping("/orgs/{id}/members")
    fun members(@PathVariable id: Long): R<List<Map<String, Any?>>> {
        val me = AuthContext.get().requireMember()
        val rows = orgMemberRepo.findByOrgIdAndStatus(id, "ACTIVE")
        return ok(
            rows.mapNotNull { om ->
                val m = memberRepo.findById(om.memberId).orElse(null) ?: return@mapNotNull null
                mapOf(
                    "memberId" to m.id,
                    "nickname" to m.nickname,
                    "realName" to if (om.isLeader == 1) m.realName else maskName(m.realName),
                    "post" to om.post,
                    "isLeader" to (om.isLeader == 1),
                    "termStart" to om.termStart?.toString(),
                    "shareCount" to if (m.id == me.id) om.shareCount else null
                )
            }
        )
    }

    /** 财务公开：按组织查，两套账分开 */
    @GetMapping("/finance")
    fun finance(
        @RequestParam(required = false) orgId: Long?,
        @RequestParam(required = false) period: String?
    ): R<List<Map<String, Any?>>> {
        AuthContext.get().requireMember()
        val list = if (orgId != null) financeRepo.findByOrgIdAndPublishedOrderByIdDesc(orgId, 1)
        else financeRepo.findByPublishedOrderByIdDesc(1)
        return ok(
            list.filter { period.isNullOrBlank() || it.period == period }
                .take(200)
                .map {
                    mapOf(
                        "id" to it.id, "orgId" to it.orgId, "period" to it.period,
                        "kind" to it.kind, "category" to it.category,
                        "amount" to it.amount, "summary" to it.summary
                    )
                }
        )
    }

    // ---------------- 管理端 ----------------

    @GetMapping("/admin/orgs")
    fun adminOrgs(): R<List<Map<String, Any?>>> {
        AuthContext.get().requireAdmin()
        return ok(
            orgRepo.findByVillageIdOrderByIdAsc(1).map { o ->
                mapOf(
                    "id" to o.id, "code" to o.code, "name" to o.name, "orgType" to o.orgType,
                    "leaderCount" to orgMemberRepo.findByOrgIdAndStatus(o.id!!, "ACTIVE").count { it.isLeader == 1 },
                    "memberCount" to orgMemberRepo.countByOrgIdAndStatus(o.id!!, "ACTIVE")
                )
            }
        )
    }

    /**
     * 任免登记（含交叉任职）。
     * 例：同一个人既是村委会主任、又是合作社理事长，返回两条记录。
     */
    @PostMapping("/admin/org-member")
    fun appoint(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val admin = AuthContext.get().requireSuper()
        val orgId = (body["orgId"] as? Number)?.toLong() ?: throw BizException(400, "请选择组织")
        val memberId = (body["memberId"] as? Number)?.toLong() ?: throw BizException(400, "请选择成员")
        val post = (body["post"] as? String)?.trim().orEmpty()
        if (post.isBlank()) throw BizException(400, "请填写职务")

        val om = OrgMember(
            orgId = orgId,
            memberId = memberId,
            post = post,
            isLeader = if (body["isLeader"] == true) 1 else 0,
            isShareholder = if (body["isShareholder"] == true) 1 else 0,
            memberNo = body["memberNo"] as? String,
            shareCount = (body["shareCount"] as? Number)?.toString()?.let { BigDecimal(it) },
            termStart = (body["termStart"] as? String)?.let { LocalDate.parse(it) },
            termEnd = (body["termEnd"] as? String)?.let { LocalDate.parse(it) }
        )
        orgMemberRepo.save(om)
        auditLogRepo.save(
            AuditLog(
                actorId = admin.id, actorType = "ADMIN", actingOrgId = orgId, actingPost = post,
                action = "APPOINT", targetType = "ORG_MEMBER", targetId = om.id,
                detail = "任命 member=$memberId 为 ${post}"
            )
        )
        return ok(mapOf("id" to om.id, "msg" to "已登记"))
    }

    @DeleteMapping("/admin/org-member/{id}")
    fun dismiss(@PathVariable id: Long): R<Map<String, Any?>> {
        val admin = AuthContext.get().requireSuper()
        val om = orgMemberRepo.findById(id).orElseThrow { BizException(404, "记录不存在") }
        om.status = "ENDED"
        om.termEnd = LocalDate.now()
        orgMemberRepo.save(om)
        auditLogRepo.save(
            AuditLog(
                actorId = admin.id, actorType = "ADMIN", actingOrgId = om.orgId, actingPost = om.post,
                action = "DISMISS", targetType = "ORG_MEMBER", targetId = om.id, detail = "免去 ${om.post}"
            )
        )
        return ok(mapOf("msg" to "已免职"))
    }

    /** 录入财务公示（必须标明组织，避免两套账混在一起） */
    @PostMapping("/admin/finance")
    fun addFinance(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val admin = AuthContext.get().requireAdmin()
        val orgId = (body["orgId"] as? Number)?.toLong() ?: throw BizException(400, "请选择组织")
        val amount = (body["amount"] as? Number)?.toString() ?: throw BizException(400, "请填写金额")
        val item = FinanceItem(
            orgId = orgId,
            period = (body["period"] as? String) ?: "",
            kind = (body["kind"] as? String) ?: "INCOME",
            category = body["category"] as? String,
            amount = BigDecimal(amount),
            summary = body["summary"] as? String,
            published = if (body["published"] == false) 0 else 1,
            createdBy = admin.id!!
        )
        financeRepo.save(item)
        auditLogRepo.save(
            AuditLog(
                actorId = admin.id, actorType = "ADMIN", actingOrgId = orgId,
                action = "FINANCE_PUBLISH", targetType = "FINANCE", targetId = item.id,
                detail = "${item.period} ${item.kind} ${item.amount}"
            )
        )
        return ok(mapOf("id" to item.id, "msg" to "已公示"))
    }

    private fun maskName(n: String): String =
        if (n.length <= 1) n else n.substring(0, 1) + "*".repeat(n.length - 1)
}
