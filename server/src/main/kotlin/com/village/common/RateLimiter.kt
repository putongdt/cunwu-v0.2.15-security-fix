package com.village.common

import org.springframework.stereotype.Component
import java.util.concurrent.ConcurrentHashMap

/**
 * 极简内存限速器：用于免鉴权接口（注册、状态轮询、迁移码校验）
 *
 * 单机部署够用；多实例部署时换成 Redis 计数器即可（接口不变）。
 */
@Component
class RateLimiter {
    private class Bucket(var count: Int, var windowStart: Long, var blockedUntil: Long = 0)

    private val buckets = ConcurrentHashMap<String, Bucket>()

    /**
     * @return true=允许，false=超限
     */
    fun allow(key: String, limit: Int, windowSeconds: Long, blockSeconds: Long = 0): Boolean {
        val now = System.currentTimeMillis()
        val b = buckets.computeIfAbsent(key) { Bucket(0, now) }
        synchronized(b) {
            if (b.blockedUntil > now) return false
            if (now - b.windowStart > windowSeconds * 1000) {
                b.windowStart = now
                b.count = 0
            }
            b.count += 1
            if (b.count > limit) {
                if (blockSeconds > 0) b.blockedUntil = now + blockSeconds * 1000
                return false
            }
            return true
        }
    }

    fun reset(key: String) {
        buckets.remove(key)
    }

    /** 定期清理空桶，避免内存增长 */
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 10 * 60 * 1000L)
    fun cleanup() {
        val now = System.currentTimeMillis()
        buckets.entries.removeIf { now - it.value.windowStart > 3600_000 && it.value.blockedUntil < now }
    }
}
