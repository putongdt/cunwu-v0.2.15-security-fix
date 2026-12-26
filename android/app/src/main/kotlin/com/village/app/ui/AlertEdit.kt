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

/** 水电费、停水、断电、天气预警的编辑：谁发公告谁就能改 */
@Composable
fun AlertEditPage() {
    var editId by remember { mutableStateOf<Long?>(null) }
    var type by remember { mutableStateOf("电费") }
    var title by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    var action by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }

    fun reset() { editId = null; adding = false; title = ""; detail = ""; action = ""; type = "电费" }

    LazyColumn(contentPadding = ListPad()) {
        item {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Caption("村务页顶部那一条彩色提示就是这里维护的：催缴电费、停水、断电、天气预警。改完立即在村务页显示，全部写入操作记录。")
                Spacer(Modifier.height(4.dp))
                if (!Demo2.canEditAlerts()) {
                    Text("当前身份没有“发起公告”权限，只能查看", fontSize = 12.sp, color = Warn)
                } else if (!adding && editId == null) {
                    Text("＋ 新增一条提示", fontSize = 13.sp, color = VillageRed, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { adding = true; reset(); adding = true; msg = null })
                }
            }
        }
        if (msg != null) item { CardBox { Text(msg!!, fontSize = 13.sp, color = if (msg!!.startsWith("已")) Online else Warn) } }

        if (adding || editId != null) {
            item {
                CardBox {
                    Text(if (adding) "新增提示" else "修改提示", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.height(8.dp))
                    Row {
                        Demo2.alertTypes.forEach { t ->
                            val on = t == type
                            Text(t, fontSize = 12.sp, color = if (on) Color.White else Muted,
                                modifier = Modifier.padding(end = 6.dp)
                                    .background(if (on) VillageRed else Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                                    .clickable { type = t }.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true,
                        label = { Text("标题（如：计划停水）", fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = detail, onValueChange = { detail = it },
                        label = { Text("内容（时间、范围、注意事项）", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp))
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = action, onValueChange = { action = it }, singleLine = true,
                        label = { Text("右侧按钮文字（如：查看名单 / 已接水）", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Row {
                        Box(Modifier.weight(1f).background(VillageRed, RoundedCornerShape(8.dp))
                            .clickable {
                                if (adding) {
                                    val e = Demo2.addAlert(type, title, detail, action)
                                    msg = e ?: "已新增：$title"; if (e == null) reset()
                                } else {
                                    Demo2.updateAlert(editId!!, type, title, detail, action)
                                    msg = "已修改：$title"; reset()
                                }
                            }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                            Text(if (adding) "发布" else "保存", color = Color.White, fontSize = 13.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f).background(Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                            .clickable { reset() }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                            Text("取消", color = Muted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        items(Demo2.alerts) { a ->
            val c = when (a.type) {
                "停水" -> Color(0xFF2F6FB3); "断电" -> Color(0xFFB8860B)
                "天气" -> Color(0xFF8B5E9E); else -> Warn
            }
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tag(a.type, c)
                    Spacer(Modifier.width(6.dp))
                    Text(a.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink,
                        modifier = Modifier.weight(1f))
                    if (!a.on) Tag("已隐藏", Muted)
                }
                Spacer(Modifier.height(4.dp))
                Caption(a.detail)
                Spacer(Modifier.height(2.dp))
                Caption("按钮：${a.action}")
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("编辑", fontSize = 12.sp, color = VillageRed, modifier = Modifier.clickable {
                        editId = a.id; adding = false
                        type = a.type; title = a.title; detail = a.detail; action = a.action; msg = null
                    })
                    Spacer(Modifier.width(14.dp))
                    Text(if (a.on) "隐藏" else "恢复显示", fontSize = 12.sp, color = Color(0xFF2F6FB3),
                        modifier = Modifier.clickable { Demo2.toggleAlert(a.id) })
                    Spacer(Modifier.weight(1f))
                    Text("删除", fontSize = 12.sp, color = Muted, modifier = Modifier.clickable {
                        msg = Demo2.removeAlert(a.id) ?: "已删除：${a.title}"
                    })
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
