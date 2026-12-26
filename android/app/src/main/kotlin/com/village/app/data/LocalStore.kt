package com.village.app.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf

/** 本机聊天存储（可删、可导入导出） */
object LocalChat {
    val store: MutableMap<Long, MutableList<Demo2.Msg>> by lazy {
        val m = mutableMapOf<Long, MutableList<Demo2.Msg>>()
        Demo2.chats.forEach { (k, v) -> m[k] = v.toMutableList() }
        m
    }

    fun list(cid: Long): MutableList<Demo2.Msg> = store.getOrPut(cid) { mutableListOf() }

    enum class Kind { ALL, TEXT, IMAGE, VIDEO, AUDIO, FILE }

    fun kindOfMsg(m: Demo2.Msg): Kind = when {
        m.kind == "语音" -> Kind.AUDIO
        m.kind == "文本" -> Kind.TEXT
        m.kind == "图片" -> Kind.IMAGE
        m.kind == "视频" -> Kind.VIDEO
        else -> Kind.FILE
    }

    /** 按条件删除，返回删除条数 */
    fun deleteBy(cid: Long, kinds: Set<Kind>, sender: String?, onlyMine: Boolean): Int {
        val l = list(cid)
        val before = l.size
        l.removeAll { m ->
            val k = kindOfMsg(m)
            val kindHit = kinds.isEmpty() || kinds.contains(Kind.ALL) || kinds.contains(k)
            val senderHit = sender.isNullOrBlank() || m.sender == sender
            val mineHit = !onlyMine || m.senderId == Demo2.meId
            kindHit && senderHit && mineHit
        }
        return before - l.size
    }

    fun deleteByIds(cid: Long, ids: Set<Long>): Int {
        val l = list(cid)
        val before = l.size
        l.removeAll { ids.contains(it.id) }
        return before - l.size
    }

    /** 导出 JSON 文本 */
    fun exportJson(cid: Long): String {
        val arr = org.json.JSONArray()
        list(cid).forEach { m ->
            arr.put(org.json.JSONObject().apply {
                put("sender", m.sender); put("group", m.group); put("content", m.content)
                put("at", m.at); put("kind", m.kind); put("fileName", m.fileName)
                put("seconds", m.seconds)
            })
        }
        return org.json.JSONObject().apply {
            put("v", 1)
            put("channel", Demo2.channels.firstOrNull { it.id == cid }?.name ?: "")
            put("exportedAt", System.currentTimeMillis())
            put("messages", arr)
        }.toString(2)
    }

    /** 导入 JSON，返回导入条数 */
    fun importJson(cid: Long, text: String): Int {
        val o = org.json.JSONObject(text)
        val arr = o.optJSONArray("messages") ?: return 0
        val l = list(cid)
        var n = 0
        for (i in 0 until arr.length()) {
            val j = arr.optJSONObject(i) ?: continue
            l.add(
                Demo2.Msg(
                    System.currentTimeMillis() + i, -1, j.optString("sender"), j.optString("group"),
                    j.optString("content"), j.optString("at"), j.optString("kind", "文本"),
                    "", "", j.optInt("seconds"), j.optString("fileName")
                )
            )
            n++
        }
        return n
    }
}

/** 权限目录 */
object Perms {
    data class Item(val key: String, val name: String, val desc: String)

    val catalog = listOf(
        Item("AUDIT", "审核新成员", "核实注册申请、激活设备"),
        Item("NOTICE_ALL", "发全村公告", "面向全体村民的公告"),
        Item("NOTICE_GROUP", "发小组公告", "仅本小组成员可见"),
        Item("AGENDA_ALL", "发起全村议事", "全村表决权池"),
        Item("AGENDA_ORG", "发起合作社议事", "仅股东/代表可表决"),
        Item("BROADCAST", "群发通知", "按名单批量送达"),
        Item("PUBLISH_IMPORT", "公开栏导入", "财务/人事/项目/救助台账导入公示"),
        Item("CHAT_DELETE", "删除群聊记录", "服务器侧删除，会留操作记录"),
        Item("FILE_MANAGE", "管理文件", "删除/导出附件与归档包"),
        Item("ARCHIVE", "导出归档", "快照导出、校验、清理"),
        Item("AUDIT_VIEW", "查看操作记录", "审计日志查询与导出")
    )

    val grants = mutableStateMapOf<Long, MutableSet<String>>()

    init {
        grants[Demo2.meId] = mutableSetOf(
            "AUDIT", "NOTICE_ALL", "NOTICE_GROUP", "AGENDA_ALL", "AGENDA_ORG",
            "BROADCAST", "PUBLISH_IMPORT", "AUDIT_VIEW", "FILE_MANAGE"
        )
        Demo2.members.take(6).forEachIndexed { i, m ->
            if (i > 0) grants[m.id] = when (i) {
                1 -> mutableSetOf("NOTICE_GROUP", "NOTICE_ALL")
                2 -> mutableSetOf("AUDIT")
                3 -> mutableSetOf("PUBLISH_IMPORT", "AUDIT_VIEW")
                else -> mutableSetOf()
            }
        }
    }

    fun of(id: Long): Set<String> = grants[id] ?: emptySet()

    fun grant(id: Long, key: String) {
        val s = grants.getOrPut(id) { mutableSetOf() }
        if (s.add(key)) AuditLog.add("授权", Demo2.member(id)?.name ?: "", keyName(key))
    }

    fun revoke(id: Long, key: String) {
        grants[id]?.let { if (it.remove(key)) AuditLog.add("收回权限", Demo2.member(id)?.name ?: "", keyName(key)) }
    }

    fun keyName(k: String) = catalog.firstOrNull { it.key == k }?.name ?: k
}

/** 操作记录（审计）。删除需要全体成员表决同意 */
object AuditLog {
    data class Row(val at: String, val actor: String, val action: String, val target: String, val device: String)

    val items = mutableStateListOf<Row>()

    const val TOTAL_MEMBERS = 1123

    init {
        items.addAll(
            listOf(
                Row("12-26 09:12", "张建国", "审核通过", "孙小燕（一组）", "Redmi K70"),
                Row("12-26 08:40", "张建国", "发布公告", "寒潮预警·全村", "Redmi K70"),
                Row("12-25 21:03", "王德海", "发起议事", "鱼塘发包·合作社", "vivo Y31s"),
                Row("12-25 20:11", "刘桂英", "审核通过", "王庆丰（一组）", "OPPO A2"),
                Row("12-25 19:47", "张建国", "群发通知", "63 户电费催缴", "Redmi K70"),
                Row("12-25 16:20", "赵春梅", "公开栏导入", "11 月财务明细（47 笔）", "HONOR X50"),
                Row("12-25 10:05", "张建国", "删除群聊记录", "全村广播·12 条", "Redmi K70"),
                Row("12-24 15:32", "系统", "自动归档", "快照 2026-12-24（1.8GB）", "服务器")
            )
        )
    }

    fun add(action: String, target: String, detail: String = "") {
        items.add(
            0, Row(
                "12-26 ${"%02d".format(nowH())}:${"%02d".format(nowM())}",
                Demo2.me.name, action,
                if (detail.isBlank()) target else "$target · $detail", "本机"
            )
        )
    }

    private fun nowH() = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    private fun nowM() = java.util.Calendar.getInstance().get(java.util.Calendar.MINUTE)

    /** 删除审计记录的同意票（演示） */
    var agree = 0
    var oppose = 0
}

/** 文件与记录管理（演示数据） */
object Files {
    data class Row(val name: String, val kind: String, val size: String, val by: String, val at: String)

    val items = mutableStateListOf<Row>()

    init {
        items.addAll(
            listOf(
                Row("主干道硬化工程决算.xlsx", "表格", "86 KB", "村民委员会", "12-22"),
                Row("11月财务收支明细.pdf", "PDF", "1.2 MB", "村民委员会", "12-18"),
                Row("鱼塘发包方案.docx", "文档", "240 KB", "合作社", "12-23"),
                Row("路灯安装位置图.jpg", "图片", "3.4 MB", "村民委员会", "12-23"),
                Row("村规民约第三版（征求意见）.pdf", "PDF", "620 KB", "村民委员会", "12-16"),
                Row("取暖排查记录表.xlsx", "表格", "128 KB", "村民委员会", "12-25"),
                Row("归档快照-2026-12-24.zip", "归档", "1.8 GB", "系统", "12-24")
            )
        )
    }
}
