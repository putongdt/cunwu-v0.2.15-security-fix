package com.village.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.village.app.data.Demo2

/**
 * 组织架构管理：管理员预先搭建结构 → 审核注册时把人放进正确位置 → 之后可随时调整。
 * 三类页面共用：注册审核（ReviewPage）、架构设置（OrgEditPage）、调整成员位置（MovePage）。
 */

private val GROUP_TYPES = listOf("小组", "大队")

private fun unitColor(type: String): Color = when (type) {
    "党支部" -> Color(0xFFB33A2B)
    "村委会" -> Color(0xFFC0392B)
    "合作社" -> Color(0xFF2F6FB3)
    "监委会" -> Color(0xFF2E9E5B)
    "大队" -> Warn
    else -> Muted
}

/** 位置选择器：小组必选，兼任组织可多选 */
@Composable
fun UnitPicker(
    selected: Long,
    orgs: List<String>,
    onConfirm: (unitId: Long, orgs: List<String>) -> Unit,
    onCancel: () -> Unit
) {
    var unit by remember { mutableStateOf(selected) }
    var picked by remember { mutableStateOf(orgs) }
    val groups = Demo2.units.filter { it.type in GROUP_TYPES }
    val orgUnits = Demo2.units.filter { it.type in listOf("党支部", "村委会", "合作社", "监委会") }

    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("选择落位", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.weight(1f))
            Text("取消", fontSize = 12.sp, color = Muted, modifier = Modifier.clickable { onCancel() })
        }
        Spacer(Modifier.height(6.dp))
        Caption("先选所在小组 / 大队（同一层级按村里实际情况）")
        Spacer(Modifier.height(6.dp))
        groups.forEach { u ->
            val on = unit == u.id
            val parent = Demo2.unitName(u.parentId)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    .background(if (on) VillageRed.copy(alpha = 0.10f) else Color.Transparent, RoundedCornerShape(8.dp))
                    .clickable { unit = u.id }.padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (on) "●" else "○", fontSize = 12.sp, color = if (on) VillageRed else Muted)
                Spacer(Modifier.width(6.dp))
                Text(u.name, fontSize = 13.sp, color = Ink, modifier = Modifier.weight(1f))
                if (parent.isNotBlank()) Caption(parent)
            }
        }
        Spacer(Modifier.height(8.dp))
        Caption("兼任组织（可多选，如既是村委会委员又是合作社监事）")
        Spacer(Modifier.height(6.dp))
        orgUnits.forEach { u ->
            val on = picked.contains(u.name)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    .background(if (on) unitColor(u.type).copy(alpha = 0.10f) else Color.Transparent, RoundedCornerShape(8.dp))
                    .clickable { picked = if (on) picked - u.name else picked + u.name }
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (on) "☑" else "☐", fontSize = 12.sp, color = if (on) unitColor(u.type) else Muted)
                Spacer(Modifier.width(6.dp))
                Text(u.name, fontSize = 13.sp, color = Ink, modifier = Modifier.weight(1f))
                Tag(u.type, unitColor(u.type))
            }
        }
        Spacer(Modifier.height(10.dp))
        PrimaryButton(if (unit == 0L) "请先选择小组 / 大队" else "确定：放入 ${Demo2.unitName(unit)}", enabled = unit != 0L) {
            onConfirm(unit, picked)
        }
    }
}

// ==================== 注册审核 ====================

@Composable
fun ReviewPage() {
    var picking by remember { mutableStateOf<Long?>(null) }
    var rejectFor by remember { mutableStateOf<Long?>(null) }
    var reason by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }

    LazyColumn(contentPadding = ListPad()) {
        item {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Caption("人工核验：本人到场出示证件或网格员上门核验。核验通过后必须把成员放进组织架构的正确位置，才允许开通账号。")
                Spacer(Modifier.height(4.dp))
                Caption("待审 ${Demo2.applies.size} 人 · 已通过本月 7 人")
            }
        }
        if (msg != null) {
            item {
                CardBox {
                    Text(msg!!, fontSize = 13.sp, color = if (msg!!.startsWith("已")) Online else Warn)
                }
            }
        }
        items(Demo2.applies) { a ->
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(36.dp).height(36.dp)
                        .background(VillageRed.copy(alpha = 0.12f), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center) { Text(a.name.take(1), color = VillageRed, fontSize = 15.sp) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(a.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                            Spacer(Modifier.width(6.dp))
                            Tag("${a.age} 岁", Muted)
                        }
                        Spacer(Modifier.height(2.dp))
                        Caption("${a.phone} · 提交 ${a.at}")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("核验依据：${a.note}", fontSize = 12.sp, color = Muted, lineHeight = 17.sp)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (a.unitId != 0L) {
                        Tag("落位：${Demo2.unitName(a.unitId)}", Color(0xFF2F6FB3))
                        a.orgs.forEach { Tag(it, Muted) }
                    } else {
                        Tag("未放位置", Warn)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    Box(Modifier.weight(1f).background(if (a.unitId == 0L) Color(0xFFF2EEE7) else VillageRed, RoundedCornerShape(8.dp))
                        .clickable {
                            if (a.unitId == 0L) { picking = a.id } else {
                                val err = Demo2.approveApply(a.id)
                                msg = err?.let { "未通过：$it" } ?: "已通过：${a.name} 已加入 ${Demo2.unitName(a.unitId)}"
                            }
                        }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                        Text(
                            if (a.unitId == 0L) "放入架构" else "通过并开通账号",
                            color = if (a.unitId == 0L) Muted else Color.White, fontSize = 13.sp
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f).background(Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                        .clickable { rejectFor = if (rejectFor == a.id) null else a.id; reason = "" }
                        .padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                        Text("驳回", color = Muted, fontSize = 13.sp)
                    }
                }
                if (picking == a.id) {
                    Spacer(Modifier.height(8.dp))
                    UnitPicker(a.unitId, a.orgs, { u, o ->
                        Demo2.setApplyUnit(a.id, u, o); picking = null; msg = "已记录落位：${Demo2.unitName(u)}"
                    }) { picking = null }
                }
                if (rejectFor == a.id) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = reason, onValueChange = { reason = it },
                        placeholder = { Text("驳回原因（会写入操作记录，成员可复查）", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Row {
                        listOf("证件与本人不符", "非本村户籍", "信息填写不实", "重复申请").forEach { r ->
                            Tag(r, Muted)
                            Spacer(Modifier.width(4.dp))
                            Text("选", fontSize = 10.sp, color = VillageRed,
                                modifier = Modifier.clickable { reason = r })
                            Spacer(Modifier.width(8.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    PrimaryButton("确认驳回", enabled = reason.isNotBlank()) {
                        Demo2.rejectApply(a.id, reason); rejectFor = null
                        msg = "已驳回：${a.name}（原因已写入操作记录）"
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

// ==================== 架构设置 ====================

@Composable
fun OrgEditPage() {
    var renaming by remember { mutableStateOf<Long?>(null) }
    var newName by remember { mutableStateOf("") }
    var addingUnder by remember { mutableStateOf<Long?>(null) }
    var addType by remember { mutableStateOf("小组") }
    var addName by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }

    // 扁平化（带层级）用于逐行展示
    data class Row_(val u: Demo2.Unit, val depth: Int)
    val rows = remember(Demo2.units.size, Demo2.units.toList()) {
        val out = mutableListOf<Row_>()
        fun walk(pid: Long, d: Int) {
            Demo2.units.filter { it.parentId == pid }.forEach { u -> out.add(Row_(u, d)); walk(u.id, d + 1) }
        }
        walk(0L, 0)
        out
    }

    LazyColumn(contentPadding = ListPad()) {
        item {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Caption("先按村里实际情况把结构搭出来，成员注册审核时直接往格子里放。层级可自定：村 → 片区（大队）→ 小组。")
                Spacer(Modifier.height(4.dp))
                Caption("删除有下级或有成员的单位会被拒绝，需先清空。所有调整都会写入操作记录。")
            }
        }
        if (msg != null) item {
            CardBox { Text(msg!!, fontSize = 13.sp, color = if (msg!!.startsWith("已")) Online else Warn) }
        }
        items(rows) { r ->
            val u = r.u
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width((r.depth * 14).dp))
                    Box(Modifier.width(3.dp).height(14.dp).background(unitColor(u.type), RoundedCornerShape(2.dp)))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(u.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.height(2.dp))
                        Caption("${u.type} · ${Demo2.nodeById(u.id)?.note ?: ""}")
                    }
                    Text("改名", fontSize = 11.sp, color = VillageRed,
                        modifier = Modifier.clickable { renaming = u.id; newName = u.name })
                    Spacer(Modifier.width(10.dp))
                    Text("删除", fontSize = 11.sp, color = Warn, modifier = Modifier.clickable {
                        msg = Demo2.deleteUnit(u.id)?.let { "不能删除：$it" } ?: "已删除：${u.name}"
                    })
                }
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("＋ 加下级", fontSize = 11.sp, color = Color(0xFF2F6FB3),
                        modifier = Modifier.clickable {
                            addingUnder = if (addingUnder == u.id) null else u.id
                            addType = when (u.type) { "村" -> "大队"; "大队" -> "小组"; else -> "小组" }
                            addName = ""
                        })
                    Spacer(Modifier.width(12.dp))
                    Caption("下辖 ${Demo2.childrenOf(u.id).size} 个 · 在册 ${Demo2.nodeById(u.id)?.memberIds?.size ?: 0} 人")
                }
                if (renaming == u.id) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    PrimaryButton("保存名称", enabled = newName.isNotBlank() && newName != u.name) {
                        Demo2.renameUnit(u.id, newName.trim()); renaming = null; msg = "已重命名：${newName.trim()}"
                    }
                }
                if (addingUnder == u.id) {
                    Spacer(Modifier.height(8.dp))
                    Row {
                        listOf("大队", "小组").forEach { t ->
                            val on = addType == t
                            Text(
                                t, fontSize = 12.sp,
                                color = if (on) Color.White else Muted,
                                modifier = Modifier.padding(end = 6.dp)
                                    .background(if (on) Color(0xFF2F6FB3) else Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                                    .clickable { addType = t }.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = addName, onValueChange = { addName = it }, singleLine = true,
                        placeholder = { Text(if (addType == "大队") "如：南片" else "如：五组", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Demo2.canAddUnder(u.id)?.let { warn ->
                        Spacer(Modifier.height(4.dp))
                        Text(warn, fontSize = 11.sp, color = Warn, lineHeight = 16.sp)
                    }
                    PrimaryButton("在「${u.name}」下新增$addType",
                        enabled = addName.isNotBlank() && Demo2.canAddUnder(u.id) == null) {
                        Demo2.addUnit(addName.trim(), addType, u.id)
                        msg = "已新增：${addName.trim()}（$addType）"; addingUnder = null; addName = ""
                    }
                }
            }
        }
        item {
            CardBox {
                Text("新增顶级组织", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(4.dp))
                Caption("党支部 / 村委会 / 合作社 / 监委会之外的机构（如老年协会、妇代会、民兵连）")
                Spacer(Modifier.height(6.dp))
                var n by remember { mutableStateOf("") }
                var t by remember { mutableStateOf("合作社") }
                Row {
                    listOf("合作社", "监委会", "村委会", "党支部").forEach { x ->
                        val on = t == x
                        Text(x, fontSize = 12.sp, color = if (on) Color.White else Muted,
                            modifier = Modifier.padding(end = 6.dp)
                                .background(if (on) Color(0xFF2F6FB3) else Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                                .clickable { t = x }.padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = n, onValueChange = { n = it }, singleLine = true,
                    placeholder = { Text("组织名称", fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                PrimaryButton("新增", enabled = n.isNotBlank()) {
                    Demo2.addUnit(n.trim(), t, 0L); msg = "已新增：${n.trim()}"; n = ""
                }
            }
        }
    }
}

// ==================== 调整成员位置 ====================

@Composable
fun MovePage() {
    var q by remember { mutableStateOf("") }
    val picked = remember { mutableStateListOf<Long>() }
    var target by remember { mutableStateOf(0L) }
    var msg by remember { mutableStateOf<String?>(null) }
    val hits = remember(q, Demo2.memberUnit.size) {
        Demo2.members.filter {
            q.isBlank() || it.name.contains(q) || Demo2.groupOf(it).contains(q) || it.phone.contains(q)
        }.take(60)
    }

    LazyColumn(contentPadding = ListPad()) {
        item {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Caption("并组、分户、任职变动、搬去别片住，都在这里改。可多选批量移动。")
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = q, onValueChange = { q = it }, singleLine = true,
                    placeholder = { Text("搜姓名 / 小组 / 手机号", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth())
            }
        }
        if (msg != null) item {
            CardBox { Text(msg!!, fontSize = 13.sp, color = if (msg!!.startsWith("已")) Online else Warn) }
        }
        item {
            CardBox {
                Text("移动目标", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(6.dp))
                val groups = Demo2.units.filter { it.type in GROUP_TYPES }
                groups.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        pair.forEach { u ->
                            val on = target == u.id
                            Box(Modifier.weight(1f).padding(end = 6.dp)
                                .background(if (on) VillageRed else Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                                .clickable { target = u.id }.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center) {
                                Text("${Demo2.unitName(u.parentId)}·${u.name}".trimStart('·'), fontSize = 12.sp,
                                    color = if (on) Color.White else Ink)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(8.dp))
                PrimaryButton(
                    if (target == 0L) "请选择目标小组" else "把选中的 ${picked.size} 人移到 ${Demo2.unitName(target)}",
                    enabled = target != 0L && picked.isNotEmpty()
                ) {
                    picked.forEach { Demo2.moveMember(it, target) }
                    msg = "已移动 ${picked.size} 人 → ${Demo2.unitName(target)}（已写入操作记录）"
                    picked.clear()
                }
            }
        }
        items(hits) { m ->
            val on = picked.contains(m.id)
            Row(Modifier.fillMaxWidth().background(Color.White)
                .clickable { if (on) picked.remove(m.id) else picked.add(m.id) }
                .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (on) "☑" else "☐", fontSize = 15.sp, color = if (on) VillageRed else Muted)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(m.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.width(6.dp))
                        Tag(Demo2.groupOf(m), Muted)
                    }
                    Spacer(Modifier.height(2.dp))
                    Caption("${Demo2.brigadeOf(m)} · ${Demo2.ageOf(m)} 岁 · ${Demo2.phoneOf(m)}")
                }
                Text("调离", fontSize = 11.sp, color = Color(0xFF2F6FB3), modifier = Modifier.clickable {
                    if (target == 0L) msg = "先选一个移动目标小组" else {
                        Demo2.moveMember(m.id, target); msg = "已移动：${m.name} → ${Demo2.unitName(target)}"
                    }
                })
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
