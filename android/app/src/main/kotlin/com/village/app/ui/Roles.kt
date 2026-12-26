package com.village.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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

/**
 * 任职与权限：村两委职务、小组长、任何新增组织的职务都能随时改；
 * 权限既可按人给，也可按“组织·职务”批量给，人员一动权限自动跟着走。
 */

private val ORG_TYPES = listOf("党支部", "村委会", "合作社", "监委会")

private fun orgUnits(): List<Demo2.Unit> = Demo2.units.filter { it.type in ORG_TYPES }

// ==================== 村两委 / 小组长一览：直接换人 ====================

private data class Seat(val label: String, val org: String, val post: String, val unitId: Long = 0L, val isLeader: Boolean = false)

@Composable
fun CommitteePage() {
    var picking by remember { mutableStateOf<Seat?>(null) }
    var q by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }
    var msg by remember { mutableStateOf<String?>(null) }

    val seats = remember(tick, Demo2.units.size, Demo2.memberPosts.size) {
        buildList {
            orgUnits().forEach { u ->
                Demo2.catalogOf(u.name).forEach { p -> add(Seat("${u.name}·$p", u.name, p)) }
            }
        }
    }
    val groupUnits = Demo2.units.filter { it.type == "小组" }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            Caption("点任意职务即可换人；一把手职务（书记、主任、理事长、监事长等）新任命会自动让原任职者卸任。多设的职务名可在「职务与任职」里增删。")
            if (msg != null) {
                Spacer(Modifier.height(6.dp))
                Text(msg!!, fontSize = 12.sp, color = if (msg!!.startsWith("已")) Online else Warn)
            }
        }
        LazyColumn(contentPadding = ListPad()) {
            item { SecTitle("村级职务（党支部 / 村委会 / 合作社 / 监委会）", seats.size) }
            items(seats) { s ->
                val holder = Demo2.members.filter { Demo2.postsOf(it).contains("${s.org}·${s.post}") }
                Row(Modifier.fillMaxWidth().background(Color.White).clickable {
                    picking = s; q = ""
                }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.post, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                            Spacer(Modifier.width(6.dp))
                            Tag(s.org, Muted)
                        }
                        Spacer(Modifier.height(2.dp))
                        Caption(
                            if (holder.isEmpty()) "空缺 · 点此任命"
                            else holder.joinToString("、") { "${it.name}（${Demo2.groupOf(it)}）" }
                        )
                    }
                    Text(if (holder.isEmpty()) "任命" else "换人", fontSize = 12.sp, color = VillageRed)
                }
                Divider8()
            }

            item {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text("村级以下：不设职务，只给本组权限", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.height(3.dp))
                    Caption("小组、片区这级没什么独立职能，所以不挂“组长”“网格员”这类职务名，只给“发起本组公告 / 本组议事 / 本组群发”三项权限。谁管事就给谁点权限，人不干了收回即可。")
                }
            }
            items(groupUnits) { u ->
                val holders = Demo2.members.filter {
                    Demo2.memberUnit[it.id] == u.id && Demo2.permsOf(it.id).contains("发起本组公告")
                }
                Row(Modifier.fillMaxWidth().background(Color.White).clickable {
                    picking = Seat("${u.name}本组权限", u.name, "", u.id); q = ""
                }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(u.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                            Spacer(Modifier.width(6.dp))
                            Tag("仅权限", Muted)
                        }
                        Spacer(Modifier.height(2.dp))
                        Caption(
                            if (holders.isEmpty()) "暂无人可发本组公告 · 点此授权"
                            else "可发本组公告：" + holders.joinToString("、") { it.name }
                        )
                    }
                    Text("授权", fontSize = 12.sp, color = VillageRed)
                }
                Divider8()
            }

            if (picking != null) {
                item {
                    val s = picking!!
                    val hits = Demo2.members.filter {
                        q.isBlank() || it.name.contains(q) || Demo2.groupOf(it).contains(q)
                    }.take(40)
                    CardBox {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("任命：${s.label}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                                Caption(if (s.unitId != 0L) "点谁就给谁本组三项权限（发本组公告 / 本组议事 / 本组群发），不标职务" else "任命后该成员立即出现在对应组织名单与权限里")
                            }
                            Text("收起", fontSize = 12.sp, color = Muted, modifier = Modifier.clickable { picking = null })
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(value = q, onValueChange = { q = it }, singleLine = true,
                            placeholder = { Text("搜姓名 / 小组", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        if (s.unitId == 0L) {
                            Text("免去现任职（置为空缺）", fontSize = 11.sp, color = Warn, modifier = Modifier.clickable {
                                Demo2.members.forEach { m ->
                                    if (Demo2.postsOf(m).contains("${s.org}·${s.post}")) Demo2.assignPost(m.id, s.org, s.post, false)
                                }
                                msg = "已免去：${s.label}"; picking = null; tick++
                            })
                            Spacer(Modifier.height(4.dp))
                        }
                        hits.forEach { m ->
                            val has = Demo2.permsOf(m.id).contains("发起本组公告")
                            Row(Modifier.fillMaxWidth().clickable {
                                if (s.unitId != 0L) {
                                    Demo2.toggleGroupPerms(m.id, s.unitId, !has)
                                    msg = if (has) "已收回：${m.name} 的本组权限" else "已授权：${m.name} 可发${s.org}公告/议事、本组群发"
                                } else {
                                    // 同一组织内的其他职务保留，只加/换这一项
                                    Demo2.assignPost(m.id, s.org, s.post, true)
                                    msg = "已任命：${m.name} → ${s.label}"
                                }
                                picking = null; tick++
                            }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(m.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
                                Spacer(Modifier.width(6.dp))
                                Tag(Demo2.groupOf(m), Muted)
                                Spacer(Modifier.weight(1f))
                                if (s.unitId != 0L) {
                                    if (has) Tag("已有本组权限", VillageRed)
                                } else if (Demo2.postsOf(m).isNotEmpty()) {
                                    Caption(Demo2.postsOf(m).joinToString("、") { it.substringAfter("·") })
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ==================== 职务与任职：按人调整 ====================

@Composable
fun PostsPage() {
    var q by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<Long?>(null) }
    var org by remember { mutableStateOf("") }
    var addingPost by remember { mutableStateOf(false) }
    var newPost by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }

    val hits = remember(q, tick, Demo2.memberPosts.size) {
        Demo2.members.filter { q.isBlank() || it.name.contains(q) || Demo2.groupOf(it).contains(q) }.take(50)
    }

    LazyColumn(contentPadding = ListPad()) {
        item {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Caption("只给村级组织（党支部 / 村委会 / 合作社 / 监委会及新增村级组织）设职务。小组、片区这级不设职务，在「村级职务与小组权限」里直接给本组权限。")
            }
        }
        if (msg != null) item { CardBox { Text(msg!!, fontSize = 13.sp, color = if (msg!!.startsWith("已")) Online else Warn) } }
        item {
            OutlinedTextField(value = q, onValueChange = { q = it }, singleLine = true,
                placeholder = { Text("搜姓名 / 小组", fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp))
        }
        items(hits) { m ->
            val posts = Demo2.postsOf(m)
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(m.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.width(6.dp))
                    Tag(Demo2.groupOf(m), Muted)
                    Spacer(Modifier.weight(1f))
                    Text(if (open == m.id) "收起" else "任命", fontSize = 12.sp, color = VillageRed,
                        modifier = Modifier.clickable {
                            open = if (open == m.id) null else m.id; org = ""; addingPost = false
                        })
                }
                Spacer(Modifier.height(4.dp))
                if (posts.isEmpty()) Caption("暂无职务（普通村民）")
                posts.forEach { p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Tag(p.substringBefore("·"), Color(0xFF2F6FB3))
                        Spacer(Modifier.width(6.dp))
                        Text(p.substringAfter("·"), fontSize = 13.sp, color = Ink, modifier = Modifier.weight(1f))
                        Text("免职", fontSize = 11.sp, color = Warn, modifier = Modifier.clickable {
                            Demo2.assignPost(m.id, p.substringBefore("·"), p.substringAfter("·"), false)
                            msg = "已免职：${m.name} · ${p}"; tick++
                        })
                    }
                }
                if (open == m.id) {
                    Spacer(Modifier.height(8.dp))
                    Divider8()
                    Spacer(Modifier.height(8.dp))
                    Caption("选择组织")
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth()) {
                        orgUnits().forEach { u ->
                            val on = org == u.name
                            Text(u.name.removePrefix("村"), fontSize = 11.sp,
                                color = if (on) Color.White else Ink,
                                modifier = Modifier.padding(end = 4.dp)
                                    .background(if (on) Color(0xFF2F6FB3) else Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                                    .clickable { org = u.name }.padding(horizontal = 8.dp, vertical = 5.dp))
                        }
                    }
                    if (org.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Caption("$org 的职务（点一下即任命）")
                        Spacer(Modifier.height(4.dp))
                        Demo2.catalogOf(org).chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                row.forEach { p ->
                                    val on = posts.contains("$org·$p")
                                    Box(Modifier.weight(1f).padding(end = 4.dp)
                                        .background(if (on) VillageRed.copy(alpha = 0.12f) else Color(0xFFF4F1EC), RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (!on) {
                                                Demo2.assignPost(m.id, org, p, true)
                                                msg = "已任命：${m.name} → $org·$p"
                                            }
                                            tick++
                                        }.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                        Text((if (on) "✓ " else "") + p, fontSize = 11.sp,
                                            color = if (on) VillageRed else Muted)
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        if (!addingPost) {
                            Text("＋ 这个组织还有别的职务名", fontSize = 11.sp, color = Color(0xFF2F6FB3),
                                modifier = Modifier.clickable { addingPost = true })
                        } else {
                            OutlinedTextField(value = newPost, onValueChange = { newPost = it }, singleLine = true,
                                placeholder = { Text("如：乡村振兴专干", fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(4.dp))
                            Row {
                                Text("保存职务名", fontSize = 12.sp, color = VillageRed, modifier = Modifier.clickable {
                                    Demo2.addPostName(org, newPost); msg = "已新增职务：$org·$newPost"
                                    newPost = ""; addingPost = false; tick++
                                })
                                Spacer(Modifier.width(14.dp))
                                Text("取消", fontSize = 12.sp, color = Muted, modifier = Modifier.clickable { addingPost = false })
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

// ==================== 按职务授权 ====================

@Composable
fun RolePermPage() {
    var open by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }
    var newPerm by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }

    val roles = remember(tick, Demo2.units.size, Demo2.postCatalog.size, Demo2.rolePerms.size) {
        buildList {
            orgUnits().forEach { u -> Demo2.catalogOf(u.name).forEach { p -> add("${u.name}·$p") } }
        }
    }

    LazyColumn(contentPadding = ListPad()) {
        item {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Caption("按“组织·职务”授权：谁坐上这个位置就自动有这些权限，换人不用重新点。个人额外授权在「权限管理」里单独加，两者取并集。")
            }
        }
        if (msg != null) item { CardBox { Text(msg!!, fontSize = 13.sp, color = if (msg!!.startsWith("已")) Online else Warn) } }
        items(roles) { role ->
            val set = Demo2.rolePerms[role] ?: emptySet()
            val holders = Demo2.members.filter { Demo2.postsOf(it).contains(role) }
            CardBox {
                Row(Modifier.fillMaxWidth().clickable { open = if (open == role) null else role },
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(role.substringAfter("·"), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.height(2.dp))
                        Caption(role.substringBefore("·") + " · " +
                            (if (holders.isEmpty()) "现无任职人" else holders.joinToString("、") { it.name }))
                    }
                    Tag("${set.size} 项", if (set.isEmpty()) Muted else VillageRed)
                }
                if (open == role) {
                    Spacer(Modifier.height(8.dp))
                    Demo2.ALL_PERMS.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            row.forEach { p ->
                                val on = set.contains(p)
                                Box(Modifier.weight(1f).padding(end = 4.dp)
                                    .background(if (on) VillageRed.copy(alpha = 0.12f) else Color(0xFFF4F1EC), RoundedCornerShape(8.dp))
                                    .clickable {
                                        val cur = Demo2.rolePerms.getOrPut(role) { mutableSetOf() }
                                        if (on) cur.remove(p) else cur.add(p)
                                        msg = "已更新：$role（${cur.size} 项）"; tick++
                                    }.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                    Text((if (on) "✓ " else "") + p, fontSize = 11.sp,
                                        color = if (on) VillageRed else Muted)
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    if (holders.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Caption("当前生效人：" + holders.joinToString("、") { "${it.name}(${Demo2.permsOf(it.id).size} 项)" })
                    }
                }
            }
        }
        item {
            CardBox {
                Text("权限项管理", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(4.dp))
                Caption("默认 ${Demo2.ALL_PERMS.size} 项；村里有特殊事项可自加（如“管理集体资产台账”），加完就能按人或按职务授出去。")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = newPerm, onValueChange = { newPerm = it }, singleLine = true,
                    placeholder = { Text("新增权限名", fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                PrimaryButton("加入权限清单", enabled = newPerm.isNotBlank() && !Demo2.ALL_PERMS.contains(newPerm.trim())) {
                    Demo2.ALL_PERMS.add(newPerm.trim()); Demo2.addLog("调整权限清单", "新增权限", newPerm.trim())
                    msg = "已新增权限：${newPerm.trim()}"; newPerm = ""; tick++
                }
                Spacer(Modifier.height(6.dp))
                Text("新增的自定义权限可长按删除：点右侧 ✕ 仅当无人持有时生效", fontSize = 10.sp, color = Muted)
                Spacer(Modifier.height(4.dp))
                Demo2.ALL_PERMS.forEach { p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p, fontSize = 12.sp, color = Ink, modifier = Modifier.weight(1f))
                        Text("✕", fontSize = 12.sp, color = Muted, modifier = Modifier.clickable {
                            val used = Demo2.members.count { Demo2.permsOf(it.id).contains(p) } +
                                Demo2.rolePerms.values.count { it.contains(p) }
                            msg = if (used > 0) "不能删：还有 $used 处在使用" else {
                                Demo2.ALL_PERMS.remove(p); Demo2.addLog("调整权限清单", "删除权限", p); "已删除权限：$p"
                            }
                            tick++
                        })
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
