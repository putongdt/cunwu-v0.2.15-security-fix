package com.village.member

import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.R
import com.village.common.ok
import org.springframework.web.bind.annotation.*

/** App 内审核员使用的审核接口（成员令牌 + 已被授权的审核员） */
@RestController
@RequestMapping("/api/review")
class ReviewController(private val memberService: MemberService) {

    private fun op(): Operator {
        val m = AuthContext.get().requireMember()
        if (m.isAuditor != 1) throw BizException(403, "你还不是审核员，请联系超级管理员授权")
        return Operator.of(m)
    }

    @GetMapping("/pending")
    fun pending(): R<List<Map<String, Any?>>> = ok(memberService.pendingMembers(op()))

    @GetMapping("/pending-devices")
    fun pendingDevices(): R<List<Map<String, Any?>>> = ok(memberService.pendingDevices(op()))

    @PostMapping("/{memberId}/approve")
    fun approve(
        @PathVariable memberId: Long,
        @RequestParam(defaultValue = "MANUAL") method: String
    ): R<Map<String, Any?>> = ok(memberService.approve(memberId, method, op()))

    @PostMapping("/{memberId}/reject")
    fun reject(@PathVariable memberId: Long, @RequestBody body: Map<String, String?>): R<Map<String, Any?>> =
        ok(memberService.reject(memberId, body["reason"] ?: "信息不符", op()))

    @PostMapping("/device/{deviceId}/activate")
    fun activate(@PathVariable deviceId: String): R<Map<String, Any?>> =
        ok(memberService.activateDevice(deviceId, op()))
}
