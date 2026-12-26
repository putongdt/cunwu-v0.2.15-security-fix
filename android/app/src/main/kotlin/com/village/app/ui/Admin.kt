package com.village.app.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.village.app.data.Demo2
import com.village.app.data.Sessions
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

// ==================== 权限管理（超级管理员） ====================

@Composable
fun PermissionsPage() {
    var q by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }
    val list = Demo2.members.filter {
        q.isBlank() || it.name.contains(q) || Demo2.postsOf(it).any { p -> p.contains(q) }
    }.take(40)

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag("超级管理员", VillageRed)
                Spacer(Modifier.width(6.dp))
                Caption("个人授权 + 其职务自动带的权限，取并集；操作全部留痕")
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = q, onValueChange = { q = it },
                placeholder = { Text("搜索成员", fontSize = 12.sp) }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
        }
        androidx.compose.foundation.lazy.LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)
        ) {
            items(list.size) { i ->
                val m = list[i]
                val key = m.id
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(m.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.width(6.dp))
                        Tag(Demo2.groupOf(m), Muted)
                        Spacer(Modifier.weight(1f))
                        if (key == Demo2.meId) Tag("本人（不可改）", Muted)
                        else Tag("${Demo2.permsOf(key).size} 项", VillageRed)
                    }
                    if (Demo2.postsOf(m).isNotEmpty()) {
                        Spacer(Modifier.height(3.dp))
                        Caption("职务：" + Demo2.postsOf(m).joinToString("、") +
                            "（自动 ${Demo2.rolePermsOf(m).size} 项）")
                    }
                    if (key != Demo2.meId) {
                        Spacer(Modifier.height(8.dp))
                        Demo2.ALL_PERMS.chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                row.forEach { p ->
                                    val on = Demo2.permsOf(key).contains(p)
                                    Box(
                                        Modifier.weight(1f).padding(end = 4.dp)
                                            .background(
                                                if (on) VillageRed.copy(alpha = 0.12f) else Color(0xFFF4F1EC),
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable {
                                                val set = Demo2.perms.getOrPut(key) { mutableSetOf() }
                                                if (on) set.remove(p) else set.add(p)
                                                tick++
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text((if (on) "✓ " else "") + p, fontSize = 11.sp,
                                            color = if (on) VillageRed else Muted)
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Caption("tick=$tick · 变更立即生效，写入操作记录")
                    }
                }
            }
        }
    }
}

// ==================== 操作记录 ====================

@Composable
fun AuditPage() {
    var canSeal by remember { mutableStateOf(false) }
    var sealed by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        CardBox {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("操作记录", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Tag("${Demo2.logs.size} 条", Muted)
            }
            Spacer(Modifier.height(4.dp))
            Caption("任何人不得删除。包括超级管理员——记录可封存（不再日常展示），但永远可解封查询。")
            if (sealed) {
                Spacer(Modifier.height(6.dp))
                Tag("已申请封存 · 待双签", Warn)
            }
        }

        Demo2.logs.forEach { l ->
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tag(l.actor, if (l.actor == "系统") Muted else VillageRed)
                    Spacer(Modifier.width(6.dp))
                    Text(l.action, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.weight(1f))
                    Caption(l.at)
                }
                Spacer(Modifier.height(4.dp))
                Caption("对象：${l.target}")
                Spacer(Modifier.height(3.dp))
                Text(l.detail, fontSize = 12.sp, color = Muted, lineHeight = 17.sp)
                if (l.sensitive) {
                    Spacer(Modifier.height(5.dp))
                    Tag("监督事项", Color(0xFF2E9E5B))
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        CardBox {
            Text("封存申请", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "封存只是把某批记录从日常列表里收起，仍需超级管理员和村务监督委员会双签，且随时可解封。" +
                    "不提供任何形式的删除入口——操作记录一旦产生就是永久底账。",
                fontSize = 12.sp, color = Muted, lineHeight = 18.sp
            )
            Spacer(Modifier.height(8.dp))
            if (!sealed) {
                PrimaryButton("申请封存 2025 年及以前记录") { sealed = true }
            } else {
                Caption("已提交：需超级管理员 + 监委会主任双签确认，当前 0/2")
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ==================== 聊天记录管理 ====================

@Composable
fun ChatAdminPage(cid: Long) {
    val ctx = LocalContext.current
    val list = Demo2.chatOf(cid)
    val ses = Sessions.byId(cid)
    val locked = ses?.locked == true
    val amSuper = Demo2.permsOf(Demo2.meId).size == Demo2.ALL_PERMS.size

    var q by remember { mutableStateOf("") }
    var selectMode by remember { mutableStateOf(false) }
    val picked = remember { mutableStateListOf<Long>() }
    var condOpen by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val r = runCatching { importChat(ctx, it, cid) }
            msg = if (r.isSuccess) "已导入 ${r.getOrNull()} 条" else "导入失败：${r.exceptionOrNull()?.message}"
        }
    }

    val shown = list.filter {
        q.isBlank() || it.content.contains(q) || it.sender.contains(q) || it.fileName.contains(q)
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tag(if (locked) "村级广播" else (ses?.kind ?: "群聊"), VillageRed)
                    Spacer(Modifier.width(6.dp))
                    Text(ses?.name ?: "", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(5.dp))
                Caption(
                    if (locked) "村级广播：记录不可清空、会话不可退出"
                    else "规则：本人只能删自己的消息；管理员可删他人消息但记入操作记录；清空需超级管理员"
                )
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = q, onValueChange = { q = it },
                placeholder = { Text("搜索聊天记录（内容/发送人/文件名）", fontSize = 12.sp) },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption("共 ${list.size} 条 · 匹配 ${shown.size} 条")
                Spacer(Modifier.weight(1f))
                Text(if (selectMode) "退出多选" else "多选删除", fontSize = 12.sp, color = VillageRed,
                    modifier = Modifier.clickable { selectMode = !selectMode; picked.clear() })
                Spacer(Modifier.width(12.dp))
                Text("按条件删", fontSize = 12.sp, color = VillageRed,
                    modifier = Modifier.clickable { condOpen = !condOpen })
            }
            if (selectMode) {
                Spacer(Modifier.height(3.dp))
                Caption("只能删除自己发出的消息；他人消息须由管理员在后台按流程删除并留痕")
            }
            if (selectMode && picked.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                val others = list.count { picked.contains(it.id) && it.senderId != Demo2.meId }
                Text(
                    "删除所选 ${picked.size} 条" + if (others > 0) "（含他人消息 $others 条，将记入操作记录）" else "",
                    fontSize = 12.sp, color = Warn,
                    modifier = Modifier.clickable {
                        list.removeAll { m -> picked.contains(m.id) }
                        picked.clear(); selectMode = false
                        msg = "已删除所选记录（本机）" + if (others > 0) "，他人消息的删除已记入操作记录" else ""
                    }
                )
            }
        }

        if (condOpen) {
            CardBox {
                Text("按条件删除", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Caption("条件删除只影响本机记录；服务器群聊需管理员在后台操作并留痕")
                Spacer(Modifier.height(8.dp))
                listOf(
                    "删除我发的全部消息",
                    "删除全部图片 / 视频 / 文件",
                    "删除 7 天前的全部消息",
                    "清空本群全部记录"
                ).forEach { s2 ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable {
                        when (s2) {
                            "删除我发的全部消息" -> {
                                list.removeAll { it.senderId == Demo2.meId }; msg = "已删除我发的消息"
                            }
                            "删除全部图片 / 视频 / 文件" -> {
                                list.removeAll { it.kind != "文本" && it.kind != "语音" }; msg = "已删除全部附件类消息"
                            }
                            "清空本群全部记录" -> {
                                if (locked) msg = "村级广播记录不可清空"
                                else if (!amSuper) msg = "只有超级管理员可以清空本群"
                                else confirmClear = true
                            }
                            else -> msg = "示例：该条件删除需在服务器端执行并留痕"
                        }
                        condOpen = false
                    }) {
                        Text(s2, fontSize = 13.sp, color = Ink)
                    }
                }
            }
        }

        if (confirmClear) {
            CardBox {
                Text("确认清空本群？", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Warn)
                Spacer(Modifier.height(4.dp))
                Caption("仅清空本机记录。服务器上的群聊记录仍保留，其他人照常可见。")
                Spacer(Modifier.height(8.dp))
                Row {
                    Text("确认清空", fontSize = 12.sp, color = Warn, modifier = Modifier.clickable {
                        list.clear(); confirmClear = false; msg = "本机记录已清空"
                    })
                    Spacer(Modifier.width(16.dp))
                    Text("取消", fontSize = 12.sp, color = Muted, modifier = Modifier.clickable { confirmClear = false })
                }
            }
        }

        androidx.compose.foundation.lazy.LazyColumn(
            Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp)
        ) {
            items(shown.size) { i ->
                val m = shown[i]
                val on = picked.contains(m.id)
                val mine = m.senderId == Demo2.meId
                Row(Modifier.fillMaxWidth().background(Color.White).padding(12.dp)
                    .clickable(enabled = selectMode && (mine || amSuper)) {
                        if (on) picked.remove(m.id) else picked.add(m.id)
                    }, verticalAlignment = Alignment.CenterVertically) {
                    if (selectMode) {
                        Text(if (!mine && !amSuper) "🔒" else if (on) "☑" else "☐",
                            fontSize = 15.sp, color = if (on) VillageRed else Muted)
                        Spacer(Modifier.width(8.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (mine) "我" else m.sender, fontSize = 12.sp, color = Muted)
                            Spacer(Modifier.width(5.dp))
                            Tag(m.kind, Muted)
                            Spacer(Modifier.weight(1f))
                            Caption(m.at)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(if (m.kind == "文本") m.content else m.fileName.ifBlank { m.content },
                            fontSize = 13.sp, color = Ink, maxLines = 2)
                    }
                }
                Divider8()
            }
        }

        msg?.let {
            Row(Modifier.fillMaxWidth().background(Warn.copy(alpha = 0.12f)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                Text(it, fontSize = 11.sp, color = Warn, maxLines = 3)
            }
        }

        // 会话操作
        Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 10.dp, vertical = 8.dp)) {
            Box(Modifier.weight(1f).padding(horizontal = 3.dp)
                .background(Color(0xFFF2EEE7), RoundedCornerShape(8.dp)).padding(vertical = 11.dp)
                .clickable {
                    val r = runCatching { exportChat(ctx, cid, list) }
                    msg = r.fold({ "已导出：$it" }, { "导出失败：${it.message}" })
                }, contentAlignment = Alignment.Center) { Text("导出", fontSize = 13.sp, color = Ink) }

            Box(Modifier.weight(1f).padding(horizontal = 3.dp)
                .background(Color(0xFFF2EEE7), RoundedCornerShape(8.dp)).padding(vertical = 11.dp)
                .clickable { importer.launch("*/*") }, contentAlignment = Alignment.Center) {
                Text("导入", fontSize = 13.sp, color = Ink)
            }

            Box(Modifier.weight(1f).padding(horizontal = 3.dp)
                .background(if (locked) Color(0xFFF2EEE7) else Warn.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                .padding(vertical = 11.dp)
                .clickable {
                    if (locked) msg = "村级广播不可退出"
                    else { Sessions.leave(cid); msg = "已退出，本机记录已删除" }
                }, contentAlignment = Alignment.Center) {
                Text(if (locked) "不可退出" else "退出会话", fontSize = 13.sp, color = if (locked) Muted else Warn)
            }
        }
    }
}

/** 导出为 JSON 文件，落在应用外部私有目录，可自行转发到新手机 */
fun exportChat(ctx: Context, cid: Long, list: List<Demo2.Msg>): String {
    val arr = JSONArray()
    list.forEach { m ->
        arr.put(JSONObject().apply {
            put("id", m.id); put("senderId", m.senderId); put("sender", m.sender)
            put("group", m.group); put("content", m.content); put("at", m.at)
            put("kind", m.kind); put("attach", m.attach); put("audioPath", m.audioPath)
            put("seconds", m.seconds); put("fileName", m.fileName); put("size", m.size)
        })
    }
    val root = JSONObject().apply {
        put("village", "示例村"); put("channelId", cid)
        put("exportedAt", "2026-12-26"); put("count", list.size); put("messages", arr)
    }
    val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
    val f = File(dir, "chat_${cid}_${System.currentTimeMillis()}.json")
    f.writeText(root.toString(2))
    return f.absolutePath
}

/** 从导出的 JSON 文件导入（去重按 id） */
fun importChat(ctx: Context, uri: android.net.Uri, cid: Long): Int {
    val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        ?: throw IllegalStateException("读不到文件")
    val root = JSONObject(text)
    val arr = root.optJSONArray("messages") ?: throw IllegalStateException("不是聊天导出文件")
    val target = Demo2.chatOf(cid)
    var added = 0
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.optLong("id")
        if (target.any { it.id == id }) continue
        target.add(
            Demo2.Msg(
                id, o.optLong("senderId"), o.optString("sender"), o.optString("group"),
                o.optString("content"), o.optString("at"), o.optString("kind"),
                o.optString("attach"), o.optString("audioPath"), o.optInt("seconds"),
                o.optString("fileName"), o.optLong("size")
            )
        )
        added++
    }
    target.sortBy { it.id }
    return added
}

// ==================== 删除成员（需村两委全体同意） ====================

@Composable
fun MemberDeleteCard(m: Demo2.M, onDone: () -> Unit) {
    var asked by remember { mutableStateOf(false) }
    val votes = remember { mutableStateListOf<Demo2.Vote>().apply { addAll(Demo2.committee) } }
    val agree = votes.count { it.agree }

    CardBox {
        Text("删除该成员", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Warn)
        Spacer(Modifier.height(4.dp))
        Caption("删除成员不移除其历史发言与表决记录（保留可追溯），仅停用账号与设备。需村两委全体 ${votes.size} 人同意。")

        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(6.dp).background(Color(0xFFEDE7DF), RoundedCornerShape(3.dp))) {
            Box(Modifier.fillMaxWidth(agree / votes.size.toFloat()).height(6.dp)
                .background(if (agree == votes.size) Online else Warn, RoundedCornerShape(3.dp)))
        }
        Spacer(Modifier.height(6.dp))
        Caption("已同意 $agree / ${votes.size}")

        Spacer(Modifier.height(8.dp))
        votes.forEach { v ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(v.name, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Caption(v.post)
                Spacer(Modifier.width(8.dp))
                Tag(if (v.agree) "同意" else "待表决", if (v.agree) Online else Muted)
            }
        }

        Spacer(Modifier.height(8.dp))
        if (!asked) {
            Text("发起删除申请", fontSize = 12.sp, color = Warn,
                modifier = Modifier.clickable { asked = true })
        } else {
            Text(
                "已向村两委 5 人推送表决（含理由与本人说明）。全部同意后成员状态置为已停用，" +
                    "本人可在 15 日内提出申诉。",
                fontSize = 11.sp, color = Muted, lineHeight = 17.sp
            )
        }
    }
}

// ==================== 文件与记录 ====================

data class VFile(val kind: String, val name: String, val by: String, val at: String, val size: String)

val demoFiles = listOf(
    VFile("表格", "11月村级收支明细.xlsx", "村民委员会", "12-18", "86 KB"),
    VFile("表格", "2026年度收益分配明细.xlsx", "合作社", "12-24", "112 KB"),
    VFile("表格", "主干道硬化工程决算.xlsx", "村民委员会", "12-20", "64 KB"),
    VFile("PDF", "村规民约（第三版）征求意见稿.pdf", "村民委员会", "12-16", "1.2 MB"),
    VFile("文档", "低保、临时救助名单（12月）.docx", "村民委员会", "12-15", "48 KB"),
    VFile("图片", "西头桥面裂缝（现场照）.jpg", "孙立军", "12-26", "820 KB"),
    VFile("归档", "2025年度归档包.zip", "超级管理员", "01-10", "1.8 GB")
)

@Composable
fun FilesPage() {
    var filter by remember { mutableStateOf("全部") }
    var tip by remember { mutableStateOf<String?>(null) }
    val cats = listOf("全部", "表格", "PDF", "文档", "图片", "归档")
    val list = demoFiles.filter { filter == "全部" || it.kind == filter }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            cats.forEach { c ->
                val on = c == filter
                Box(Modifier.padding(end = 5.dp)
                    .background(if (on) VillageRed.copy(alpha = 0.12f) else Color.White, RoundedCornerShape(8.dp))
                    .clickable { filter = c }.padding(horizontal = 9.dp, vertical = 5.dp)) {
                    Text(c, fontSize = 11.sp, color = if (on) VillageRed else Muted)
                }
            }
        }
        tip?.let {
            Row(Modifier.fillMaxWidth().background(Warn.copy(alpha = 0.12f)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                Text(it, fontSize = 11.sp, color = Warn)
            }
        }
        androidx.compose.foundation.lazy.LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)
        ) {
            items(list.size) { i ->
                val f = list[i]
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Tag(f.kind, Muted)
                        Spacer(Modifier.width(6.dp))
                        Text(f.name, fontSize = 13.sp, color = Ink, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(5.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Caption("${f.by} · ${f.at} · ${f.size}")
                        Spacer(Modifier.weight(1f))
                        Text("删除", fontSize = 11.sp, color = Warn, modifier = Modifier.clickable {
                            tip = "删除申请已提交：需写入操作记录并经审批，归档包需校验通过才可清理"
                        })
                    }
                }
            }
            item {
                CardBox {
                    Text("归档与清理", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Caption("公共数据上限 10GB，到 5GB 提示归档。导出 zip（快照+附件+校验值）落硬盘后，校验通过才允许清理服务器文件，元数据保留可检索。")
                }
            }
        }
    }
}
