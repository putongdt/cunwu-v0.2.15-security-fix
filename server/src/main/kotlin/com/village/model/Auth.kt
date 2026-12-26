package com.village.model

import jakarta.persistence.*
import java.time.LocalDateTime

/** 设备绑定。登录即「设备令牌」，无密码 */
@Entity
@Table(
    name = "device",
    uniqueConstraints = [UniqueConstraint(name = "uk_device_id", columnNames = ["device_id"])]
)
class Device(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var memberId: Long = 0,
    /** 客户端安装时生成的 UUID（存 Android Keystore） */
    var deviceId: String = "",
    var deviceName: String? = null,
    /** SHA-256(token) */
    var tokenHash: String = "",
    var boundAt: LocalDateTime = LocalDateTime.now(),
    var lastSeenAt: LocalDateTime? = null,
    var revoked: Int = 0,
    var revokeReason: String? = null
)

/** 一机迁移码：旧机生成，新机输入即继承身份，旧设备自动失效 */
@Entity
@Table(
    name = "migrate_code",
    uniqueConstraints = [UniqueConstraint(name = "uk_migrate_code", columnNames = ["code"])],
    indexes = [Index(name = "idx_migrate_member", columnList = "member_id")]
)
class MigrateCode(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var memberId: Long = 0,
    var code: String = "",
    var expireAt: LocalDateTime = LocalDateTime.now().plusMinutes(10),
    var used: Int = 0,
    /** 已尝试次数：错 5 次即作废，防在线爆破 */
    var attempts: Int = 0,
    var createdAt: LocalDateTime = LocalDateTime.now()
)

/** PC 后台管理员（账号密码，与村民分离） */
@Entity
@Table(
    name = "admin_user",
    uniqueConstraints = [UniqueConstraint(name = "uk_admin_username", columnNames = ["username"])]
)
class AdminUser(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var username: String = "",
    var passwordHash: String = "",
    var displayName: String = "",
    var memberId: Long? = null,
    var isSuper: Int = 1,
    /** 1=下次登录必须先改密（新建账号、被重置后置 1） */
    var mustChangePass: Int = 0,
    var passwordChangedAt: LocalDateTime? = null,
    var createdAt: LocalDateTime = LocalDateTime.now()
)
