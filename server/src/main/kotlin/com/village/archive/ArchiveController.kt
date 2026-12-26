package com.village.archive

import com.fasterxml.jackson.databind.ObjectMapper
import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.R
import com.village.common.ok
import com.village.model.ArchiveBatch
import com.village.model.Attachment
import com.village.repo.*
import org.springframework.beans.factory.annotation.Value
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import java.io.File
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.IIOException
import kotlin.io.path.Path

/**
 * 归档：公共数据上限 10GB，到 5GB 提示导出。
 * 导出为单个 zip（含 JSON 快照 + 附件 + 校验清单），下载到村委电脑保存；
 * 校验通过后才允许清理服务器上的原文件。
 */
@RestController
@RequestMapping("/api")
class ArchiveController(
    private val attachmentRepo: AttachmentRepository,
    private val memberRepo: MemberRepository,
    private val noticeRepo: NoticeRepository,
    private val agendaRepo: AgendaRepository,
    private val optionRepo: AgendaOptionRepository,
    private val voteRepo: VoteRepository,
    private val chatRepo: ChatMessageRepository,
    private val batchRepo: ArchiveBatchRepository,
    private val auditLogRepo: AuditLogRepository,
    private val mapper: ObjectMapper,
    @Value("\${app.storage-root:/data/village/storage}") private val storageRoot: String,
    @Value("\${app.data-limit-bytes:10737418240}") private val limitBytes: Long,
    @Value("\${app.archive-trigger-bytes:5368709120}") private val triggerBytes: Long,
    @Value("\${app.max-file-mb:10}") private val maxFileMb: Long,
    private val channelAccess: com.village.chat.ChannelAccess
) {

    private val maxFileBytes: Long get() = maxFileMb * 1024 * 1024

    /** 容量状态（PC 后台首页红黄绿灯） */
    @GetMapping("/admin/archive/status")
    fun status(): R<Map<String, Any?>> {
        AuthContext.get().requireAdmin()
        val used = attachmentRepo.sumAllSize()
        return ok(
            mapOf(
                "usedBytes" to used,
                "usedMb" to used / 1024 / 1024,
                "limitBytes" to limitBytes,
                "limitGb" to limitBytes / 1024 / 1024 / 1024,
                "triggerBytes" to triggerBytes,
                "triggerGb" to triggerBytes / 1024 / 1024 / 1024,
                "needArchive" to (used >= triggerBytes),
                "overLimit" to (used >= limitBytes),
                "fileCount" to attachmentRepo.count(),
                "batches" to batchRepo.findAllByOrderByIdDesc().map(::batchVo)
            )
        )
    }

    /** 导出归档包（生成 zip 到 storage/archive/，返回下载地址与校验值） */
    @PostMapping("/admin/archive/export")
    fun export(): R<Map<String, Any?>> {
        val admin = AuthContext.get().requireAdmin()
        val now = LocalDateTime.now()
        val batchNo = "AR" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
        val dir = File(storageRoot, "archive").apply { mkdirs() }
        val zipFile = File(dir, "$batchNo.zip")

        val attachments = attachmentRepo.findByArchiveBatchIdIsNull()
        val manifest = StringBuilder()
        var totalSize = 0L

        ZipOutputStream(zipFile.outputStream().buffered()).use { zos ->
            // 1) 业务数据快照
            put(zos, "data/members.json", mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(
                memberRepo.findAll().map {
                    mapOf("id" to it.id, "nickname" to it.nickname, "realName" to it.realName,
                        "phone" to it.phone, "birthYear" to it.birthYear, "status" to it.status,
                        "groupId" to it.groupId, "verifyMethod" to it.verifyMethod,
                        "verifiedBy" to it.verifiedBy, "verifiedAt" to it.verifiedAt?.toString())
                }
            ))
            put(zos, "data/notices.json", mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(
                noticeRepo.findAll().map {
                    mapOf("id" to it.id, "title" to it.title, "content" to it.content,
                        "level" to it.level, "publishedAt" to it.publishedAt.toString())
                }
            ))
            put(zos, "data/agendas.json", mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(
                agendaRepo.findAll().map { a ->
                    mapOf("id" to a.id, "title" to a.title, "content" to a.content,
                        "startAt" to a.startAt.toString(), "endAt" to a.endAt.toString(),
                        "status" to a.status,
                        "options" to optionRepo.findByAgendaIdOrderBySortAsc(a.id!!).map { o ->
                            mapOf("id" to o.id, "label" to o.label,
                                "count" to voteRepo.countGroupByOption(a.id!!)
                                    .firstOrNull { (it[0] as Number).toLong() == o.id }?.get(1))
                        })
                }
            ))
            put(zos, "data/votes.json", mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(
                voteRepo.findAll().map {
                    mapOf("agendaId" to it.agendaId, "memberId" to it.memberId,
                        "optionId" to it.optionId, "deviceId" to it.deviceId,
                        "ip" to it.ip, "createdAt" to it.createdAt.toString())
                }
            ))
            put(zos, "data/chat.json", mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(
                chatRepo.findAll().map {
                    mapOf("channelId" to it.channelId, "senderId" to it.senderId,
                        "msgType" to it.msgType, "content" to it.content,
                        "createdAt" to it.createdAt.toString())
                }
            ))

            // 2) 附件原文件
            attachments.forEach { a ->
                if (a.filePath.isBlank()) return@forEach
                val f = File(storageRoot, a.filePath)
                if (!f.exists()) return@forEach
                val entry = "files/${safeDir(a.bizType)}/${a.id}_${safeExt(a.fileName)}"
                zos.putNextEntry(ZipEntry(entry))
                f.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
                totalSize += f.length()
                manifest.append("${a.md5}  ${f.length()}  $entry\n")
            }

            // 3) 校验清单
            val head = """
                |归档批次：$batchNo
                |导出时间：$now
                |导出人：${admin.displayName}
                |附件数量：${attachments.size}
                |附件总字节：$totalSize
                |说明：本包为公共数据快照，含成员档案、公告、议题与意见记录、群聊记录及附件。
                |      解压后核对 checksums.md5，逐条比对再删除服务器数据。
                |""".trimMargin()
            put(zos, "README.txt", head.toByteArray())
            put(zos, "checksums.md5", manifest.toString().toByteArray())
        }

        val checksum = sha256(zipFile)
        val batch = batchRepo.save(
            ArchiveBatch(
                villageId = 1, batchNo = batchNo,
                // 原来硬写 now-2年：现在取库里最早一条记录的时间（没有记录则用创建当天）
                fromTime = chatRepo.findFirstByOrderByIdAsc()?.createdAt
                    ?: attachments.firstOrNull()?.createdAt ?: now.toLocalDate().atStartOfDay(), toTime = now,
                fileCount = attachments.size, sizeBytes = totalSize,
                checksum = checksum, status = "EXPORTED",
                exportedBy = admin.id!!, exportedAt = now
            )
        )
        // 记录附件归属，便于校验后清理
        attachments.forEach { it.archiveBatchId = batch.id; attachmentRepo.save(it) }

        auditLogRepo.save(
            com.village.model.AuditLog(
                actorId = admin.id, actorType = "ADMIN", action = "ARCHIVE_EXPORT",
                targetType = "ARCHIVE", targetId = batch.id,
                detail = "$batchNo 附件${attachments.size}个 共${totalSize / 1024 / 1024}MB"
            )
        )

        return ok(
            mapOf(
                "id" to batch.id, "batchNo" to batchNo,
                "fileCount" to attachments.size,
                "sizeMb" to totalSize / 1024 / 1024,
                "checksum" to checksum,
                "downloadUrl" to "/api/admin/archive/${batch.id}/download",
                "serverPath" to zipFile.absolutePath,
                "msg" to "导出完成，请在 PC 端下载并保存到村委电脑，核对无误后再清理"
            )
        )
    }

    /** 校验：包存在、字节数一致，标记 VERIFIED */
    @PostMapping("/admin/archive/{id}/verify")
    fun verify(@PathVariable id: Long): R<Map<String, Any?>> {
        AuthContext.get().requireAdmin()
        val b = batchRepo.findById(id).orElseThrow { BizException(404, "批次不存在") }
        val f = File(storageRoot, "archive/${b.batchNo}.zip")
        if (!f.exists()) throw BizException(400, "归档包不存在，请先导出")
        val sum = sha256(f)
        if (sum != b.checksum) throw BizException(400, "校验失败：归档包内容与导出时不一致，请重新导出")
        b.status = "VERIFIED"
        batchRepo.save(b)
        return ok(mapOf("msg" to "校验通过，可清理服务器数据", "checksum" to sum))
    }

    /** 清理：仅 VERIFIED 批次可执行，删除附件文件并置空路径（元数据保留可查） */
    @PostMapping("/admin/archive/{id}/purge")
    fun purge(@PathVariable id: Long): R<Map<String, Any?>> {
        AuthContext.get().requireAdmin()
        val b = batchRepo.findById(id).orElseThrow { BizException(404, "批次不存在") }
        if (b.status != "VERIFIED") throw BizException(400, "请先完成校验再清理")

        var deleted = 0
        var freed = 0L
        attachmentRepo.findByArchiveBatchId(id)
            .forEach { a ->
                val f = File(storageRoot, a.filePath)
                if (f.exists()) {
                    freed += f.length()
                    if (f.delete()) deleted++
                }
                a.filePath = ""
                attachmentRepo.save(a)
            }
        b.status = "PURGED"
        b.purgeAt = LocalDateTime.now()
        batchRepo.save(b)
        return ok(mapOf("deleted" to deleted, "freedMb" to freed / 1024 / 1024, "msg" to "已清理，元数据保留"))
    }

    /** 下载归档包 */
    @GetMapping("/admin/archive/{id}/download")
    fun download(@PathVariable id: Long): org.springframework.http.ResponseEntity<org.springframework.core.io.Resource> {
        AuthContext.get().requireAdmin()
        val b = batchRepo.findById(id).orElseThrow { BizException(404, "批次不存在") }
        val f = File(storageRoot, "archive/${b.batchNo}.zip")
        if (!f.exists()) throw BizException(404, "文件已被移动或删除")
        return org.springframework.http.ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=\"${b.batchNo}.zip\"")
            .header("Content-Type", "application/zip")
            .body(org.springframework.core.io.FileSystemResource(f))
    }

    // ---------------- 附件上传 ----------------

    @PostMapping("/files")
    fun upload(
        @RequestParam("file") file: MultipartFile,
        @RequestParam("bizType") bizType: String,
        @RequestParam("bizId") bizId: Long
    ): R<Map<String, Any?>> {
        val me = AuthContext.get().requireDeviceMember()
        val used = attachmentRepo.sumActiveSize()
        if (used + file.size > limitBytes) {
            throw BizException(400, "公共数据已达上限，请管理员先归档清理后再上传")
        }
        // 1) bizType 必须是白名单枚举，不能直接拼进路径（原实现可 ../ 穿越）
        val type = bizType.lowercase()
        if (type !in BIZ_TYPES) throw BizException(400, "不支持的业务类型：$bizType")
        if (bizId <= 0) throw BizException(400, "业务编号不正确")
        if (file.size <= 0) throw BizException(400, "文件为空")
        if (file.size > maxFileBytes) throw BizException(400, "单个文件不能超过 ${maxFileBytes / 1024 / 1024}MB")

        // 2) 扩展名白名单 + 统一改名（原名只留作展示，不进磁盘路径）
        val original = (file.originalFilename ?: "file").substringAfterLast('/').substringAfterLast('\\')
        val ext = original.substringAfterLast('.', "").lowercase()
        if (ext !in ALLOWED_EXT) throw BizException(400, "不允许的文件类型（$ext）。可传图片、PDF、Word/Excel、文本、zip")
        val ym = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM"))
        val rel = "$type/$ym/${System.currentTimeMillis()}_${(100000..999999).random()}.$ext"

        // 3) 落地路径必须仍在 storage-root 内（双保险）
        val root = File(storageRoot).canonicalFile
        val target = File(root, rel).canonicalFile
        if (!target.path.startsWith(root.path + File.separator)) throw BizException(400, "文件路径非法")
        target.parentFile.mkdirs()
        file.transferTo(target)

        // 4) MD5 流式计算，不把文件读进内存
        val md5 = digestOf(target, "MD5")
        val a = attachmentRepo.save(
            Attachment(
                bizType = type, bizId = bizId, fileName = original.take(120),
                filePath = rel, fileSize = target.length(), md5 = md5, uploaderId = me.id!!
            )
        )
        return ok(mapOf("id" to a.id, "url" to "/api/files/${a.id}", "size" to a.fileSize))
    }

    /**
     * 附件下载：必须带令牌（村民令牌即可，但要能访问该业务对象）。
     * nginx 上的 /files/ 已改成 internal，只能由这里 X-Accel-Redirect 放出，
     * 浏览器直接敲 /files/... 一律 404，杜绝"上传 HTML/SVG 变成存储型 XSS"。
     */
    @GetMapping("/files/{id}")
    fun downloadFile(@PathVariable id: Long): org.springframework.http.ResponseEntity<org.springframework.core.io.Resource> {
        val me = AuthContext.get().requireDeviceMember()
        val a = attachmentRepo.findById(id).orElseThrow { BizException(404, "文件不存在") }
        if (!canReadAttachment(a, me.id!!)) throw BizException(403, "无权下载该文件")
        if (a.filePath.isBlank()) throw BizException(410, "该文件已归档清理，请向村委索取归档包")
        val root = File(storageRoot).canonicalFile
        val f = File(root, a.filePath).canonicalFile
        if (!f.path.startsWith(root.path + File.separator) || !f.exists()) throw BizException(404, "文件不存在")

        // 可执行/可渲染的类型一律当附件下载，绝不在浏览器里直接打开
        val ext = f.extension.lowercase()
        val inline = ext in setOf("jpg", "jpeg", "png", "gif", "webp", "pdf")
        val disposition = if (inline) "inline" else "attachment"
        val safeName = java.net.URLEncoder.encode(a.fileName.ifBlank { "file.$ext" }, "UTF-8").replace("+", "%20")
        return org.springframework.http.ResponseEntity.ok()
            .header("Content-Disposition", "$disposition; filename*=UTF-8''$safeName")
            .header("X-Content-Type-Options", "nosniff")
            .header("Content-Security-Policy", "default-src 'none'; sandbox")
            .header("Content-Type", contentTypeOf(ext))
            .body(org.springframework.core.io.FileSystemResource(f))
    }

    /** 附件归属：按业务类型判断调用者是否有权查看 */
    private fun canReadAttachment(a: Attachment, memberId: Long): Boolean {
        // 公告、议题：全村可看；聊天/会话：必须是会话成员；其余：仅上传者本人或管理员
        return when (a.bizType) {
            "notice", "agenda", "idea" -> true
            "chat", "session" -> {
                val ch = a.bizId
                val r = channelAccess.check(ch, memberId)
                r.ok
            }
            else -> a.uploaderId == memberId
        }
    }

    private fun contentTypeOf(ext: String): String = when (ext) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "pdf" -> "application/pdf"
        "txt", "md", "csv" -> "text/plain; charset=utf-8"
        "zip" -> "application/zip"
        "doc" -> "application/msword"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xls" -> "application/vnd.ms-excel"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        else -> "application/octet-stream"
        // 注意：html / svg / js 不在白名单，也不会以 text/html 或 image/svg+xml 返回
    }

    private fun batchVo(b: ArchiveBatch) = mapOf(
        "id" to b.id, "batchNo" to b.batchNo, "fileCount" to b.fileCount,
        "sizeMb" to b.sizeBytes / 1024 / 1024, "status" to b.status,
        "exportedAt" to b.exportedAt.toString(), "purgeAt" to b.purgeAt?.toString(),
        "checksum" to b.checksum
    )

    private fun put(zos: ZipOutputStream, name: String, bytes: ByteArray) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(bytes)
        zos.closeEntry()
    }

    /** 流式摘要：GB 级 zip 不再一次性读进内存 */
    private fun digestOf(f: File, algo: String): String {
        val md = MessageDigest.getInstance(algo)
        f.inputStream().use { ins ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun sha256(f: File): String = digestOf(f, "SHA-256")

    private fun safeDir(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9_-]"), "").ifBlank { "other" }

    private fun safeExt(name: String): String {
        val e = name.substringAfterLast('.', "bin").lowercase().replace(Regex("[^a-z0-9]"), "")
        return if (e.isBlank()) "bin" else e.take(8)
    }

    companion object {
        private val BIZ_TYPES = setOf("notice", "agenda", "chat", "session", "idea", "member", "other")
        private val ALLOWED_EXT = setOf(
            "jpg", "jpeg", "png", "gif", "webp", "bmp",
            "pdf", "txt", "md", "csv",
            "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "zip", "7z", "rar",
            "mp3", "m4a", "amr", "wav", "aac",
            "mp4", "mov", "3gp"
        )
    }
}
