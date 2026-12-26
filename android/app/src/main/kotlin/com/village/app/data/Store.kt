package com.village.app.data

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID

/**
 * 本地存储：设备标识、登录令牌、服务器地址、离线缓存。
 * 卸载或清除数据后 deviceId 与 token 一并丢失 —— 这正是"换机需重新核验"的实现基础。
 */
object Store {
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("village", Context.MODE_PRIVATE)
    }

    var baseUrl: String
        get() = sp.getString("baseUrl", "http://10.0.2.2:8080") ?: "http://10.0.2.2:8080"
        set(v) = sp.edit().putString("baseUrl", v.trim().trimEnd('/')).apply()

    var token: String?
        get() = sp.getString("token", null)
        set(v) = sp.edit().putString("token", v).apply()

    /** 设备唯一标识，首次启动生成 */
    val deviceId: String
        get() {
            val exist = sp.getString("deviceId", null)
            if (exist != null) return exist
            val id = UUID.randomUUID().toString()
            sp.edit().putString("deviceId", id).apply()
            return id
        }

    var deviceName: String
        get() = sp.getString("deviceName", android.os.Build.MODEL ?: "Android") ?: "Android"
        set(v) = sp.edit().putString("deviceName", v).apply()

    var myMemberId: Long
        get() = sp.getLong("memberId", 0)
        set(v) = sp.edit().putLong("memberId", v).apply()

    var myNickname: String
        get() = sp.getString("nickname", "") ?: ""
        set(v) = sp.edit().putString("nickname", v).apply()

    // ---------- 离线缓存（断网可读） ----------
    fun cache(key: String, json: String) = sp.edit().putString("cache_$key", json).apply()
    fun cached(key: String): String? = sp.getString("cache_$key", null)

    fun clearLogin() = sp.edit().remove("token").remove("memberId").apply()
}
