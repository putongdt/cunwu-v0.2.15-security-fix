package com.village.config

import com.village.auth.TokenService
import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.Caller
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.HandlerInterceptor
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@Configuration
class WebConfig(
    private val tokenService: TokenService,
    private val memberRepo: com.village.repo.MemberRepository
) : WebMvcConfigurer {

    /** 允许的站点白名单：正式部署请配置成自己的域名，逗号分隔 */
    @org.springframework.beans.factory.annotation.Value("\${app.cors-origins:}")
    private var corsOrigins: String = ""

    override fun addCorsMappings(registry: CorsRegistry) {
        val origins = corsOrigins.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val reg = registry.addMapping("/**")
            .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
            // 令牌只走自定义头（X-Admin-Token / Authorization），因此不需要 Cookie 凭证
            .allowedHeaders("*")
            .allowCredentials(false)
            .maxAge(3600)
        if (origins.isEmpty()) {
            // 未配置白名单时不放开跨域：只有同源与本机调试可用
            reg.allowedOrigins("http://localhost", "http://127.0.0.1")
        } else {
            reg.allowedOrigins(*origins.toTypedArray())
        }
    }

    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(AuthInterceptor(tokenService, memberRepo))
            .addPathPatterns("/api/**")
            .excludePathPatterns(
                "/api/public/**",
                "/api/admin/login",
                "/api/auth/register",
                "/api/auth/status",
                "/api/auth/reverify",
                "/api/auth/migrate",
                "/error"
            )
    }
}

class AuthInterceptor(
    private val tokenService: TokenService,
    private val memberRepo: com.village.repo.MemberRepository
) : HandlerInterceptor {

    override fun preHandle(req: HttpServletRequest, resp: HttpServletResponse, handler: Any): Boolean {
        val ip = clientIp(req)
        val path = req.requestURI

        // 管理员令牌在任何 /api/** 上都可用：管理员登录后既以管理身份操作，也以关联村民身份浏览
        req.getHeader("X-Admin-Token")?.let { t ->
            val admin = tokenService.resolveAdmin(t) ?: throw BizException(401, "登录已失效，请重新登录")
            val member = admin.memberId?.let { memberRepo.findById(it).orElse(null) }
            // 首登强制改密：改密接口之外的管理接口一律拒绝，避免带着初始密码操作村务
            if (admin.mustChangePass == 1 && path.startsWith("/api/admin/") && !path.startsWith("/api/admin/pass/")) {
                throw BizException(403, "首次登录必须先修改密码（/api/admin/pass/change）")
            }
            // kind=ADMIN：管理令牌可用于管理接口与公共只读接口，
            // 但聊天/会话/附件这类私密数据在控制器里一律要求 device 令牌（requireDeviceMember）
            AuthContext.set(Caller(member = member, admin = admin, ip = ip, kind = "ADMIN"))
            return true
        }
        if (path.startsWith("/api/admin/")) {
            throw BizException(401, "请先登录管理后台")
        }

        val auth = req.getHeader("Authorization")
        if (auth == null || !auth.startsWith("Bearer ")) throw BizException(401, "请先登录")
        val token = auth.removePrefix("Bearer ").trim()
        val device = tokenService.resolveDevice(token) ?: throw BizException(401, "登录已失效，请重新核验")
        val member = tokenService.resolveMember(device) ?: throw BizException(401, "账号状态异常")
        AuthContext.set(Caller(member = member, deviceId = device.deviceId, ip = ip))
        return true
    }

    override fun afterCompletion(
        req: HttpServletRequest, resp: HttpServletResponse, handler: Any, ex: Exception?
    ) {
        AuthContext.clear()
    }

    /**
     * 真实来源 IP：
     * 客户端可以伪造 X-Forwarded-For 的第一段，所以取最后一跳（nginx 用 $proxy_add_x_forwarded_for 追加的真值），
     * 有 X-Real-IP 时优先用它（nginx 由 $remote_addr 直接赋值，不可伪造）。
     */
    private fun clientIp(req: HttpServletRequest): String {
        req.getHeader("X-Real-IP")?.takeIf { it.isNotBlank() }?.let { return it.trim() }
        val h = req.getHeader("X-Forwarded-For")
        return if (!h.isNullOrBlank()) h.split(",").last().trim() else (req.remoteAddr ?: "")
    }
}
