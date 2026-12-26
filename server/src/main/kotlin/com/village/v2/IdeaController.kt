package com.village.v2

import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.R
import com.village.common.ok
import com.village.v2.model.DelBallot
import com.village.v2.model.DelRequest
import com.village.v2.model.Idea
import com.village.v2.model.IdeaComment
import com.village.repo.DeviceRepository
import com.village.repo.MemberRepository
import com.village.v2.repo.*
import org.springframework.beans.factory.annotation.Value
import org.springframework.web.bind.annotation.*
import java.time.LocalDateTime

/**
 * 意见箱：仅实名、纯文本、500 字；留言 100 字。
 * 本人可删自己的内容；删除他人内容必须过集体表决（村两委 5 人 + 监委会主任共 6 人同意）。
 */
@RestController
@RequestMapping("/api")
class IdeaController(
    private val ideaRepo: IdeaRepository,
    private val commentRepo: IdeaCommentRepository,
    private val delRepo: DelRequestRepository,
    private val ballotRepo: DelBallotRepository,
    private val memberRepo: MemberRepository,
    private val deviceRepo: DeviceRepository,
    private val s: Support,
    @Value("\${app.idea-max-chars:500}") private val ideaMax: Int,
    @Value("\${app.idea-comment-max-chars:100}") private val commentMax: Int,
    @Value("\${app.delete-vote-required:6}") private val required: Int
) {

    @GetMapping("/ideas")
    fun list(): R<List<Map<String, Any?>>> = ok(
        ideaRepo.findByVillageIdAndDeletedOrderByIdDesc(1, 0).map(::dto)
    )

    private fun dto(i: Idea): Map<String, Any?> = mapOf(
        "id" to i.id,
        "kind" to i.kind,
        "text" to i.text,
        "authorId" to i.memberId,
        "author" to s.nameOf(i.memberId),
        "createdAt" to i.createdAt.toString(),
        "comments" to commentRepo.findByIdeaIdAndDeletedOrderByIdAsc(i.id!!, 0).map {
            mapOf(
                "id" to it.id, "authorId" to it.memberId, "author" to s.nameOf(it.memberId),
                "text" to it.text, "at" to it.createdAt.toString()
            )
        },
        "pendingDeletes" to delRepo.findByTargetTypeAndTargetIdAndStatus("IDEA", i.id!!, "PENDING")
            ?.let { mapOf("requestId" to it.id, "votes" to ballotRepo.findByRequestId(it.id!!).size, "required" to it.required) }
    )

    @PostMapping("/ideas")
    fun add(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val me = AuthContext.get().requireMember()
        val text = (body["text"] as? String)?.trim().orEmpty()
        if (text.isBlank()) throw BizException(400, "请填写意见内容")
        if (text.length > ideaMax) throw BizException(400, "意见不超过 $ideaMax 字，请精简")
        val i = ideaRepo.save(
            Idea(
                villageId = 1, memberId = me.id!!,
                kind = (body["kind"] as? String) ?: "SUGGEST",
                text = text
            )
        )
        s.log("发表意见", "IDEA", i.id, text.take(60))
        return ok(mapOf("id" to i.id, "author" to s.nameOf(me.id!!)))
    }

    @PostMapping("/ideas/{id}/comments")
    fun comment(@PathVariable id: Long, @RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val me = AuthContext.get().requireMember()
        val idea = ideaRepo.findById(id).orElseThrow { BizException(404, "意见不存在") }
        if (idea.deleted == 1) throw BizException(400, "该意见已删除")
        val text = (body["text"] as? String)?.trim().orEmpty()
        if (text.isBlank()) throw BizException(400, "请填写留言内容")
        if (text.length > commentMax) throw BizException(400, "每条留言不超过 $commentMax 字")
        val c = commentRepo.save(IdeaComment(ideaId = id, memberId = me.id!!, text = text))
        s.log("意见留言", "IDEA", id, text.take(40))
        return ok(mapOf("id" to c.id, "author" to s.nameOf(me.id!!)))
    }

    /** 删除意见：本人直删；他人删除 → 生成 6 人表决 */
    @PostMapping("/ideas/{id}/delete")
    fun deleteIdea(@PathVariable id: Long, @RequestBody(required = false) body: Map<String, Any?>?): R<Map<String, Any?>> {
        val me = AuthContext.get().requireMember()
        val idea = ideaRepo.findById(id).orElseThrow { BizException(404, "意见不存在") }
        return if (idea.memberId == me.id) {
            idea.deleted = 1
            idea.deletedBy = me.id
            idea.deleteReason = "本人删除"
            ideaRepo.save(idea)
            s.log("本人删除意见", "IDEA", id, "")
            ok(mapOf("deleted" to true))
        } else {
            val req = openRequest("IDEA", id, (body?.get("reason") as? String) ?: "管理员申请删除", me.id!!)
            ok(mapOf("deleted" to false, "requestId" to req.id, "required" to req.required))
        }
    }

    @PostMapping("/ideas/comments/{id}/delete")
    fun deleteComment(@PathVariable id: Long, @RequestBody(required = false) body: Map<String, Any?>?): R<Map<String, Any?>> {
        val me = AuthContext.get().requireMember()
        val c = commentRepo.findById(id).orElseThrow { BizException(404, "留言不存在") }
        return if (c.memberId == me.id) {
            c.deleted = 1
            commentRepo.save(c)
            s.log("本人删除留言", "IDEA_COMMENT", id, "")
            ok(mapOf("deleted" to true))
        } else {
            val req = openRequest("IDEA_COMMENT", id, (body?.get("reason") as? String) ?: "管理员申请删除", me.id!!)
            ok(mapOf("deleted" to false, "requestId" to req.id, "required" to req.required))
        }
    }

    private fun openRequest(targetType: String, targetId: Long, reason: String, by: Long): DelRequest {
        delRepo.findByTargetTypeAndTargetIdAndStatus(targetType, targetId, "PENDING")?.let { return it }
        val req = delRepo.save(
            DelRequest(
                villageId = 1, targetType = targetType, targetId = targetId,
                required = required, status = "PENDING", reason = reason, createdBy = by
            )
        )
        s.log("发起删除表决", "DEL_REQUEST", req.id, "$targetType#$targetId：$reason")
        return req
    }

    // ---------------- 删除表决（通用：意见 / 留言 / 成员） ----------------

    @GetMapping("/admin/del-requests")
    fun requests(): R<List<Map<String, Any?>>> = ok(
        delRepo.findByStatusOrderByIdDesc("PENDING").map { req ->
            val ballots = ballotRepo.findByRequestId(req.id!!)
            mapOf(
                "id" to req.id,
                "targetType" to req.targetType,
                "targetId" to req.targetId,
                "targetSummary" to targetSummary(req),
                "reason" to req.reason,
                "required" to req.required,
                "agrees" to ballots.count { it.decision == "AGREE" },
                "rejects" to ballots.count { it.decision == "REJECT" },
                "myDecision" to ballots.firstOrNull { it.memberId == AuthContext.get().member?.id }?.decision,
                "createdAt" to req.createdAt.toString(),
                "createdBy" to s.nameOf(req.createdBy)
            )
        }
    )

    private fun targetSummary(req: DelRequest): String = when (req.targetType) {
        "IDEA" -> ideaRepo.findById(req.targetId).orElse(null)?.let { "意见：${it.text.take(30)}" } ?: "意见已不存在"
        "IDEA_COMMENT" -> commentRepo.findById(req.targetId).orElse(null)?.let { "留言：${it.text.take(30)}" } ?: "留言已不存在"
        "MEMBER" -> "成员：${s.nameOf(req.targetId)}"
        else -> "${req.targetType}#${req.targetId}"
    }

    /** 表决：需 6 人同意、且无人反对才通过；通过后立即执行删除/停用 */
    @PostMapping("/admin/del-requests/{id}/vote")
    fun vote(@PathVariable id: Long, @RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val req = delRepo.findById(id).orElseThrow { BizException(404, "表决不存在") }
        if (req.status != "PENDING") throw BizException(400, "表决已结束")
        val me = AuthContext.get()
        val voterId = me.member?.id ?: me.admin?.memberId ?: throw BizException(401, "请先登录")
        // 法定体：村两委 5 人 + 监委会主任，按"当前在任职务"动态取票人（不再是谁登录谁都能投）
        if (!isLawfulVoter(voterId)) throw BizException(403, "只有村两委成员和监委会主任参与此项表决")
        if (voterId == req.createdBy) throw BizException(400, "发起人不能给自己投票，请等其他人表决")
        val decision = if ((body["decision"] as? String) == "REJECT") "REJECT" else "AGREE"
        val b = ballotRepo.findByRequestIdAndMemberId(id, voterId) ?: DelBallot(requestId = id, memberId = voterId)
        b.decision = decision
        b.createdAt = LocalDateTime.now()
        ballotRepo.save(b)
        s.log("删除表决", "DEL_REQUEST", id, "${s.nameOf(voterId)} 投 $decision")
        return ok(checkAndApply(req))
    }

    /** 按在任职务判断是否有票：村级组织在任职务，或监委会主任 */
    private fun isLawfulVoter(memberId: Long): Boolean {
        val held = s.posts(memberId).mapNotNull { it.post }
        if (held.any { it.contains("监委会主任") }) return true
        val villageLevel = s.units().filter { it.type == "ORG" }.mapNotNull { it.id }.toSet()
        val villagePosts = s.posts(memberId).filter { it.unitId in villageLevel }.mapNotNull { it.post }
        return villagePosts.any { it.contains("党支部") || it.contains("村委会") || it.contains("村委") }
    }

    /** 实际需要的票数：在任 6 人（村两委 5 + 监委会主任）与 get 上限取小 */
    private fun requiredVotes(req: DelRequest): Int = req.required

    private fun checkAndApply(req: DelRequest): Map<String, Any?> {
        val ballots = ballotRepo.findByRequestId(req.id!!)
        val agrees = ballots.count { it.decision == "AGREE" }
        val rejects = ballots.count { it.decision == "REJECT" }
        if (rejects > 0) {
            req.status = "REJECTED"
            req.closedAt = LocalDateTime.now()
            delRepo.save(req)
            s.log("删除表决未通过", "DEL_REQUEST", req.id, "有 $rejects 票反对")
            return mapOf("status" to "REJECTED", "agrees" to agrees, "rejects" to rejects, "required" to req.required)
        }
        if (agrees >= requiredVotes(req)) {
            req.status = "PASSED"
            req.closedAt = LocalDateTime.now()
            delRepo.save(req)
            apply(req)
            return mapOf("status" to "PASSED", "agrees" to agrees, "rejects" to rejects, "required" to req.required)
        }
        return mapOf("status" to "PENDING", "agrees" to agrees, "rejects" to rejects, "required" to req.required)
    }

    private fun apply(req: DelRequest) {
        when (req.targetType) {
            "IDEA" -> ideaRepo.findById(req.targetId).orElse(null)?.let {
                it.deleted = 1
                it.deleteReason = "经 ${req.required} 人表决通过删除"
                ideaRepo.save(it)
            }
            "IDEA_COMMENT" -> commentRepo.findById(req.targetId).orElse(null)?.let {
                it.deleted = 1
                commentRepo.save(it)
            }
            "MEMBER" -> {
                val m = memberRepo.findById(req.targetId).orElse(null)
                if (m != null) {
                    m.status = "DELETED"
                    memberRepo.save(m)
                    val devices = deviceRepo.findByMemberIdAndRevoked(m.id!!, 0)
                    for (d in devices) {
                        d.revoked = 2
                        d.revokeReason = "经集体表决删除成员"
                        deviceRepo.save(d)
                    }
                }
            }
        }
        s.log("删除表决通过并执行", "DEL_REQUEST", req.id, targetSummary(req))
    }

    /** 成员删除：管理员发起，不得单人执行，一律走 6 人表决 */
    @PostMapping("/admin/members/{id}/delete-request")
    fun memberDeleteRequest(@PathVariable id: Long, @RequestBody(required = false) body: Map<String, Any?>?): R<Map<String, Any?>> {
        val m = memberRepo.findById(id).orElseThrow { BizException(404, "成员不存在") }
        val me = AuthContext.get()
        val by = me.member?.id ?: me.admin?.memberId ?: 0
        val req = openRequest("MEMBER", id, (body?.get("reason") as? String) ?: "申请删除成员", by)
        return ok(mapOf("requestId" to req.id, "required" to req.required, "member" to s.nameOf(m.id)))
    }
}
