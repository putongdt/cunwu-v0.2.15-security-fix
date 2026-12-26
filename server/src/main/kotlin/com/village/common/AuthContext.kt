package com.village.common

import com.village.model.AdminUser
import com.village.model.Member

/** 请求级调用者，由 AuthInterceptor 写入 */
data class Caller(
    val member: Member? = null,
    val admin: AdminUser? = null,
    val deviceId: String? = null,
    val ip: String? = null,
    /** MEMBER=村民设备令牌；ADMIN=管理后台令牌 */
    val kind: String = "MEMBER"
) {
    val isAdmin: Boolean get() = admin != null
    val isSuper: Boolean get() = admin?.isSuper == 1
    fun requireMember(): Member = member ?: throw BizException(401, "请先登录")

    /**
     * 私密数据接口（聊天、会话、附件）只认村民本机令牌：
     * 管理令牌不能拿来读任何人的私聊/群聊内容，避免"一个管理员令牌 = 任意成员身份"。
     */
    fun requireDeviceMember(): Member {
        if (kind != "MEMBER") throw BizException(401, "该接口仅限村民本机登录（设备令牌）")
        return requireMember()
    }
    fun requireAdmin(): AdminUser = admin ?: throw BizException(401, "请先登录管理后台")
    fun requireSuper(): AdminUser {
        val a = requireAdmin()
        if (a.isSuper != 1) throw BizException(403, "仅超级管理员可操作")
        return a
    }
}

object AuthContext {
    private val holder = ThreadLocal<Caller>()
    fun set(c: Caller) = holder.set(c)
    fun get(): Caller = holder.get() ?: Caller()
    fun clear() = holder.remove()
}
