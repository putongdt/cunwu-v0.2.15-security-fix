package com.village.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.village.app.data.Demo2

/** 意见箱：实名、纯文本、500 字；每条可实名留言（100 字）；本人可删，他人删需村委全体同意 */
@Composable
fun IdeaBoxPage() {
    var kind by remember { mutableStateOf("意见") }
    var text by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var writing by remember { mutableStateOf(false) }
    var replyTo by remember { mutableStateOf<Long?>(null) }
    var reply by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }

    LazyColumn(contentPadding = ListPad()) {
        item {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Caption("所有成员实名发表意见、建议或反映问题，不设匿名。纯文本，500 字以内。本人可随时删除自己的内容；他人删除必须经村两委 5 人 + 监委会主任共 ${Demo2.committeeSix.size} 人同意。")
                Spacer(Modifier.height(6.dp))
                if (!writing) {
                    Row {
                        Text("＋ 我要提一条（实名，不匿名）", fontSize = 13.sp, color = VillageRed, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { writing = true; msg = null })
                        Spacer(Modifier.width(14.dp))
                        Caption("当前身份：${Demo2.nameOf(Demo2.me)}（${Demo2.groupOf(Demo2.me)}）· 实名")
                    }
                }
            }
        }
        if (writing) {
            item {
                CardBox {
                    Row {
                        Demo2.ideaKinds.forEach { k ->
                            val on = k == kind
                            Text(k, fontSize = 12.sp, color = if (on) Color.White else Muted,
                                modifier = Modifier.padding(end = 6.dp)
                                    .background(if (on) VillageRed else Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                                    .clickable { kind = k }.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = text, onValueChange = { if (it.length <= 500) text = it },
                        placeholder = { Text("实名发表，纯文本。请说清什么事、哪个位置、希望怎么办", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Row {
                        Caption("${text.length}/500 字 · 上限 500")
                        Spacer(Modifier.weight(1f))
                        Text("取消", fontSize = 12.sp, color = Muted,
                            modifier = Modifier.clickable { writing = false; text = "" })
                        Spacer(Modifier.width(14.dp))
                        Text("发表", fontSize = 13.sp, color = VillageRed, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                val e = Demo2.addIdea(kind, text)
                                msg = e ?: "已发表（实名，可自行删除）"
                                if (e == null) { text = ""; writing = false }
                            })
                    }
                }
            }
        }
        if (msg != null) item { CardBox { Text(msg!!, fontSize = 13.sp, color = if (msg!!.startsWith("已")) Online else Warn) } }

        items(Demo2.ideas.also { tick }) { idea ->
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(30.dp).height(30.dp)
                        .background(VillageRed.copy(alpha = 0.12f), RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center) { Text(idea.name.take(1), fontSize = 13.sp, color = VillageRed) }
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(idea.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
                            Spacer(Modifier.width(5.dp))
                            Tag(idea.group, Muted)
                            Spacer(Modifier.width(5.dp))
                            Tag(idea.kind, when (idea.kind) {
                                "反映问题" -> Warn; "建议" -> Color(0xFF2F6FB3); else -> VillageRed
                            })
                        }
                        Spacer(Modifier.height(2.dp))
                        Caption("${idea.at} · 实名")
                    }
                    if (idea.mine) Text("删除", fontSize = 11.sp, color = Warn, modifier = Modifier.clickable {
                        Demo2.deleteIdea(idea.id); msg = "已删除（本人操作）"; tick++
                    }) else Text("提请删除", fontSize = 11.sp, color = Muted, modifier = Modifier.clickable {
                        msg = Demo2.deleteIdea(idea.id) ?: "已删除"; tick++
                    })
                }
                Spacer(Modifier.height(6.dp))
                Text(idea.text, fontSize = 13.sp, color = Ink, lineHeight = 20.sp)

                if (idea.comments.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Divider8()
                    Spacer(Modifier.height(6.dp))
                    idea.comments.forEach { c ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                            Text(c.name, fontSize = 12.sp, color = Color(0xFF2F6FB3), fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(5.dp))
                            Text(c.text, fontSize = 12.sp, color = Ink, lineHeight = 18.sp,
                                modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(4.dp))
                            Text(if (c.mine) "删" else "提请删", fontSize = 10.sp,
                                color = if (c.mine) Warn else Muted, modifier = Modifier.clickable {
                                    msg = Demo2.deleteComment(idea.id, c.id) ?: "已删除"; tick++
                                })
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                if (replyTo == idea.id) {
                    OutlinedTextField(
                        value = reply, onValueChange = { if (it.length <= 100) reply = it },
                        placeholder = { Text("实名留言，100 字以内", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 70.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Row {
                        Caption("${reply.length}/100 字")
                        Spacer(Modifier.weight(1f))
                        Text("取消", fontSize = 12.sp, color = Muted,
                            modifier = Modifier.clickable { replyTo = null; reply = "" })
                        Spacer(Modifier.width(12.dp))
                        Text("发送留言", fontSize = 13.sp, color = VillageRed, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                val e = Demo2.addComment(idea.id, reply)
                                msg = e ?: "已留言"
                                if (e == null) { replyTo = null; reply = "" }
                                tick++
                            })
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("实名留言", fontSize = 11.sp, color = VillageRed,
                            modifier = Modifier.clickable { replyTo = idea.id; reply = ""; msg = null })
                        Spacer(Modifier.width(10.dp))
                        Caption("${idea.comments.size} 条留言 · 每条 100 字以内")
                        Spacer(Modifier.weight(1f))
                        if (!idea.mine) {
                            val n = Demo2.voteCountOf(Demo2.voteKeyForIdea(idea.id))
                            if (n > 0) Tag("删除待同意 $n/${Demo2.committeeSix.size}", Warn)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** 服务器与存储：扫码配置、缓存期限、文件上限、2G 容量提醒 */
@Composable
fun ServerPage() {
    val used = Demo2.serverUsedGB
    val pct = (used / Demo2.SERVER_QUOTA_GB).coerceIn(0.0, 1.0)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        CardBox {
            Text("服务器地址", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(4.dp))
            Text(Demo2.SERVER_URL, fontSize = 13.sp, color = Color(0xFF2F6FB3), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Caption("服务器端自动探测可用地址 → 生成二维码 → 客户端扫码后自动写入配置，全程 HTTPS（TLS）传输。不再设电脑后台，只有客户端：电脑 / 安卓 / 苹果 / 华为。")
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                QrPlaceholder(Demo2.SERVER_URL)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Caption("这是地址二维码的示意，正式版由服务器端生成真码。")
                    Spacer(Modifier.height(4.dp))
                    Caption("客户端动作：扫码 → 校验域名与证书 → 写入本地配置 → 建连。地址变更只需重新扫码，不用逐台改。")
                }
            }
        }

        CardBox {
            Text("村务数据存储", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(6.dp))
            Text("${String.format("%.2f", used)} GB / ${Demo2.SERVER_QUOTA_GB} GB", fontSize = 13.sp, color = Ink)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).background(Color(0xFFEDE7DE), RoundedCornerShape(4.dp))) {
                Box(Modifier.fillMaxWidth(pct.toFloat()).height(8.dp)
                    .background(if (pct > 0.9) Warn else Color(0xFF2E9E5B), RoundedCornerShape(4.dp)))
            }
            Spacer(Modifier.height(6.dp))
            Caption("村务栏（公告、议事、红白事、公开、意见箱）全部保存在服务器，可随时导入、修改、删除。")
            Spacer(Modifier.height(4.dp))
            if (pct > 0.9) {
                Text("已超过 90%，请通知管理员清理：导出归档到硬盘后再删服务器副本。",
                    fontSize = 12.sp, color = Warn, lineHeight = 18.sp)
            } else {
                Caption("超过 2 GB 时服务器自动通知管理员清理（导出到硬盘归档后再删）。")
            }
        }

        CardBox {
            Text("缓存与留存", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(6.dp))
            listOf(
                "聊天记录（含村广播、本组群聊、单聊）全部在本机长期留存，服务器不作长期保存",
                "村广播：服务器只缓存最近 ${Demo2.CACHE_BROADCAST_DAYS} 天，过期自动清理",
                "其他聊天：服务器只缓存最近 ${Demo2.CACHE_CHAT_DAYS} 天",
                "聊天中的单个文件不超过 ${Demo2.MAX_FILE_MB} MB，超过则不能发送",
                "私聊内容不落服务器；群聊落服务器仅为多端同步，到期即清"
            ).forEach {
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                    Text("·", fontSize = 13.sp, color = Muted)
                    Spacer(Modifier.width(6.dp))
                    Text(it, fontSize = 12.sp, color = Ink, lineHeight = 18.sp)
                }
            }
        }

        CardBox {
            Text("同步机制", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(6.dp))
            Caption("管理员登录后即可在客户端改架构、审成员 → 变更提交服务器 → 服务器下发到全部成员客户端。不再有需要单独维护的电脑后台。")
            Spacer(Modifier.height(6.dp))
            Caption("断网时以本机数据为准，恢复网络后按服务器版本覆盖并补偿本地新增内容。")
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** 二维码占位：按地址哈希画出点阵，仅作示意 */
@Composable
private fun QrPlaceholder(seed: String) {
    val n = 21
    var h = seed.hashCode().toLong() and 0x7fffffffL
    Column(Modifier.width(104.dp).height(104.dp).background(Color.White)
        .padding(6.dp)) {
        repeat(n) {
            Row(Modifier.weight(1f)) {
                repeat(n) {
                    h = (h * 1103515245 + 12345) and 0x7fffffffL
                    val on = (h shr 8) % 3 != 0L
                    Box(Modifier.weight(1f).fillMaxHeight()
                        .background(if (on) Ink else Color.White))
                }
            }
        }
    }
}
