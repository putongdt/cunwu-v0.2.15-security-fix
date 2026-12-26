package com.village.member

import com.village.auth.AuthService
import com.village.common.AuthContext
import com.village.common.R
import com.village.common.ok
import org.springframework.web.bind.annotation.*

/** PC 管理后台接口（账号密码登录，X-Admin-Token 鉴权） */
@RestController
@RequestMapping("/api/admin")
class AdminController(
    private val memberService: MemberService,
    private val authService: AuthService
) {

    private fun op(): Operator = Operator.of(AuthContext.get().requireAdmin())

    @PostMapping("/login")
    fun login(@RequestBody body: Map<String, String?>): R<Map<String, Any?>> =
        ok(authService.adminLogin(body["username"] ?: "", body["password"] ?: ""))

    @GetMapping("/dashboard")
    fun dashboard(): R<Map<String, Any?>> = ok(memberService.stats())

    @GetMapping("/members")
    fun members(
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) kw: String?
    ): R<List<Map<String, Any?>>> = ok(memberService.search(status, kw))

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

    @PostMapping("/{memberId}/disable")
    fun disable(@PathVariable memberId: Long): R<Map<String, Any?>> =
        ok(memberService.disable(memberId, op()))

    @PostMapping("/device/{deviceId}/activate")
    fun activate(@PathVariable deviceId: String): R<Map<String, Any?>> =
        ok(memberService.activateDevice(deviceId, op()))

    // ---------------- 审核员授权（仅超级管理员） ----------------

    @PostMapping("/auditor/{memberId}")
    fun grant(@PathVariable memberId: Long, @RequestBody req: GrantReq): R<Map<String, Any?>> {
        AuthContext.get().requireSuper()
        return ok(memberService.grantAuditor(memberId, req, op()))
    }

    @DeleteMapping("/auditor/{memberId}")
    fun revoke(@PathVariable memberId: Long): R<Map<String, Any?>> {
        AuthContext.get().requireSuper()
        return ok(memberService.revokeAuditor(memberId, op()))
    }

    @GetMapping("/auditors")
    fun auditors(): R<List<Map<String, Any?>>> = ok(memberService.auditors())

    @GetMapping("/auditor/{memberId}/logs")
    fun grantLogs(@PathVariable memberId: Long): R<List<Map<String, Any?>>> =
        ok(memberService.grantLogs(memberId))
}
