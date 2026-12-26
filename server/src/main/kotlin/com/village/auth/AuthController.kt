package com.village.auth

import com.village.common.AuthContext
import com.village.common.R
import com.village.common.ok
import com.village.repo.DeviceRepository
import com.village.repo.MemberRepository
import com.village.repo.VGroupRepository
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api")
class AuthController(
    private val authService: AuthService,
    private val memberRepo: MemberRepository,
    private val deviceRepo: DeviceRepository,
    private val groupRepo: VGroupRepository
) {

    /** 注册：无密码，提交后进入待审核 */
    @PostMapping("/auth/register")
    fun register(@RequestBody req: RegisterReq): R<Map<String, Any?>> = ok(authService.register(req))

    /** 轮询审核结果；ACTIVE 时下发设备令牌 */
    @GetMapping("/auth/status")
    fun status(@RequestParam deviceId: String): R<Map<String, Any?>> = ok(authService.status(deviceId))

    /** 老成员换机/重装：为新设备提交审核 */
    @PostMapping("/auth/reverify")
    fun reverify(@RequestBody req: MigrateReq): R<Map<String, Any?>> =
        ok(authService.reverifyByPhone(req.phone, req.deviceId, req.deviceName))

    /** 生成一机迁移码（6 位，10 分钟有效） */
    @PostMapping("/auth/migrate-code")
    fun migrateCode(): R<Map<String, Any?>> =
        ok(authService.genMigrateCode(AuthContext.get().requireMember().id!!))

    /** 新机输入迁移码，继承身份，旧设备自动失效 */
    @PostMapping("/auth/migrate")
    fun migrate(@RequestBody req: MigrateReq): R<Map<String, Any?>> = ok(authService.migrate(req))

    /** 当前登录成员 */
    @GetMapping("/me")
    fun me(): R<Map<String, Any?>> {
        val m = AuthContext.get().requireMember()
        return ok(
            mapOf(
                "id" to m.id,
                "nickname" to m.nickname,
                "realName" to m.realName,
                "phoneMasked" to maskPhone(m.phone),
                "birthYear" to m.birthYear,
                "age" to (java.time.LocalDateTime.now().year - m.birthYear),
                "gender" to m.gender,
                "groupId" to m.groupId,
                "socialAccount" to m.socialAccount,
                "email" to m.email,
                "intro" to m.intro,
                "avatarUrl" to m.avatarUrl,
                "isAuditor" to (m.isAuditor == 1),
                "auditorScope" to m.auditorScope,
                "status" to m.status
            )
        )
    }

    /** 修改可自由编辑的资料（真名、手机号、组不在此处改） */
    @PostMapping("/me")
    fun updateMe(@RequestBody body: Map<String, String?>): R<Nothing> {
        val m = AuthContext.get().requireMember()
        body["nickname"]?.takeIf { it.isNotBlank() }?.let { m.nickname = it.trim() }
        body["socialAccount"]?.let { m.socialAccount = it }
        body["email"]?.let { m.email = it }
        body["intro"]?.let { m.intro = it }
        body["avatarUrl"]?.let { m.avatarUrl = it }
        memberRepo.save(m)
        return ok(null)
    }

    /** 退出登录（解绑本设备，下次需重新核验） */
    @PostMapping("/auth/logout")
    fun logout(): R<Nothing> {
        val c = AuthContext.get()
        val d = deviceRepo.findByDeviceId(c.deviceId ?: "") ?: return ok(null)
        d.revoked = 2
        d.revokeReason = "用户主动退出"
        deviceRepo.save(d)
        return ok(null)
    }

    /** 村民小组列表（注册时选择） */
    @GetMapping("/public/groups")
    fun groups(): R<List<Map<String, Any?>>> =
        ok(groupRepo.findAll().map { mapOf("id" to it.id, "name" to it.name) })

    private fun maskPhone(p: String) =
        if (p.length >= 7) p.substring(0, 3) + "****" + p.substring(p.length - 4) else p
}
