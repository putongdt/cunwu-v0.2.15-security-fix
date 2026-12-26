package com.village.notice

import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.R
import com.village.common.ok
import com.village.model.AuditLog
import com.village.model.Notice
import com.village.model.NoticeRead
import com.village.repo.AuditLogRepository
import com.village.repo.NoticeReadRepository
import com.village.repo.NoticeRepository
import org.springframework.data.domain.PageRequest
import org.springframework.web.bind.annotation.*

@RestController
class NoticeController(
    private val noticeRepo: NoticeRepository,
    private val readRepo: NoticeReadRepository,
    private val auditLogRepo: AuditLogRepository
) {

    /** App：公告列表（含我已读标记） */
    @GetMapping("/api/notices")
    fun list(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): R<Map<String, Any?>> {
        val me = AuthContext.get().requireMember()
        val p = noticeRepo.findByVillageIdOrderByPublishedAtDesc(
            me.villageId, PageRequest.of(page, size)
        )
        val items = p.content.map { n ->
            val read = readRepo.existsByNoticeIdAndMemberId(n.id!!, me.id!!)
            mapOf(
                "id" to n.id,
                "title" to n.title,
                "level" to n.level,
                "needReceipt" to (n.needReceipt == 1),
                "publishedAt" to n.publishedAt.toString(),
                "summary" to n.content.take(80),
                "read" to read
            )
        }
        return ok(mapOf("total" to p.totalElements, "list" to items))
    }

    /** App：公告详情 */
    @GetMapping("/api/notices/{id}")
    fun detail(@PathVariable id: Long): R<Map<String, Any?>> {
        val me = AuthContext.get().requireMember()
        val n = noticeRepo.findById(id).orElseThrow { BizException(404, "公告不存在") }
        val read = readRepo.existsByNoticeIdAndMemberId(id, me.id!!)
        return ok(
            mapOf(
                "id" to n.id, "title" to n.title, "content" to n.content,
                "level" to n.level, "needReceipt" to (n.needReceipt == 1),
                "publishedAt" to n.publishedAt.toString(),
                "publisherId" to n.publisherId, "read" to read,
                "readCount" to readRepo.countByNoticeId(id)
            )
        )
    }

    /** App：标记已读（回执） */
    @PostMapping("/api/notices/{id}/read")
    fun read(@PathVariable id: Long): R<Map<String, Any?>> {
        val me = AuthContext.get().requireMember()
        if (!readRepo.existsByNoticeIdAndMemberId(id, me.id!!)) {
            readRepo.save(NoticeRead(noticeId = id, memberId = me.id!!))
        }
        return ok(mapOf("readCount" to readRepo.countByNoticeId(id)))
    }

    // ---------------- 管理端 ----------------

    @PostMapping("/api/admin/notice")
    fun publish(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val admin = AuthContext.get().requireAdmin()
        val title = (body["title"] as? String)?.trim().orEmpty()
        val content = (body["content"] as? String)?.trim().orEmpty()
        if (title.isBlank() || content.isBlank()) throw BizException(400, "标题和内容不能为空")
        val n = Notice(
            villageId = 1,
            groupId = (body["groupId"] as? Number)?.toLong(),
            title = title,
            content = content,
            level = (body["level"] as? String) ?: "NORMAL",
            needReceipt = if (body["needReceipt"] == true) 1 else 0,
            publisherId = admin.id!!
        )
        noticeRepo.save(n)
        auditLogRepo.save(
            AuditLog(actorId = admin.id, actorType = "ADMIN", action = "PUBLISH_NOTICE",
                targetType = "NOTICE", targetId = n.id, detail = title)
        )
        return ok(mapOf("id" to n.id, "msg" to "已发布"))
    }

    @GetMapping("/api/admin/notices")
    fun adminList(): R<List<Map<String, Any?>>> {
        val p = noticeRepo.findByVillageIdOrderByPublishedAtDesc(1, PageRequest.of(0, 100))
        return ok(p.content.map {
            mapOf(
                "id" to it.id, "title" to it.title, "level" to it.level,
                "needReceipt" to (it.needReceipt == 1),
                "publishedAt" to it.publishedAt.toString(),
                "readCount" to readRepo.countByNoticeId(it.id!!)
            )
        })
    }

    @DeleteMapping("/api/admin/notice/{id}")
    fun delete(@PathVariable id: Long): R<Nothing> {
        AuthContext.get().requireAdmin()
        noticeRepo.deleteById(id)
        return ok(null)
    }
}
