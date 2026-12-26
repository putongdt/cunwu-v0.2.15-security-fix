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

/** 我的资料：昵称/手机/邮箱/社交账号自己改；实名与年龄只能提交申请，等超管同意 */
@Composable
fun ProfilePage() {
    val m = Demo2.me
    var nick by remember(Demo2.meId) { mutableStateOf(Demo2.nickOf(m)) }
    var phone by remember(Demo2.meId) { mutableStateOf(Demo2.phoneOf(m)) }
    var email by remember(Demo2.meId) { mutableStateOf(Demo2.emailOf(m)) }
    var social by remember(Demo2.meId) { mutableStateOf(Demo2.socialOf(m)) }
    var msg by remember { mutableStateOf<String?>(null) }

    var askName by remember { mutableStateOf(false) }
    var askAge by remember { mutableStateOf(false) }
    var newVal by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        CardBox {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(44.dp).height(44.dp).background(VillageRed.copy(alpha = 0.12f), RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center) { Text(Demo2.nameOf(m).take(1), fontSize = 17.sp, color = VillageRed) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(Demo2.nameOf(m), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.height(2.dp))
                    Caption("${Demo2.groupOf(m)} · ${Demo2.ageOf(m)} 岁（${Demo2.birthOf(m)} 年生）")
                }
                if (Demo2.isAdmin()) Tag("超级管理员", VillageRed) else Tag("村民", Muted)
            }
            Spacer(Modifier.height(6.dp))
            Caption("年龄按出生年自动推算，过一年自己加 1，不需要任何人手动维护。")
        }

        if (msg != null) {
            CardBox { Text(msg!!, fontSize = 13.sp, color = if (msg!!.startsWith("已")) Online else Warn) }
        }

        CardBox {
            Text("实名信息（本人不能直接改）", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("真名", fontSize = 13.sp, color = Muted, modifier = Modifier.width(70.dp))
                Text(Demo2.nameOf(m), fontSize = 13.sp, color = Ink, modifier = Modifier.weight(1f))
                Text("申请变更", fontSize = 11.sp, color = VillageRed,
                    modifier = Modifier.clickable { askName = true; askAge = false; newVal = Demo2.nameOf(m); reason = "" })
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("年龄", fontSize = 13.sp, color = Muted, modifier = Modifier.width(70.dp))
                Text("${Demo2.ageOf(m)} 岁 · ${Demo2.birthOf(m)} 年生", fontSize = 13.sp, color = Ink,
                    modifier = Modifier.weight(1f))
                Text("申请更正", fontSize = 11.sp, color = VillageRed,
                    modifier = Modifier.clickable { askAge = true; askName = false; newVal = Demo2.ageOf(m).toString(); reason = "" })
            }
            Spacer(Modifier.height(4.dp))
            Caption("实名与年龄是村级档案的基础，改一次就要留一次痕。提交后由三位超级管理员之一同意才生效，本人和其他任何成员都改不了。")

            if (askName || askAge) {
                Spacer(Modifier.height(8.dp))
                Divider8()
                Spacer(Modifier.height(8.dp))
                Text(if (askName) "申请变更真名" else "申请更正年龄", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = newVal, onValueChange = { newVal = it }, singleLine = true,
                    label = { Text(if (askName) "新的真名" else "正确的年龄（岁）", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = reason, onValueChange = { reason = it },
                    label = { Text("变更理由（会写入操作记录）", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row {
                    Box(Modifier.weight(1f).background(VillageRed, RoundedCornerShape(8.dp))
                        .clickable {
                            val e = Demo2.submitEdit(Demo2.meId, if (askName) "真名" else "年龄", newVal, reason)
                            msg = e?.let { "未提交：$it" } ?: "已提交，等待超级管理员同意"
                            if (e == null) { askName = false; askAge = false }
                        }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                        Text("提交申请", color = Color.White, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f).background(Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                        .clickable { askName = false; askAge = false }.padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center) { Text("取消", color = Muted, fontSize = 13.sp) }
                }
            }
        }

        CardBox {
            Text("自己填的资料", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(4.dp))
            Caption("昵称、手机号、邮箱、社交账号：想填就填，想公开就公开，不涉实名，本人随时改")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = nick, onValueChange = { nick = it }, singleLine = true,
                label = { Text("昵称", fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = phone, onValueChange = { phone = it }, singleLine = true,
                label = { Text("手机号", fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = email, onValueChange = { email = it }, singleLine = true,
                label = { Text("邮箱", fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = social, onValueChange = { social = it }, singleLine = true,
                label = { Text("社交账号（微信/QQ 等，选填）", fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            PrimaryButton("保存资料") {
                Demo2.saveFreeProfile(Demo2.meId, nick, phone, email, social)
                msg = "已保存：昵称、手机、邮箱、社交账号"
            }
        }

        CardBox {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("我的职务", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.weight(1f))
                if (Demo2.isAdmin()) Tag("三席超管", VillageRed)
            }
            Spacer(Modifier.height(4.dp))
            if (Demo2.postsOf(m).isEmpty()) Caption("暂无村级职务")
            Demo2.postsOf(m).forEach { p ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tag(p.substringBefore("·"), Color(0xFF2F6FB3))
                    Spacer(Modifier.width(6.dp))
                    Text(p.substringAfter("·"), fontSize = 13.sp, color = Ink, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(6.dp))
            Caption("职务带来的权限：" + Demo2.rolePermsOf(m).joinToString("、").ifBlank { "无" })
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** 实名 / 年龄变更审批：只有超级管理员能同意，同意后才写进档案并留痕 */
@Composable
fun ApprovalPage() {
    var msg by remember { mutableStateOf<String?>(null) }
    var rejecting by remember { mutableStateOf<Long?>(null) }
    var reason by remember { mutableStateOf("") }

    LazyColumn(contentPadding = ListPad()) {
        item {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Caption("成员提交的真名、年龄变更都在这里。同意即写入实名档案；驳回要写理由，成员可复查。全部进操作记录，不可删除。")
                Spacer(Modifier.height(4.dp))
                Caption("待处理 ${Demo2.editReqs.size} 条 · 超管之间互相制约，本人不能批准自己的申请")
            }
        }
        if (msg != null) item { CardBox { Text(msg!!, fontSize = 13.sp, color = if (msg!!.startsWith("已")) Online else Warn) } }
        if (Demo2.editReqs.isEmpty()) {
            item { CardBox { Caption("暂无待处理申请") } }
        }
        items(Demo2.editReqs) { r ->
            val self = r.memberId == Demo2.meId
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(r.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.width(6.dp))
                    Tag(r.field, if (r.field == "真名") Color(0xFFB33A2B) else Warn)
                    Spacer(Modifier.weight(1f))
                    Caption(r.at)
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(r.from, fontSize = 13.sp, color = Muted)
                    Text("  →  ", fontSize = 13.sp, color = Muted)
                    Text(r.to, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
                }
                Spacer(Modifier.height(4.dp))
                Caption("理由：${r.note}")
                Spacer(Modifier.height(8.dp))
                if (self) {
                    Caption("这是你自己的申请：需要另一名超级管理员同意，你不能自己批")
                } else {
                    Row {
                        Box(Modifier.weight(1f).background(VillageRed, RoundedCornerShape(8.dp))
                            .clickable {
                                val e = Demo2.approveEdit(r.id)
                                msg = e?.let { "未生效：$it" } ?: "已同意：${r.name} 的${r.field} → ${r.to}"
                            }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                            Text("同意并写入档案", color = Color.White, fontSize = 13.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f).background(Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                            .clickable { rejecting = if (rejecting == r.id) null else r.id; reason = "" }
                            .padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                            Text("驳回", color = Muted, fontSize = 13.sp)
                        }
                    }
                }
                if (rejecting == r.id) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = reason, onValueChange = { reason = it },
                        label = { Text("驳回理由", fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    PrimaryButton("确认驳回", enabled = reason.isNotBlank()) {
                        Demo2.rejectEdit(r.id, reason); rejecting = null
                        msg = "已驳回：${r.name}"
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
