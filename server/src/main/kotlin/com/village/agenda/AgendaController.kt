package com.village.agenda

import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.R
import com.village.common.ok
import com.village.model.Agenda
import com.village.model.AgendaOption
import com.village.model.AuditLog
import com.village.model.Vote
import com.village.repo.AgendaOptionRepository
import com.village.repo.AgendaRepository
import com.village.repo.AuditLogRepository
import com.village.repo.MemberRepository
import com.village.repo.VoteRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.web.bind.annotation.*
import java.time.LocalDateTime

private const val DISCLAIMER =
    "本次表决为协商性意见收集，不构成村民会议或村民代表会议决议，不作为村务决策的法定依据。"

@RestController
@RequestMapping("/api")
class AgendaController(
    private val agendaRepo: AgendaRepository,
    private val optionRepo: AgendaOptionRepository,
    private val voteRepo: VoteRepository,
    private val memberRepo: MemberRepository,
    private val auditLogRepo: AuditLogRepository,
    private val orgRepo: com.village.repo.OrgRepository,
    private val orgMemberRepo: com.village.repo.OrgMemberRepository
) {

    /** 议题列表 */
    @GetMapping("/agendas")
    fun list(): R<List<Map<String, Any?>>> {
        val me = AuthContext.get().requireMember()
        val list = agendaRepo.findByVillageIdOrderByIdDesc(me.villageId).map { a ->
            val total = voteRepo.countByAgendaId(a.id!!)
            mapOf(
                "id" to a.id,
                "title" to a.title,
                "category" to a.category,
                "status" to effectiveStatus(a),
                "startAt" to a.startAt.toString(),
                "endAt" to a.endAt.toString(),
                "votes" to total,
                "voted" to voteRepo.existsByAgendaIdAndMemberId(a.id!!, me.id!!),
                "orgId" to a.orgId,
                "orgName" to orgName(a.orgId),
                "voterScope" to a.voterScope,
                "canVote" to canVote(me, a),
                "summary" to a.content.take(60)
            )
        }
        return ok(list)
    }

    /** 议题详情：选项 + 我的选择 + 当前分布（投票中不显示他人明细，只显示总数） */
    @GetMapping("/agendas/{id}")
    fun detail(@PathVariable id: Long): R<Map<String, Any?>> {
        val me = AuthContext.get().requireMember()
        val a = agendaRepo.findById(id).orElseThrow { BizException(404, "议题不存在") }
        val opts = optionRepo.findByAgendaIdOrderBySortAsc(id)
        val counts = voteCounts(id)
        val total = counts.values.sum()
        val mine = voteRepo.findByAgendaIdAndMemberId(id, me.id!!)
        val activeCount = voterPool(a)

        return ok(
            mapOf(
                "id" to a.id, "title" to a.title, "content" to a.content,
                "category" to a.category, "status" to effectiveStatus(a),
                "startAt" to a.startAt.toString(), "endAt" to a.endAt.toString(),
                "disclaimer" to DISCLAIMER,
                "orgId" to a.orgId,
                "orgName" to orgName(a.orgId),
                "voterScope" to a.voterScope,
                "voterScopeText" to scopeText(a.voterScope),
                "canVote" to canVote(me, a),
                "totalVotes" to total,
                "activeMembers" to activeCount,
                "participationRate" to if (activeCount > 0) String.format("%.1f%%", total * 100.0 / activeCount) else "0%",
                "voted" to (mine != null),
                "myOptionId" to mine?.optionId,
                "options" to opts.map {
                    val c = counts[it.id] ?: 0
                    mapOf(
                        "id" to it.id, "label" to it.label, "count" to c,
                        "percent" to if (total > 0) String.format("%.1f%%", c * 100.0 / total) else "0%"
                    )
                }
            )
        )
    }

    /** 投票：一人一票，唯一索引兜底防重 */
    @PostMapping("/agendas/{id}/vote")
    fun vote(@PathVariable id: Long, @RequestBody body: Map<String, Long?>): R<Map<String, Any?>> {
        val me = AuthContext.get().requireMember()
        val a = agendaRepo.findById(id).orElseThrow { BizException(404, "议题不存在") }
        if (effectiveStatus(a) != "OPEN") throw BizException(400, "该议题已结束，不能再表达意见")
        if (!canVote(me, a)) {
            throw BizException(403, "该议题仅限${scopeText(a.voterScope)}参与（${orgName(a.orgId)}），你不在范围内")
        }
        val optionId = body["optionId"] ?: throw BizException(400, "请选择一个选项")
        if (optionRepo.findByAgendaIdOrderBySortAsc(id).none { it.id == optionId }) {
            throw BizException(400, "选项不存在")
        }
        if (voteRepo.existsByAgendaIdAndMemberId(id, me.id!!)) throw BizException(409, "你已经表达过意见")

        try {
            voteRepo.save(
                Vote(
                    agendaId = id, memberId = me.id!!, optionId = optionId,
                    deviceId = AuthContext.get().deviceId, ip = AuthContext.get().ip
                )
            )
        } catch (_: DataIntegrityViolationException) {
            throw BizException(409, "你已经表达过意见")
        }

        val total = voteRepo.countByAgendaId(id)
        val activeCount = voterPool(a)
        return ok(
            mapOf(
                "ok" to true,
                "totalVotes" to total,
                "participationRate" to if (activeCount > 0) String.format("%.1f%%", total * 100.0 / activeCount) else "0%",
                "disclaimer" to DISCLAIMER
            )
        )
    }

    // ---------------- 管理端 ----------------

    /** 发布议题（PC 后台） */
    @PostMapping("/admin/agenda")
    fun create(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val admin = AuthContext.get().requireAdmin()
        val title = (body["title"] as? String)?.trim().orEmpty()
        val content = (body["content"] as? String)?.trim().orEmpty()
        if (title.isBlank() || content.isBlank()) throw BizException(400, "标题和内容不能为空")
        @Suppress("UNCHECKED_CAST")
        val rawOpts = (body["options"] as? List<String>)?.filter { it.isNotBlank() } ?: emptyList()
        if (rawOpts.size < 2) throw BizException(400, "至少需要两个选项")

        val days = (body["days"] as? Number)?.toInt() ?: 7
        val orgId = (body["orgId"] as? Number)?.toLong()
        val scope = (body["voterScope"] as? String)?.takeIf { it in setOf("VILLAGER", "ORG_MEMBER", "REPRESENTATIVE") }
            ?: "VILLAGER"
        if (scope != "VILLAGER" && orgId == null) throw BizException(400, "集体经济组织事项必须指定所属组织")
        val a = Agenda(
            villageId = 1, title = title, content = content,
            orgId = orgId,
            category = (body["category"] as? String) ?: "GENERAL",
            voterScope = scope,
            createdBy = admin.id!!,
            startAt = LocalDateTime.now(),
            endAt = LocalDateTime.now().plusDays(days.toLong()),
            status = "OPEN"
        )
        agendaRepo.save(a)
        rawOpts.forEachIndexed { i, label ->
            optionRepo.save(AgendaOption(agendaId = a.id!!, label = label, sort = i))
        }
        auditLogRepo.save(
            AuditLog(actorId = admin.id, actorType = "ADMIN", action = "CREATE_AGENDA",
                targetType = "AGENDA", targetId = a.id, detail = title)
        )
        return ok(mapOf("id" to a.id, "msg" to "已发布"))
    }

    /** 提前结束 */
    @PostMapping("/admin/agenda/{id}/close")
    fun close(@PathVariable id: Long): R<Map<String, Any?>> {
        AuthContext.get().requireAdmin()
        val a = agendaRepo.findById(id).orElseThrow { BizException(404, "议题不存在") }
        a.status = "CLOSED"
        a.endAt = LocalDateTime.now()
        agendaRepo.save(a)
        return ok(mapOf("msg" to "已结束"))
    }

    /** 计票结果（含免责声明，可直接导出归档） */
    @GetMapping("/admin/agenda/{id}/result")
    fun result(@PathVariable id: Long): R<Map<String, Any?>> {
        AuthContext.get().requireAdmin()
        val a = agendaRepo.findById(id).orElseThrow { BizException(404, "议题不存在") }
        val opts = optionRepo.findByAgendaIdOrderBySortAsc(id)
        val counts = voteCounts(id)
        val total = counts.values.sum()
        val activeCount = memberRepo.countByStatus("ACTIVE")
        return ok(
            mapOf(
                "id" to a.id, "title" to a.title, "content" to a.content,
                "startAt" to a.startAt.toString(), "endAt" to a.endAt.toString(),
                "status" to effectiveStatus(a),
                "activeMembers" to activeCount,
                "totalVotes" to total,
                "participationRate" to if (activeCount > 0) String.format("%.1f%%", total * 100.0 / activeCount) else "0%",
                "options" to opts.map {
                    val c = counts[it.id] ?: 0
                    mapOf("label" to it.label, "count" to c,
                        "percent" to if (total > 0) String.format("%.1f%%", c * 100.0 / total) else "0%")
                },
                "disclaimer" to DISCLAIMER,
                "orgId" to a.orgId,
                "orgName" to orgName(a.orgId),
                "voterScopeText" to scopeText(a.voterScope),
                "conclusionWord" to "多数意见倾向"
            )
        )
    }

    private fun orgName(orgId: Long?): String =
        orgId?.let { orgRepo.findById(it).orElse(null)?.name } ?: "全村"

    private fun scopeText(scope: String) = when (scope) {
        "ORG_MEMBER" -> "本组织成员（股东）"
        "REPRESENTATIVE" -> "本组织成员代表"
        else -> "全村18周岁以上村民"
    }

    /** 表决权池基数：按议题范围分别计算，不能都用全体村民 */
    private fun voterPool(a: Agenda): Long = when (a.voterScope) {
        "ORG_MEMBER" -> a.orgId?.let { orgMemberRepo.countByOrgIdAndStatus(it, "ACTIVE") } ?: 0
        "REPRESENTATIVE" -> a.orgId?.let {
            orgMemberRepo.findByOrgIdAndStatus(it, "ACTIVE").count { om -> om.post.contains("代表") }.toLong()
        } ?: 0
        else -> memberRepo.findAll().count { it.status == "ACTIVE" && ageOf(it) >= 18 }.toLong()
    }

    /** 是否具备本议题表决权 */
    private fun canVote(me: com.village.model.Member, a: Agenda): Boolean = when (a.voterScope) {
        "ORG_MEMBER" -> a.orgId != null && orgMemberRepo.existsByOrgIdAndMemberId(a.orgId!!, me.id!!)
        "REPRESENTATIVE" -> a.orgId != null &&
            orgMemberRepo.findByMemberIdAndStatus(me.id!!, "ACTIVE")
                .any { it.orgId == a.orgId && it.post.contains("代表") }
        else -> ageOf(me) >= 18
    }

    private fun ageOf(m: com.village.model.Member) = LocalDateTime.now().year - m.birthYear

    private fun voteCounts(agendaId: Long): Map<Long, Int> =
        voteRepo.countGroupByOption(agendaId).associate { row ->
            (row[0] as Number).toLong() to (row[1] as Number).toInt()
        }

    private fun effectiveStatus(a: Agenda): String = when {
        a.status == "CLOSED" -> "CLOSED"
        LocalDateTime.now().isAfter(a.endAt) -> "CLOSED"
        else -> "OPEN"
    }
}
