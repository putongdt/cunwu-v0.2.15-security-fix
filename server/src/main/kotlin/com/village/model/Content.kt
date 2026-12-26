package com.village.model

import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "notice")
class Notice(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    /** 发布主体：2=村委会 3=集体经济组织，null=全村通发 */
    var orgId: Long? = null,
    /** null = 全村 */
    var groupId: Long? = null,
    @Column(length = 120)
    var title: String = "",
    @Column(columnDefinition = "TEXT")
    var content: String = "",
    /** NORMAL / IMPORTANT */
    var level: String = "NORMAL",
    var needReceipt: Int = 0,
    var publisherId: Long = 0,
    var publishedAt: LocalDateTime = LocalDateTime.now()
)

@Entity
@Table(name = "notice_read")
class NoticeRead(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var noticeId: Long = 0,
    var memberId: Long = 0,
    var readAt: LocalDateTime = LocalDateTime.now()
)

@Entity
@Table(name = "attachment")
class Attachment(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    /** NOTICE / AGENDA / APPLICATION / EVENT */
    var bizType: String = "",
    var bizId: Long = 0,
    var fileName: String = "",
    var filePath: String = "",
    var fileSize: Long = 0,
    var md5: String = "",
    /** 归档后指向批次，filePath 置空 */
    var archiveBatchId: Long? = null,
    var uploaderId: Long = 0,
    var createdAt: LocalDateTime = LocalDateTime.now()
)

@Entity
@Table(name = "channel")
class Channel(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var villageId: Long = 1,
    var orgId: Long? = null,
    var groupId: Long? = null,
    var name: String = "",
    /** VILLAGE / GROUP / AGENDA */
    var type: String = "GROUP",
    var createdAt: LocalDateTime = LocalDateTime.now()
)

/** 群聊消息（落库）。一对一私聊不落库，见 PrivateChatService */
@Entity
@Table(name = "chat_message")
class ChatMessage(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
    var channelId: Long = 0,
    var senderId: Long = 0,
    /** TEXT / IMAGE / AUDIO / SYSTEM */
    var msgType: String = "TEXT",
    @Column(columnDefinition = "TEXT")
    var content: String = "",
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var deleted: Int = 0,
    /** 删除原因（管理员填写，本人与全员可见） */
    @Column(columnDefinition = "TEXT")
    var deletedReason: String? = null,
    var deletedBy: String? = null,
    var deletedAt: LocalDateTime? = null
)
