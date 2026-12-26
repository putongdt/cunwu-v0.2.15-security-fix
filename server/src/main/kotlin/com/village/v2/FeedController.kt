package com.village.v2

import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.R
import com.village.common.ok
import com.village.v2.model.*
import com.village.v2.repo.*
import org.springframework.web.bind.annotation.*
import java.time.LocalDateTime

/**
 * 村务栏：公告 / 议事 / 红白事 / 公开 合并为一个栏目（按 category 区分，按级别区分全村与小组）
 * 另含：水电与天气提示条（可增删改）、公开栏台账
 */
@RestController
@RequestMapping("/api")
class FeedController(
    private val feedRepo: FeedItemRepository,
    private val optionRepo: FeedOptionRepository,
    private val voteRepo: FeedVoteRepository,
    private val opinionRepo: FeedOpinionRepository,
    private val alertRepo: AlertRepository,
    private val ledgerRepo: LedgerRepository,
    private val memberUnitRepo: MemberUnitRepository,
    private val s: Support
) {

    private fun myUnitIds(): Set<Long> {
        val me = AuthContext.get().member ?: return emptySet()
        return memberUnitRepo.findByMemberIdAndActive(me.id!!, 1).map { it.unitId }.toSet()
    }

    // ---------------- 村务列表与详情 ----------------

    @GetMapping("/feed")
    fun list(
        @RequestParam(required = false) category: String?,
        @RequestParam(required = false) level: String?,
        @RequestParam(required = false) unitId: Long?
    ): R<List<Map<String, Any?>>> {
        val mine = myUnitIds()
        val all = feedRepo.findByVillageIdOrderByIdDesc(1)
            .filter { it.status != "DRAFT" }
            .filter { it.unitId == null || it.unitId in mine || unitId == it.unitId }
            .filter { category == null || category.isBlank() || it.category == category }
            .filter { level == null || level.isBlank() || it.level == level }
        return ok(all.take(200).map { brief(it) })
    }

    private fun brief(f: FeedItem): Map<String, Any?> {
        val votes = if (f.needVote == 1) voteRepo.findByFeedId(f.id!!).size else 0
        return mapOf(
            "id" to f.id,
            "category" to f.category,
            "level" to f.level,
            "title" to f.title,
            "summary" to f.body.take(80),
            "status" to f.status,
            "needVote" to (f.needVote == 1),
            "voteCount" to votes,
            "scope" to if (f.unitId == null) "全村" else s.unitPath(f.unitId),
            "unitId" to f.unitId,
            "publisher" to s.nameOf(f.createdBy),
            "publishedAt" to f.createdAt.toString(),
            "endAt" to f.endAt?.toString(),
            "withdrawReason" to f.withdrawReason
        )
    }

    @GetMapping("/feed/{id}")
    fun detail(@PathVariable id: Long): R<Map<String, Any?>> {
        val f = feedRepo.findById(id).orElseThrow { BizException(404, "事项不存在") }
        val me = AuthContext.get().requireMember()
        val opts = optionRepo.findByFeedIdOrderBySortAscIdAsc(id).map {
            mapOf("id" to it.id, "label" to it.label, "count" to voteRepo.countByFeedIdAndOptionId(id, it.id!!))
        }
        val myVote = voteRepo.findByFeedIdAndMemberId(id, me.id!!)
        val opinions = (
            voteRepo.findByFeedId(id).filter { !it.opinion.isNullOrBlank() }
                .map { Triple(it.memberId, it.opinion!!, it.createdAt) } +
                opinionRepo.findByFeedIdOrderByIdAsc(id).map { Triple(it.memberId, it.text, it.createdAt) }
            ).sortedBy { it.third }.map {
                mapOf(
                    "memberId" to it.first,
                    "name" to s.nameOf(it.first),
                    "text" to it.second,
                    "at" to it.third.toString()
                )
            }
        return ok(
            mapOf(
                "id" to f.id,
                "category" to f.category,
                "level" to f.level,
                "title" to f.title,
                "body" to f.body,
                "status" to f.status,
                "scope" to if (f.unitId == null) "全村" else s.unitPath(f.unitId),
                "publisher" to s.nameOf(f.createdBy),
                "publishedAt" to f.createdAt.toString(),
                "endAt" to f.endAt?.toString(),
                "needVote" to (f.needVote == 1),
                "options" to opts,
                "myOptionId" to myVote?.optionId,
                "myOpinion" to (myVote?.opinion),
                "opinions" to opinions,
                "disclaimer" to DISCLAIMER,
                "withdrawReason" to f.withdrawReason
            )
        )
    }

    /** 表决 + 个人意见（意见同时在下方实名公示） */
    @PostMapping("/feed/{id}/vote")
    fun vote(@PathVariable id: Long, @RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val f = feedRepo.findById(id).orElseThrow { BizException(404, "事项不存在") }
        if (f.status != "OPEN") throw BizException(400, "该事项已结束或已撤回")
        if (f.needVote != 1) throw BizException(400, "该事项为告知类，无需表决，可直接留言")
        val me = AuthContext.get().requireMember()
        val optionId = (body["optionId"] as? Number)?.toLong() ?: throw BizException(400, "请选择一个选项")
        if (optionRepo.findByFeedIdOrderBySortAscIdAsc(id).none { it.id == optionId }) {
            throw BizException(400, "选项不存在")
        }
        val opinion = (body["opinion"] as? String)?.trim()?.take(300)?.takeIf { it.isNotBlank() }
        val v = voteRepo.findByFeedIdAndMemberId(id, me.id!!) ?: FeedVote(feedId = id, memberId = me.id!!)
        v.optionId = optionId
        v.opinion = opinion
        v.createdAt = LocalDateTime.now()
        voteRepo.save(v)
        s.log("表达意见", "FEED", id, "${f.title}：${opinion ?: "仅表决"}")
        return ok(mapOf("myOptionId" to optionId, "opinion" to opinion))
    }

    /** 只发表意见、不改表决 */
    @PostMapping("/feed/{id}/opinion")
    fun opinion(@PathVariable id: Long, @RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val f = feedRepo.findById(id).orElseThrow { BizException(404, "事项不存在") }
        if (f.status != "OPEN") throw BizException(400, "该事项已结束，不能再留言")
        val me = AuthContext.get().requireMember()
        val text = (body["text"] as? String)?.trim().orEmpty()
        if (text.isBlank()) throw BizException(400, "请填写意见内容")
        val o = opinionRepo.save(FeedOpinion(feedId = id, memberId = me.id!!, text = text.take(300)))
        return ok(mapOf("id" to o.id, "name" to s.nameOf(me.id!!), "text" to o.text))
    }

    // ---------------- 发起 / 撤回 / 结束 ----------------

    private fun requirePostPerm(category: String, unitId: Long?) {
        val c = AuthContext.get()
        if (c.isSuper) return
        val me = c.member ?: throw BizException(401, "请先登录")
        val groupLevel = unitId != null && s.unitOf(unitId!!)?.type in setOf("GROUP", "SECTION")
        val perm = when (category) {
            "AGENDA" -> if (groupLevel) Perms.GROUP_AGENDA else Perms.POST_AGENDA
            "WEDDING", "FUNERAL" -> Perms.POST_EVENT
            "PUBLIC" -> Perms.PUBLISH_PUBLIC
            else -> if (groupLevel) Perms.GROUP_NOTICE else Perms.POST_NOTICE
        }
        if (!s.hasPerm(me.id!!, perm)) throw BizException(403, "没有「$perm」权限")
        if (groupLevel && memberUnitRepo.findByMemberIdAndActive(me.id!!, 1).none { it.unitId == unitId }) {
            throw BizException(403, "只能在本组范围内发起")
        }
    }

    @PostMapping("/admin/feed")
    fun create(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val category = (body["category"] as? String) ?: "NOTICE"
        val unitId = (body["unitId"] as? Number)?.toLong()
        requirePostPerm(category, unitId)
        val title = (body["title"] as? String)?.trim().orEmpty()
        val text = (body["body"] as? String)?.trim().orEmpty()
        if (title.isBlank()) throw BizException(400, "请填写标题")
        val me = AuthContext.get()
        val authorId = me.member?.id ?: me.admin?.memberId ?: 0
        val needVote = body["needVote"] == true || category == "AGENDA"
        val f = feedRepo.save(
            FeedItem(
                villageId = 1, unitId = unitId,
                category = category,
                level = if (body["important"] == true) "IMPORTANT" else "NORMAL",
                title = title, body = text,
                status = "OPEN", needVote = if (needVote) 1 else 0,
                startAt = LocalDateTime.now(),
                endAt = (body["endDays"] as? Number)?.toLong()?.let { LocalDateTime.now().plusDays(it) },
                createdBy = authorId
            )
        )
        @Suppress("UNCHECKED_CAST")
        val options = (body["options"] as? List<Any?>)?.mapNotNull { it as? String }?.filter { it.isNotBlank() }
            ?: emptyList()
        options.forEachIndexed { i, label ->
            optionRepo.save(FeedOption(feedId = f.id!!, label = label.take(64), sort = i))
        }
        s.log("发起村务", "FEED", f.id, "${category}·${f.title}（${if (unitId == null) "全村" else s.unitPath(unitId)}）")
        return ok(mapOf("id" to f.id, "title" to f.title))
    }

    @PostMapping("/admin/feed/{id}/withdraw")
    fun withdraw(@PathVariable id: Long, @RequestBody body: Map<String, Any?>): R<Nothing> {
        val f = feedRepo.findById(id).orElseThrow { BizException(404, "事项不存在") }
        if (f.status == "WITHDRAWN") throw BizException(400, "已经撤回过了")
        f.status = "WITHDRAWN"
        f.withdrawnAt = LocalDateTime.now()
        f.withdrawReason = (body["reason"] as? String)?.trim() ?: "发起人撤回"
        feedRepo.save(f)
        s.log("撤回村务", "FEED", id, "${f.title}：${f.withdrawReason}")
        return ok(null)
    }

    @PostMapping("/admin/feed/{id}/close")
    fun close(@PathVariable id: Long): R<Nothing> {
        val f = feedRepo.findById(id).orElseThrow { BizException(404, "事项不存在") }
        f.status = "CLOSED"
        feedRepo.save(f)
        s.log("结束村务", "FEED", id, f.title)
        return ok(null)
    }

    // ---------------- 提示条：催缴电费 / 停水 / 断电 / 天气预警 ----------------

    @GetMapping("/alerts")
    fun alerts(): R<List<Map<String, Any?>>> {
        val mine = myUnitIds()
        return ok(
            alertRepo.findByVillageIdAndActiveOrderByIdDesc(1, 1)
                .filter { it.unitId == null || it.unitId in mine }
                .map(::alertDto)
        )
    }

    private fun alertDto(a: Alert): Map<String, Any?> = mapOf(
        "id" to a.id,
        "kind" to a.kind,
        "title" to a.title,
        "body" to a.body,
        "names" to a.names,
        "scope" to if (a.unitId == null) "全村" else s.unitPath(a.unitId),
        "updatedAt" to a.updatedAt.toString()
    )

    @PostMapping("/admin/alerts")
    fun addAlert(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        requireAlertPerm()
        val kind = (body["kind"] as? String) ?: "WEATHER"
        if (kind !in setOf("ARREARS", "WATER", "POWER", "WEATHER")) throw BizException(400, "提示类型不合法")
        val a = alertRepo.save(
            Alert(
                villageId = 1,
                unitId = (body["unitId"] as? Number)?.toLong(),
                kind = kind,
                title = (body["title"] as? String)?.trim().orEmpty(),
                body = (body["body"] as? String)?.trim().orEmpty(),
                names = (body["names"] as? String)?.trim(),
                active = 1,
                updatedBy = AuthContext.get().member?.id ?: AuthContext.get().admin?.memberId ?: 0
            )
        )
        if (a.title.isBlank()) throw BizException(400, "请填写提示标题")
        s.log("新增提示", "ALERT", a.id, "${a.kind}·${a.title}")
        return ok(mapOf("id" to a.id))
    }

    @PostMapping("/admin/alerts/{id}")
    fun editAlert(@PathVariable id: Long, @RequestBody body: Map<String, Any?>): R<Nothing> {
        requireAlertPerm()
        val a = alertRepo.findById(id).orElseThrow { BizException(404, "提示不存在") }
        (body["title"] as? String)?.trim()?.takeIf { it.isNotBlank() }?.let { a.title = it }
        (body["body"] as? String)?.let { a.body = it }
        (body["names"] as? String)?.let { a.names = it }
        (body["unitId"] as? Number)?.let { a.unitId = it.toLong() }
        if (body.containsKey("active")) a.active = if (body["active"] == true) 1 else 0
        a.updatedAt = LocalDateTime.now()
        alertRepo.save(a)
        s.log("修改提示", "ALERT", id, a.title)
        return ok(null)
    }

    @DeleteMapping("/admin/alerts/{id}")
    fun removeAlert(@PathVariable id: Long): R<Nothing> {
        requireAlertPerm()
        val a = alertRepo.findById(id).orElseThrow { BizException(404, "提示不存在") }
        alertRepo.delete(a)
        s.log("删除提示", "ALERT", id, a.title)
        return ok(null)
    }

    private fun requireAlertPerm() {
        val c = AuthContext.get()
        if (c.isSuper) return
        val me = c.member ?: throw BizException(401, "请先登录")
        if (!s.hasPerm(me.id!!, Perms.BROADCAST) && !s.hasPerm(me.id!!, Perms.POST_NOTICE)) {
            throw BizException(403, "没有维护提示条的权限")
        }
    }

    // ---------------- 公开栏台账（财务 / 人事 / 项目 / 救助） ----------------

    @GetMapping("/ledger")
    fun ledger(@RequestParam(required = false) kind: String?): R<List<Map<String, Any?>>> = ok(
        ledgerRepo.findByVillageIdAndPublishedOrderByIdDesc(1, 1)
            .filter { kind.isNullOrBlank() || it.kind == kind }
            .map {
                mapOf(
                    "id" to it.id, "kind" to it.kind, "period" to it.period,
                    "title" to it.title, "rows" to it.rowsJson,
                    "orgName" to if (it.orgId == null) "全村" else s.unitName(it.orgId),
                    "createdAt" to it.createdAt.toString()
                )
            }
    )

    @PostMapping("/admin/ledger")
    fun addLedger(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val c = AuthContext.get()
        if (!c.isSuper) {
            val me = c.member ?: throw BizException(401, "请先登录")
            if (!s.hasPerm(me.id!!, Perms.PUBLISH_PUBLIC)) throw BizException(403, "没有发布公开的权限")
        }
        val l = ledgerRepo.save(
            Ledger(
                villageId = 1,
                orgId = (body["orgId"] as? Number)?.toLong(),
                kind = (body["kind"] as? String) ?: "FINANCE",
                period = body["period"] as? String,
                title = (body["title"] as? String)?.trim().orEmpty(),
                rowsJson = (body["rows"] as? String) ?: "[]",
                createdBy = AuthContext.get().member?.id ?: 0
            )
        )
        s.log("发布公开", "LEDGER", l.id, l.title)
        return ok(mapOf("id" to l.id))
    }
}
