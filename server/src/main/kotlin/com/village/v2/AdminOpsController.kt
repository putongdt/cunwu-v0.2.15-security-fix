package com.village.v2

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.R
import com.village.common.ok
import com.village.model.AuditLog
import com.village.repo.AuditLogRepository
import com.village.repo.MemberRepository
import com.village.v2.model.EditRequest
import com.village.v2.model.SealRequest
import com.village.v2.repo.EditRequestRepository
import com.village.v2.repo.SealRequestRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import javax.imageio.ImageIO

/**
 * 管理侧杂项：
 * - 实名 / 年龄变更申请（本人不能改，超管同意才生效）
 * - 操作记录封存申请（记录不可删，只能封存，通过后公示 7 天）
 * - 服务器地址探测 + 二维码（客户端扫码自动配网）
 */
@RestController
@RequestMapping("/api")
class AdminOpsController(
    private val editRepo: EditRequestRepository,
    private val sealRepo: SealRequestRepository,
    private val memberRepo: MemberRepository,
    private val auditRepo: AuditLogRepository,
    private val s: Support,
    @Value("\${app.public-base-url:http://127.0.0.1:8080}") private val publicBaseUrl: String,
    @Value("\${app.cache-broadcast-days:90}") private val broadcastDays: Long,
    @Value("\${app.cache-chat-days:30}") private val chatDays: Long,
    @Value("\${app.max-file-mb:10}") private val maxFileMb: Int
) {

    // ---------------- 实名与年龄变更申请 ----------------

    @PostMapping("/me/edit-request")
    fun submit(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val me = AuthContext.get().requireMember()
        val field = (body["field"] as? String)?.uppercase() ?: throw BizException(400, "缺少变更字段")
        if (field !in setOf("REAL_NAME", "BIRTH_YEAR")) throw BizException(400, "只有实名与出生年需要申请变更")
        if (field == "REAL_NAME" && me.status == "ACTIVE") {
            // 允许，但要走审批
        }
        val newValue = (body["newValue"] as? String)?.trim().orEmpty()
        val reason = (body["reason"] as? String)?.trim().orEmpty()
        if (newValue.isBlank()) throw BizException(400, "请填写新内容")
        if (reason.length < 4) throw BizException(400, "请写清变更理由（至少 4 个字）")
        if (editRepo.findByMemberIdAndFieldAndStatus(me.id!!, field, "PENDING") != null) {
            throw BizException(400, "已有一条同类申请在等审批，请勿重复提交")
        }
        val old = if (field == "REAL_NAME") me.realName else me.birthYear.toString()
        val req = editRepo.save(
            EditRequest(memberId = me.id!!, field = field, oldValue = old, newValue = newValue, reason = reason)
        )
        s.log("提交资料变更", "EDIT_REQUEST", req.id, "$field: $old → $newValue")
        return ok(mapOf("id" to req.id))
    }

    @GetMapping("/me/edit-requests")
    fun mine(): R<List<Map<String, Any?>>> = ok(
        editRepo.findByMemberIdOrderByIdDesc(AuthContext.get().requireMember().id!!).map(::dto)
    )

    private fun dto(e: EditRequest) = mapOf(
        "id" to e.id, "memberId" to e.memberId, "member" to s.nameOf(e.memberId),
        "field" to e.field, "oldValue" to e.oldValue, "newValue" to e.newValue,
        "reason" to e.reason, "status" to e.status,
        "createdAt" to e.createdAt.toString(),
        "handledBy" to e.handledBy?.let { s.nameOf(it) }, "note" to e.note
    )

    @GetMapping("/admin/edit-requests")
    fun pending(): R<List<Map<String, Any?>>> = ok(editRepo.findByStatusOrderByIdAsc("PENDING").map(::dto))

    @PostMapping("/admin/edit-requests/{id}/approve")
    fun approve(@PathVariable id: Long): R<Nothing> {
        // 实名与出生年是"身份基线"，只允许超管改（原实现任何有管理入口的人都能改）
        AuthContext.get().requireSuper()
        val e = editRepo.findById(id).orElseThrow { BizException(404, "申请不存在") }
        if (e.status != "PENDING") throw BizException(400, "申请已处理")
        val m = memberRepo.findById(e.memberId).orElseThrow { BizException(404, "成员不存在") }
        when (e.field) {
            "REAL_NAME" -> {
                if (e.newValue.length > 20) throw BizException(400, "姓名过长")
                m.realName = e.newValue
            }
            "BIRTH_YEAR" -> {
                val y = e.newValue.toIntOrNull() ?: throw BizException(400, "出生年必须是数字")
                if (y < 1900 || y > LocalDateTime.now().year) throw BizException(400, "出生年不合理")
                m.birthYear = y
            }
        }
        memberRepo.save(m)
        e.status = "APPROVED"
        e.handledBy = AuthContext.get().admin?.memberId
        e.handledAt = LocalDateTime.now()
        editRepo.save(e)
        s.log("同意资料变更", "EDIT_REQUEST", id, "${s.nameOf(e.memberId)} $e.field → ${e.newValue}")
        return ok(null)
    }

    @PostMapping("/admin/edit-requests/{id}/reject")
    fun reject(@PathVariable id: Long, @RequestBody body: Map<String, Any?>): R<Nothing> {
        AuthContext.get().requireSuper()
        val e = editRepo.findById(id).orElseThrow { BizException(404, "申请不存在") }
        if (e.status != "PENDING") throw BizException(400, "申请已处理")
        e.status = "REJECTED"
        e.note = (body["note"] as? String) ?: "不符合变更条件"
        e.handledBy = AuthContext.get().admin?.memberId
        e.handledAt = LocalDateTime.now()
        editRepo.save(e)
        s.log("驳回资料变更", "EDIT_REQUEST", id, e.note ?: "")
        return ok(null)
    }

    /** 封存审批人：超管，或监委会主任（按在任职务判断，不看固定成员 id） */
    private fun requireSealApprover() {
        val c = AuthContext.get()
        if (c.isSuper) return
        val me = c.member ?: throw BizException(403, "只有超管或监委会主任可以审批封存")
        val posts = s.posts(me.id!!).mapNotNull { it.post }
        if (posts.none { it.contains("监委会主任") } && !s.hasPerm(me.id!!, Perms.REVIEW_SEAL))
            throw BizException(403, "只有超管或监委会主任可以审批封存")
    }

    // ---------------- 操作记录 ----------------

    /** 操作记录：任何登录成员可读自己的，管理岗可读全部 */
    @GetMapping("/admin/logs")
    fun logs(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "50") size: Int
    ): R<Map<String, Any?>> {
        val c = AuthContext.get()
        val mineOnly = c.member != null && !c.isSuper &&
            !s.hasPerm(c.member!!.id!!, Perms.VIEW_LOGS)
        val p = org.springframework.data.domain.PageRequest.of(
            page.coerceAtLeast(0), size.coerceIn(1, 200),
            org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "id")
        )
        val pg = if (mineOnly) auditRepo.findByActorIdOrderByIdDesc(c.member!!.id!!, p)
        else auditRepo.findAllByOrderByIdDesc(p)
        return ok(
            mapOf(
                "total" to pg.totalElements,
                "list" to pg.content.map {
                    mapOf(
                        "id" to it.id, "actorId" to it.actorId, "actor" to (it.actorId?.let { id -> s.nameOf(id) } ?: "系统"),
                        "actorType" to it.actorType, "actingPost" to it.actingPost,
                        "action" to it.action, "targetType" to it.targetType, "targetId" to it.targetId,
                        "detail" to it.detail, "ip" to it.ip, "at" to it.createdAt.toString()
                    )
                }
            )
        )
    }

    /** 申请封存：不删除、只封存；通过后公示 7 天 */
    @PostMapping("/admin/seal-requests")
    fun submitSeal(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val c = AuthContext.get()
        val meId = c.member?.id ?: c.admin?.memberId ?: 0
        val reason = (body["reason"] as? String)?.trim().orEmpty()
        if (reason.length < 4) throw BizException(400, "请写清封存理由")
        val from = (body["logFrom"] as? Number)?.toLong() ?: 0
        val to = (body["logTo"] as? Number)?.toLong() ?: Long.MAX_VALUE
        val r = sealRepo.save(SealRequest(villageId = 1, logFrom = from, logTo = to, reason = reason, createdBy = meId))
        s.log("申请封存操作记录", "SEAL", r.id, reason)
        return ok(mapOf("id" to r.id))
    }

    @GetMapping("/admin/seal-requests")
    fun seals(): R<List<Map<String, Any?>>> = ok(
        sealRepo.findByStatusOrderByIdDesc("PENDING").map {
            mapOf(
                "id" to it.id, "logFrom" to it.logFrom, "logTo" to it.logTo,
                "reason" to it.reason, "applicant" to s.nameOf(it.createdBy),
                "createdAt" to it.createdAt.toString()
            )
        }
    )

    @PostMapping("/admin/seal-requests/{id}/approve")
    fun approveSeal(@PathVariable id: Long): R<Nothing> {
        // 封存操作记录按口径由监委会把关：超管或监委会主任
        requireSealApprover()
        val r = sealRepo.findById(id).orElseThrow { BizException(404, "申请不存在") }
        if (r.status != "PENDING") throw BizException(400, "已处理")
        r.status = "APPROVED"
        r.handledBy = AuthContext.get().member?.id ?: AuthContext.get().admin?.memberId
        r.handledAt = LocalDateTime.now()
        r.publicUntil = LocalDateTime.now().plusDays(7)
        sealRepo.save(r)
        s.log("同意封存", "SEAL", id, "公示至 ${r.publicUntil}")
        return ok(null)
    }

    @PostMapping("/admin/seal-requests/{id}/reject")
    fun rejectSeal(@PathVariable id: Long): R<Nothing> {
        requireSealApprover()
        val r = sealRepo.findById(id).orElseThrow { BizException(404, "申请不存在") }
        r.status = "REJECTED"
        r.handledAt = LocalDateTime.now()
        sealRepo.save(r)
        s.log("驳回封存", "SEAL", id, r.reason)
        return ok(null)
    }

    // ---------------- 服务器探测与配网二维码 ----------------

    @GetMapping("/public/server-info")
    fun serverInfo(): R<Map<String, Any?>> = ok(
        mapOf(
            "name" to "村民议事服务端",
            "baseUrl" to publicBaseUrl,
            "apiVersion" to "1.0",
            "ts" to System.currentTimeMillis(),
            "limits" to mapOf(
                "maxFileMb" to maxFileMb,
                "broadcastCacheDays" to broadcastDays,
                "chatCacheDays" to chatDays
            )
        )
    )

    /** 返回 PNG 二维码：内容就是 baseUrl，客户端扫码后写入配置并校验 /api/public/server-info */
    @GetMapping("/public/server-qr.png")
    fun qr(): ResponseEntity<ByteArray> {
        val text = publicBaseUrl
        val size = 512
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
        val img = java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_RGB)
        for (x in 0 until size) for (y in 0 until size) {
            img.setRGB(x, y, if (matrix[x, y]) 0x000000 else 0xFFFFFF)
        }
        val out = ByteArrayOutputStream()
        ImageIO.write(img, "png", out)
        return ResponseEntity.ok()
            .contentType(MediaType.IMAGE_PNG)
            .body(out.toByteArray())
    }

    /** 服务器存储用量（2GB 上限口径） */
    @GetMapping("/admin/storage")
    fun storage(): R<Map<String, Any?>> {
        val st = storageStats
        return ok(st)
    }

    companion object {
        /** 由 QuotaService 定时刷新 */
        @Volatile
        var storageStats: Map<String, Any?> = emptyMap()
    }
}
