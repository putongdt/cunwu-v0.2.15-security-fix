package com.village.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.village.app.data.Store
import com.village.app.data.VM
import com.village.app.data.int
import com.village.app.data.arr
import com.village.app.data.str
import org.json.JSONObject

/** 首次使用：注册（无密码，提交后等审核） */
@Composable
fun RegisterScreen(vm: VM) {
    var mode by remember { mutableStateOf(0) } // 0 新注册 1 换机迁移
    var nickname by remember { mutableStateOf("") }
    var realName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var social by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var groupId by remember { mutableStateOf(1L) }
    var migratePhone by remember { mutableStateOf("") }
    var migrateCode by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf(Store.baseUrl) }
    var showServer by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Paper).verticalScroll(rememberScrollState())) {
        Box(
            Modifier.fillMaxWidth().background(VillageRed).padding(20.dp)
        ) {
            Column {
                Text("村民议事", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "村里的事，大家商量着办",
                    color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp
                )
            }
        }

        Row(Modifier.fillMaxWidth().padding(16.dp, 14.dp)) {
            TabChip("我是新成员", mode == 0) { mode = 0 }
            Spacer(Modifier.width(10.dp))
            TabChip("换手机了", mode == 1) { mode = 1 }
        }

        if (mode == 0) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Field(nickname, { nickname = it }, "昵称（对外显示）")
                Field(realName, { realName = it }, "真实姓名（仅审核员可见）")
                Field(phone, { phone = it }, "手机号（用于登录与审核联系）")
                Field(year, { year = it }, "出生年份，如 1968")
                Field(social, { social = it }, "微信/抖音等社交账号（选填）")
                Field(email, { email = it }, "邮箱（选填）")

                Spacer(Modifier.height(10.dp))
                Text("所属村民小组", fontSize = 13.sp, color = Muted)
                Spacer(Modifier.height(6.dp))
                val groups = remember { mutableListOf<Pair<Long, String>>() }
                if (groups.isEmpty()) (1L..4L).forEach { groups.add(it to "${"一二三四"[(it - 1).toInt()]}组") }
                Row {
                    groups.forEach { (id, name) ->
                        TabChip(name, groupId == id) { groupId = id }
                        Spacer(Modifier.width(8.dp))
                    }
                }

                Spacer(Modifier.height(18.dp))
                PrimaryButton(if (vm.busy) "提交中…" else "提交注册申请", enabled = !vm.busy) {
                    val y = year.toIntOrNull() ?: 0
                    vm.register(nickname, realName, phone, y, 0, groupId, social, email)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "提交后由村内审核员当面或电话核实，通过后即可进入。不设密码，长期保持登录。",
                    fontSize = 12.sp, color = Muted
                )
            }
        } else {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("在旧手机上打开「我的 → 换机迁移码」，生成 6 位数字后在此输入。",
                    fontSize = 13.sp, color = Muted)
                Spacer(Modifier.height(10.dp))
                Field(migratePhone, { migratePhone = it }, "手机号")
                Field(migrateCode, { migrateCode = it }, "6 位迁移码")
                Spacer(Modifier.height(16.dp))
                PrimaryButton(if (vm.busy) "验证中…" else "迁移到本机", enabled = !vm.busy) {
                    vm.migrate(migratePhone, migrateCode)
                }
                Spacer(Modifier.height(8.dp))
                Text("旧手机将自动退出，以后只在本机登录。", fontSize = 12.sp, color = Muted)
            }
        }

        Spacer(Modifier.height(24.dp))
        Box(Modifier.fillMaxWidth().padding(16.dp)) {
            Column {
                Text(
                    "服务器：${Store.baseUrl}",
                    fontSize = 12.sp, color = Muted,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                TabChip("修改服务器地址", false) { showServer = !showServer }
                if (showServer) {
                    Spacer(Modifier.height(8.dp))
                    Field(serverUrl, { serverUrl = it }, "如 http://192.168.1.10:8080")
                    PrimaryButton("保存") { vm.setServer(serverUrl) }
                }
            }
        }
    }
}

@Composable
fun TabChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
            .background(if (selected) VillageRed else Color(0xFFEFE9E1))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(text, color = if (selected) Color.White else Ink, fontSize = 13.sp)
    }
}

/** 等待审核 */
@Composable
fun PendingScreen(vm: VM) {
    Column(
        Modifier.fillMaxSize().background(Paper).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("已提交，等待审核", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(10.dp))
        Text(vm.pendingMsg, fontSize = 14.sp, color = Muted)
        Spacer(Modifier.height(24.dp))
        Row {
            TabChip("重新提交", false) { vm.resetToRegister() }
            Spacer(Modifier.width(10.dp))
            TabChip("刷新状态", false) { vm.startPolling() }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "页面会自动刷新；审核通过后直接进入首页。",
            fontSize = 12.sp, color = Muted
        )
    }
}
