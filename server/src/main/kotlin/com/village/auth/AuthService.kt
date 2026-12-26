package com.village.auth

import com.village.common.BizException
import com.village.model.AuditLog
import com.village.model.Device
import com.village.model.Member
import com.village.model.MigrateCode
import com.village.repo.AuditLogRepository
import com.village.repo.AdminUserRepository
import com.village.repo.DeviceRepository
import com.village.repo.MemberRepository
import com.village.repo.MigrateCodeRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.SecureRandom
import java.time.LocalDateTime

data class RegisterReq(
    val nickname: String = "",
    val realName: String = "",
    val phone: String = "",
    val birthYear: Int = 0,
    val gender: Int = 0,
    val groupId: Long? = null,
    val socialAccount: String? = null,
    val email: String? = null,
    val intro: String? = null,
    val deviceId: String = "",
    val deviceName: String? = null
)

data class MigrateReq(
    val phone: String = "",
    val code: String = "",
    val deviceId: String = "",
    val deviceName: String? = null
)

data class DeviceReq(val deviceId: String = "", val deviceName: String? = null)

@Service
class AuthService(
    private val memberRepo: MemberRepository,
    private val deviceRepo: DeviceRepository,
    private val migrateCodeRepo: MigrateCodeRepository,
    private val adminRepo: AdminUserRepository,
    private val auditLogRepo: AuditLogRepository,
    private val tokenService: TokenService,
    private val rateLimiter: com.village.common.RateLimiter,
    @Value("\${app.village-id:1}") private val villageId: Long,
    @Value("\${app.migrate-code-ttl-minutes:10}") private val migrateTtlMinutes: Long
) {
    private val rnd = SecureRandom()
    private val encoder = BCryptPasswordEncoder()

    private val phoneRegex = Regex("^1[3-9]\\d{9}$")

    // ---------------- 注册（无密码，人工审核后激活） ----------------

    @Transactional
    fun register(req: RegisterReq): Map<String, Any?> {
        if (req.nickname.isBlank()) throw BizException(400, "请填写昵称")
        if (req.realName.isBlank()) throw BizException(400, "请填写真实姓名")
        if (!phoneRegex.matches(req.phone)) throw BizException(400, "手机号格式不正确")
        val thisYear = LocalDateTime.now().year
        if (req.birthYear < 1900 || req.birthYear > thisYear) throw BizException(400, "请填写正确的出生年份")
        if (req.deviceId.isBlank()) throw BizException(400, "设备标识缺失")
        if (memberRepo.existsByPhone(req.phone)) {
            throw BizException(409, "该手机号已注册，换手机请使用「迁移码」")
        }

        val m = Member(
            villageId = villageId,
            groupId = req.groupId,
            nickname = req.nickname.trim(),
            realName = req.realName.trim(),
            phone = req.phone,
            birthYear = req.birthYear,
            gender = req.gender,
            socialAccount = req.socialAccount,
            email = req.email,
            intro = req.intro,
            status = "PENDING"
        )
        memberRepo.save(m)

        // 预生成令牌但设备先置为待激活（revoked=1），审核通过后才可用
        val token = tokenService.newToken()
        val d = Device(
            memberId = m.id!!,
            deviceId = req.deviceId,
            deviceName = req.deviceName,
            tokenHash = tokenService.sha256(token),
            revoked = 1,
            revokeReason = "待审核"
        )
        deviceRepo.save(d)
        tokenService.stashIssueToken(req.deviceId, token)

        log("REGISTER", m.id, "${m.realName} 提交注册申请（组：${req.groupId ?: "-"}）")
        return mapOf("status" to "PENDING", "memberId" to m.id, "msg" to "已提交，等待村干部审核")
    }

    /**
     * 轮询审核结果。返回 PENDING 时客户端停留在等待页；
     * 返回 ACTIVE 时下发设备令牌，客户端写入 Keystore 后进入首页。
     */
    fun status(deviceId: String): Map<String, Any?> {
        val d = deviceRepo.findByDeviceId(deviceId) ?: throw BizException(404, "未找到注册记录，请重新注册")
        val m = memberRepo.findById(d.memberId).orElseThrow { BizException(404, "成员不存在") }

        return when {
            m.status == "DISABLED" -> mapOf("status" to "DISABLED", "msg" to "账号已被停用，请联系村干部")
            m.status == "PENDING" -> mapOf("status" to "PENDING", "msg" to "已提交，等待村干部审核")
            // 老成员换机：成员已激活，但这台设备还在等审核
            d.revoked == 1 -> mapOf(
                "status" to "PENDING_DEVICE",
                "msg" to "新设备待审核；若旧手机还能用，请用「迁移码」直接迁移",
                "memberId" to m.id
            )
            d.revoked == 2 -> mapOf("status" to "DEVICE_REVOKED", "msg" to "该设备已被解绑，请重新核验")
            m.status == "DELETED" -> mapOf("status" to "DELETED", "msg" to "账号已被删除，如需恢复请联系村委会")
            else -> {
                // 限速：同一设备 1 分钟最多轮询 30 次，避免被用来反复领取
                if (!rateLimiter.allow("status:$deviceId", 30, 60)) {
                    throw BizException(429, "查询过于频繁，请稍后再试")
                }
                if (tokenService.hasPendingToken(deviceId)) {
                    // 一次性：取走立即失效，之后重复轮询只会得到"已登录"
                    val token = tokenService.takeIssueToken(deviceId)!!
                    log("LOGIN", m.id, "设备登录：${d.deviceName ?: deviceId}")
                    mapOf("status" to "ACTIVE", "token" to token, "memberId" to m.id, "issued" to true)
                } else {
                    mapOf(
                        "status" to "ACTIVE",
                        "msg" to "该设备已登录过。令牌只下发一次，若已丢失请用迁移码或在旧机上重新生成",
                        "memberId" to m.id,
                        "issued" to false
                    )
                }
            }
        }
    }

    /** 老成员换机/重装：为新设备提交一次审核申请 */
    @Transactional
    fun reverifyByPhone(phone: String, deviceId: String, deviceName: String?): Map<String, Any?> {
        if (deviceId.isBlank()) throw BizException(400, "设备标识缺失")
        val m = memberRepo.findByPhone(phone) ?: throw BizException(404, "该手机号未注册，请先注册")
        val exist = deviceRepo.findByDeviceId(deviceId)
        if (exist != null && exist.revoked == 0) return mapOf("status" to "ACTIVE", "msg" to "该设备已绑定")
        val token = tokenService.newToken()
        val d = exist ?: Device(memberId = m.id!!, deviceId = deviceId, deviceName = deviceName)
        d.memberId = m.id!!
        d.deviceName = deviceName
        d.tokenHash = tokenService.sha256(token)
        d.revoked = 1
        d.revokeReason = "待审核（换机）"
        deviceRepo.save(d)
        tokenService.stashIssueToken(deviceId, token)
        log("REVERIFY", m.id, "申请新设备绑定：${deviceName ?: deviceId}")
        return mapOf("status" to "PENDING_DEVICE", "msg" to "已提交，等待审核")
    }

    // ---------------- 一机迁移码 ----------------

    @Transactional
    fun genMigrateCode(memberId: Long): Map<String, Any?> {
        // 8 位字母 + 数字（36^8 ≈ 2.8 万亿），10 分钟有效，错 5 次作废
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = (1..8).map { alphabet[rnd.nextInt(alphabet.length)] }.joinToString("")
        migrateCodeRepo.save(
            MigrateCode(
                memberId = memberId,
                code = code,
                expireAt = LocalDateTime.now().plusMinutes(migrateTtlMinutes),
                used = 0
            )
        )
        log("MIGRATE_CODE", memberId, "生成迁移码")
        return mapOf("code" to code, "expireMinutes" to migrateTtlMinutes)
    }

    @Transactional
    fun migrate(req: MigrateReq): Map<String, Any?> {
        if (req.deviceId.isBlank()) throw BizException(400, "设备标识缺失")
        // 按手机号 + 设备双维度限速：10 分钟内最多 5 次，超限锁 10 分钟
        if (!rateLimiter.allow("migrate:${req.phone}", 5, 600, 600) ||
            !rateLimiter.allow("migrate-dev:${req.deviceId}", 10, 600, 600)
        ) throw BizException(429, "尝试过于频繁，请 10 分钟后再试")

        val m = memberRepo.findByPhone(req.phone) ?: throw BizException(404, "该手机号未注册")
        val latest = migrateCodeRepo.findTopByMemberIdAndUsedOrderByIdDesc(m.id!!, 0)
            ?: throw BizException(400, "没有可用的迁移码，请在旧手机上重新生成")
        if (latest.expireAt.isBefore(LocalDateTime.now())) throw BizException(400, "迁移码已过期，请重新生成")
        if (latest.attempts >= 5) {
            latest.used = 1
            migrateCodeRepo.save(latest)
            throw BizException(429, "该迁移码错误次数过多，已作废，请在旧手机上重新生成")
        }
        if (latest.code != req.code.uppercase()) {
            latest.attempts += 1
            migrateCodeRepo.save(latest)
            val left = 5 - latest.attempts
            throw BizException(400, if (left > 0) "迁移码不正确，还可尝试 $left 次" else "迁移码已作废，请重新生成")
        }

        // 旧设备全部失效
        deviceRepo.findByMemberIdAndRevoked(m.id!!, 0).forEach {
            it.revoked = 2
            it.revokeReason = "迁移到新设备"
            deviceRepo.save(it)
        }

        val token = tokenService.newToken()
        val exist = deviceRepo.findByDeviceId(req.deviceId)
        val d = exist ?: Device(memberId = m.id!!, deviceId = req.deviceId)
        d.memberId = m.id!!
        d.deviceName = req.deviceName
        d.tokenHash = tokenService.sha256(token)
        d.revoked = 0
        d.boundAt = LocalDateTime.now()
        d.lastSeenAt = LocalDateTime.now()
        deviceRepo.save(d)

        latest.used = 1
        migrateCodeRepo.save(latest)
        log("MIGRATE", m.id, "迁移到新设备：${req.deviceName ?: req.deviceId}")
        return mapOf("status" to "ACTIVE", "token" to token, "memberId" to m.id)
    }

    // ---------------- 管理员 ----------------

    fun adminLogin(username: String, password: String): Map<String, Any?> {
        val a = adminRepo.findByUsername(username) ?: run {
            // 失败也留痕（只记账号名，不记密码），便于发现有人在撞库
            auditLogRepo.save(
                AuditLog(actorId = null, actorType = "ADMIN", action = "ADMIN_LOGIN_FAIL",
                    targetType = "ADMIN", targetId = null, detail = "账号不存在：${username.take(40)}")
            )
            throw BizException(400, "账号或密码不正确")
        }
        if (!encoder.matches(password, a.passwordHash)) {
            auditLogRepo.save(
                AuditLog(actorId = a.memberId, actorType = "ADMIN", action = "ADMIN_LOGIN_FAIL",
                    targetType = "ADMIN", targetId = a.id, detail = "密码错误：${a.username}")
            )
            throw BizException(400, "账号或密码不正确")
        }
        val token = tokenService.issueAdminToken(a)
        auditLogRepo.save(
            AuditLog(actorId = a.memberId, actorType = "ADMIN", action = "ADMIN_LOGIN",
                targetType = "ADMIN", targetId = a.id, detail = "管理端登录：${a.displayName}")
        )
        return mapOf(
            "token" to token,
            "displayName" to a.displayName,
            "isSuper" to a.isSuper,
            "memberId" to a.memberId,
            "username" to a.username,
            "mustChangePass" to (a.mustChangePass == 1)
        )
    }

    private fun log(action: String, targetId: Long?, detail: String) {
        auditLogRepo.save(
            AuditLog(actorId = targetId, actorType = "MEMBER", action = action, targetType = "MEMBER", targetId = targetId, detail = detail)
        )
    }
}
