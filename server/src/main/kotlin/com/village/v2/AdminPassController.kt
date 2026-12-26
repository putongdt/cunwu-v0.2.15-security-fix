package com.village.v2

import com.village.auth.TokenService
import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.R
import com.village.common.ok
import com.village.repo.AdminUserRepository
import com.village.v2.model.PassReset
import com.village.v2.repo.PassResetRepository
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*
import java.security.SecureRandom
import java.time.LocalDateTime

/**
 * 超管密码策略：首登强制改密 + 双人重置
 *
 * - 新建/重置后的密码为临时密码，mustChangePass=1，本人下次登录必须先改
 * - 改密规则：至少 8 位，同时含字母和数字，且不能与当前密码相同
 * - 忘记密码：由另一名超管发起重置申请，再一名超管确认（发起人不可是目标本人，也不可自己确认）
 *   重置后给出临时密码，本人登录后强制改密
 */
@RestController
@RequestMapping("/api/admin/pass")
class AdminPassController(
    private val adminRepo: AdminUserRepository,
    private val resetRepo: PassResetRepository,
    private val tokenService: TokenService
) {

    /** 与 AuthService 保持一致：BCrypt */
    private val encoder: PasswordEncoder = BCryptPasswordEncoder()
    private val rnd = SecureRandom()

    private fun checkStrong(p: String): String? {
        if (p.length < 8) return "至少 8 位"
        if (!p.any { it.isLetter() } || !p.any { it.isDigit() }) return "要同时含字母和数字"
        return null
    }

    /** 我是否必须先改密 */
    @GetMapping("/state")
    fun state(): R<Map<String, Any?>> {
        val a = AuthContext.get().requireAdmin()
        return ok(mapOf("mustChangePass" to (a.mustChangePass == 1), "displayName" to a.displayName))
    }

    /** 首次登录强制改密（或日常改密，需给旧密码） */
    @PostMapping("/change")
    @Transactional
    fun change(@RequestBody body: Map<String, String?>): R<Map<String, Any?>> {
        val a = AuthContext.get().requireAdmin()
        val old = body["oldPassword"] ?: ""
        val neu = (body["newPassword"] ?: "").trim()
        if (!encoder.matches(old, a.passwordHash)) throw BizException(400, "当前密码不正确")
        checkStrong(neu)?.let { throw BizException(400, "新密码不合格：$it") }
        if (encoder.matches(neu, a.passwordHash)) throw BizException(400, "新密码不能和当前密码相同")
        a.passwordHash = encoder.encode(neu)
        a.mustChangePass = 0
        a.passwordChangedAt = LocalDateTime.now()
        adminRepo.save(a)
        // 改密后把该账号所有旧会话踢掉，只保留本次新签发的令牌
        tokenService.revokeAdminSessions(a.id!!)
        return ok(mapOf("msg" to "密码已修改，其他设备的管理登录已失效", "token" to tokenService.issueAdminToken(a)))
    }

    /** 发起重置（目标可以是自己以外的人，也可以是自己——但必须由别人确认） */
    @PostMapping("/reset-request")
    @Transactional
    fun request(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val me = AuthContext.get().requireSuper()
        val targetId = (body["targetAdminId"] as? Number)?.toLong()
            ?: throw BizException(400, "请选择要重置的超管")
        val target = adminRepo.findById(targetId).orElseThrow { BizException(404, "超管不存在") }
        if (target.id == me.id) throw BizException(400, "不能自己重置自己的密码，请让另外两名超管操作")
        if (resetRepo.findFirstByTargetAdminIdAndState(targetId, "PENDING") != null)
            throw BizException(400, "已有待确认的重置申请，等另一名超管确认后再发")
        val r = resetRepo.save(
            PassReset(
                targetAdminId = targetId, targetName = target.displayName,
                requestedBy = me.id ?: 0, requestedByName = me.displayName
            )
        )
        return ok(mapOf("id" to r.id, "msg" to "已发起重置申请，需另一名超管确认后生效"))
    }

    @GetMapping("/reset-requests")
    fun pending(): R<List<Map<String, Any?>>> {
        AuthContext.get().requireSuper()
        return ok(resetRepo.findByStateOrderByIdDesc("PENDING").map {
            mapOf(
                "id" to it.id, "target" to it.targetName, "targetAdminId" to it.targetAdminId,
                "requestedBy" to it.requestedByName, "requestedAt" to it.requestedAt.toString()
            )
        })
    }

    /** 另一名超管确认：生成临时密码，本人下次登录强制改密；发起人不能自己确认 */
    @PostMapping("/reset-confirm")
    @Transactional
    fun confirm(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val me = AuthContext.get().requireSuper()
        val id = (body["requestId"] as? Number)?.toLong() ?: throw BizException(400, "缺少申请编号")
        val r = resetRepo.findById(id).orElseThrow { BizException(404, "申请不存在") }
        if (r.state != "PENDING") throw BizException(400, "这条申请已经处理过了")
        if (r.requestedBy == me.id) throw BizException(400, "发起人不能自己确认，换另一名超管确认")
        if (r.targetAdminId == me.id) throw BizException(400, "不能确认重置自己的密码")
        val target = adminRepo.findById(r.targetAdminId).orElseThrow { BizException(404, "超管不存在") }
        val temp = "cz" + (100000 + rnd.nextInt(900000))
        target.passwordHash = encoder.encode(temp)
        target.mustChangePass = 1
        adminRepo.save(target)
        r.state = "DONE"
        r.confirmedBy = me.id
        r.confirmedByName = me.displayName
        r.confirmedAt = LocalDateTime.now()
        r.tempHash = target.passwordHash
        resetRepo.save(r)
        tokenService.revokeAdminSessions(target.id!!)
        return ok(mapOf("msg" to "已重置，临时密码只显示这一次；该账号已登录的管理会话全部失效", "tempPassword" to temp, "target" to target.displayName))
    }

    @PostMapping("/reset-cancel/{id}")
    @Transactional
    fun cancel(@PathVariable id: Long): R<Map<String, Any?>> {
        val me = AuthContext.get().requireSuper()
        val r = resetRepo.findById(id).orElseThrow { BizException(404, "申请不存在") }
        if (r.state != "PENDING") throw BizException(400, "已经处理过了")
        // requireSuper() 已保证是超管，这里不用再判断 isSuper（原判断恒真，是死代码）
        if (r.requestedBy != me.id && r.confirmedBy != me.id)
            throw BizException(403, "只有发起人或确认人可以撤回")
        r.state = "CANCELLED"
        resetRepo.save(r)
        return ok(mapOf("msg" to "已撤回"))
    }
}
