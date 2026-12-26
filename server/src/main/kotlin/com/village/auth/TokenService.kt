package com.village.auth

import com.village.model.AdminUser
import com.village.model.Device
import com.village.model.Member
import com.village.repo.AdminUserRepository
import com.village.repo.DeviceRepository
import com.village.repo.MemberRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap

/**
 * 令牌服务（单机内存态）
 *
 * 安全口径（2026-12-27 修复）：
 * - 村民令牌：随机 32 字节，只把 SHA-256 存库；有效期由 device.boundAt + token-ttl-days 判定，
 *   过期即失效（不再出现"365 天配置但从不判断"的情况）
 * - 待审核一次性令牌：取走即删，且 7 天过期；同一个 deviceId 只在第一次轮询时拿到令牌
 * - 管理员令牌：8 小时滑动过期，改密/重置时按 adminId 全量吊销
 * - 以上内存表都有定时清理，避免只增不减
 */
@Service
class TokenService(
    private val deviceRepo: DeviceRepository,
    private val memberRepo: MemberRepository,
    private val adminRepo: AdminUserRepository
) {
    private val rnd = SecureRandom()

    @Value("\${app.token-ttl-days:365}")
    private var tokenTtlDays: Long = 365

    private class Holder(var value: Long, var expireAt: Long)
    private class Issue(var token: String, var expireAt: Long)

    private val adminTokens = ConcurrentHashMap<String, Holder>()
    private val issueTokens = ConcurrentHashMap<String, Issue>()
    private val issueTtlMs = 7L * 24 * 3600 * 1000

    fun newToken(): String {
        val b = ByteArray(32)
        rnd.nextBytes(b)
        return b.joinToString("") { "%02x".format(it) }
    }

    fun sha256(s: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest(s.toByteArray())
        return d.joinToString("") { "%02x".format(it) }
    }

    /** 设备令牌校验：未吊销 + 未过期 */
    fun resolveDevice(token: String): Device? {
        val d = deviceRepo.findByTokenHashAndRevoked(sha256(token), 0) ?: return null
        val now = LocalDateTime.now()
        val bound = d.boundAt ?: d.lastSeenAt
        if (bound != null && Duration.between(bound, now).toDays() > tokenTtlDays) {
            d.revoked = 3
            d.revokeReason = "令牌超过 ${tokenTtlDays} 天有效期"
            deviceRepo.save(d)
            return null
        }
        val last = d.lastSeenAt
        if (last == null || Duration.between(last, now).toMinutes() >= 5) {
            d.lastSeenAt = now
            deviceRepo.save(d)
        }
        return d
    }

    /** 只放行 ACTIVE：DISABLED / DELETED / PENDING 一律不能调业务接口 */
    fun resolveMember(device: Device): Member? {
        val m = memberRepo.findById(device.memberId).orElse(null) ?: return null
        return if (m.status == "ACTIVE") m else null
    }

    // ---------------- 管理员会话（8 小时滑动） ----------------

    fun issueAdminToken(admin: AdminUser): String {
        val t = newToken()
        adminTokens[t] = Holder(admin.id ?: 0L, System.currentTimeMillis() + ADMIN_TTL_MS)
        return t
    }

    fun resolveAdmin(token: String): AdminUser? {
        val h = adminTokens[token] ?: return null
        if (h.expireAt < System.currentTimeMillis()) {
            adminTokens.remove(token)
            return null
        }
        val a = adminRepo.findById(h.value).orElse(null) ?: run {
            adminTokens.remove(token)
            null
        } ?: return null
        h.expireAt = System.currentTimeMillis() + ADMIN_TTL_MS
        return a
    }

    fun revokeAdminToken(token: String) {
        adminTokens.remove(token)
    }

    /** 改密 / 被重置 / 被停用：把这个超管的所有会话全部踢掉 */
    fun revokeAdminSessions(adminId: Long) {
        adminTokens.entries.removeIf { it.value.value == adminId }
    }

    // ---------------- 待审核一次性令牌（取走即删，7 天过期） ----------------

    fun stashIssueToken(deviceId: String, token: String) {
        issueTokens[deviceId] = Issue(token, System.currentTimeMillis() + issueTtlMs)
    }

    /** 一次性领取：领取后立即移除，重复轮询不会再拿到长期令牌 */
    fun takeIssueToken(deviceId: String): String? {
        val it = issueTokens.remove(deviceId) ?: return null
        if (it.expireAt < System.currentTimeMillis()) return null
        return it.token
    }

    /** 是否还有未领取的令牌（用来区分"已领取过"和"从未生成"） */
    fun hasPendingToken(deviceId: String): Boolean = issueTokens.containsKey(deviceId)

    /** 每 10 分钟清一次过期项，防止内存表只增不减 */
    @Scheduled(fixedDelay = 10 * 60 * 1000L)
    fun cleanup() {
        val now = System.currentTimeMillis()
        adminTokens.entries.removeIf { it.value.expireAt < now }
        issueTokens.entries.removeIf { it.value.expireAt < now }
    }

    companion object {
        private const val ADMIN_TTL_MS = 8L * 3600 * 1000
    }
}
