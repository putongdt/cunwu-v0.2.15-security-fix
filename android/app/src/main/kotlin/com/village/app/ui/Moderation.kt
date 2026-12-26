package com.village.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.village.app.data.Demo2
import androidx.compose.ui.graphics.Color

/** 言论管理：清理出格言论、禁言、暂停会话（只处理言论本身，不处理观点） */
@Composable
fun ModerationPage(onBack: () -> Unit) {
    var q by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<Demo2.M?>(null) }
    var kind by remember { mutableStateOf(Demo2.MOD_KINDS.first()) }
    var days by remember { mutableStateOf(7) }
    var reason by remember { mutableStateOf("") }
    var tip by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(Paper)) {
        Column(Modifier.padding(16.dp)) {
            Text("言论管理", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(4.dp))
            Caption("清理出格言论、限制发言、暂停发起会话。处置范围只到言论与发言权，不涉及观点对错。")
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            CardBox {
                Text("处置谁", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = q, onValueChange = { q = it },
                    placeholder = { Text("输入成员姓名或小组搜索", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                val hits = if (q.isBlank()) emptyList() else Demo2.members.filter {
                    it.name.contains(q.trim()) || Demo2.groupOf(it).contains(q.trim())
                }.take(6)
                if (hits.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    hits.forEach { m ->
                        Row(Modifier.fillMaxWidth().clickable { picked = m; q = "" }
                            .padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(m.name, fontSize = 13.sp, color = Ink, modifier = Modifier.weight(1f))
                            Tag(Demo2.groupOf(m), Muted)
                        }
                    }
                }
                picked?.let { m ->
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("已选：${m.name}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = VillageRed)
                        Spacer(Modifier.width(6.dp))
                        Tag(Demo2.groupOf(m), Muted)
                        Spacer(Modifier.weight(1f))
                        Text("重选", fontSize = 11.sp, color = Muted, modifier = Modifier.clickable { picked = null })
                    }
                    val bs = Demo2.bansOf(m.id)
                    if (bs.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Caption("当前已被限制：" + bs.joinToString("、") { it.kind })
                    }
                }
            }

            CardBox {
                Text("怎么处置", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(6.dp))
                Demo2.MOD_KINDS.forEach { k ->
                    Row(Modifier.fillMaxWidth().clickable { kind = k }.padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(if (kind == k) "◉" else "○", fontSize = 14.sp, color = if (kind == k) VillageRed else Muted)
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text(k, fontSize = 13.sp, color = Ink)
                            Caption(when (k) {
                                "禁言广播" -> "仍可在小组群、私聊发言，只是不能在村广播张帖"
                                "禁言全部聊天" -> "所有聊天都不能发言，仍可查看消息与村务"
                                else -> "不能再发起单聊或拉群，别人拉他进群仍可接收"
                            })
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("期限", fontSize = 12.sp, color = Muted)
                Spacer(Modifier.height(4.dp))
                Row {
                    Demo2.MOD_DAYS.forEach { d ->
                        Box(Modifier.padding(end = 6.dp)
                            .background(if (days == d) VillageRed else Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                            .clickable { days = d }.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("${d} 天", fontSize = 12.sp, color = if (days == d) Color.White else Ink)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = reason, onValueChange = { reason = it },
                    placeholder = { Text("原因（必填，会告知本人并写入操作记录）", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 70.dp))
                Spacer(Modifier.height(8.dp))
                PrimaryButton("确认处置", enabled = picked != null && reason.isNotBlank()) {
                    val m = picked ?: return@PrimaryButton
                    Demo2.addBan(m.id, kind, reason, days)
                    tip = "已对 ${m.name} 执行「$kind」（${days} 天），已写入操作记录"
                    reason = ""; picked = null
                }
                tip?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, fontSize = 11.sp, color = Online)
                }
            }

            CardBox {
                Text("当前限制（${Demo2.bans.size}）", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(4.dp))
                if (Demo2.bans.isEmpty()) {
                    Caption("当前没有被限制的成员。")
                } else {
                    Demo2.bans.forEach { b ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(Demo2.member(b.memberId)?.name ?: "成员", fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold, color = Ink)
                                Spacer(Modifier.width(6.dp))
                                Tag(b.kind, Warn)
                                Spacer(Modifier.weight(1f))
                                Text("解除", fontSize = 12.sp, color = VillageRed,
                                    modifier = Modifier.clickable { Demo2.liftBan(b.id) })
                            }
                            Spacer(Modifier.height(2.dp))
                            Caption("${b.until} · 由 ${b.by} 于 ${b.at} 处置")
                            Caption("原因：${b.reason}")
                        }
                    }
                }
            }

            CardBox {
                Text("清理与处置记录", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(4.dp))
                Caption("删除的消息不再显示原文，只留“已删除 + 原因”；记录同步进操作记录，任何人不得删除。")
                Spacer(Modifier.height(6.dp))
                Demo2.modRecs.take(12).forEach { r ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Tag(r.action, Muted)
                            Spacer(Modifier.width(6.dp))
                            Text(r.target, fontSize = 12.sp, color = Ink, modifier = Modifier.weight(1f))
                            Caption(r.at)
                        }
                        Spacer(Modifier.height(2.dp))
                        Caption("${r.actor} · ${r.reason}")
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            CardBox {
                Text("边界（写进说明文档）", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(4.dp))
                Caption("① 只处置言论与发言权，不因观点不同处置任何人；② 每次处置必须写原因，本人可见；③ 本人有异议可到意见箱实名反映，由村两委 5 人 + 监委会主任共 6 人复核；④ 删消息不删留痕，防止事后查不清。")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** 删除消息时填写原因 */
@Composable
fun ReasonDialog(title: String, hint: String, onCancel: () -> Unit, onOk: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(hint, fontSize = 12.sp, color = Muted)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = text, onValueChange = { text = it },
                    placeholder = { Text("原因（必填）", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 70.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text))
            }
        },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onOk(text.trim()) }, enabled = text.isNotBlank()) {
                Text("确认删除", fontSize = 13.sp, color = VillageRed)
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("取消", fontSize = 13.sp, color = Muted) } }
    )
}
