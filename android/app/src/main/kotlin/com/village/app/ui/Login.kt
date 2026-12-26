package com.village.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.village.app.data.Demo2

/** 演示包入口：先到登录页（村民演示登录 / 管理员登录），进去后才是主界面 */
@Composable
fun DemoGate() {
    var entered by remember { mutableStateOf(false) }
    if (!entered) {
        LoginPage(
            onMember = { Demo2.meId = 1001L; entered = true },
            onAdmin = { entered = true }
        )
    } else if (Demo2.mustChangePass) {
        ChangePassPage()
    } else {
        ShellScreen()
    }
}

@Composable
fun LoginPage(onMember: () -> Unit, onAdmin: () -> Unit) {
    var adminOpen by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var pwd by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().background(Paper).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(70.dp))
        Text("村民议事", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = VillageRed)
        Spacer(Modifier.height(6.dp))
        Text("村级自治协作 · 协商性意见收集", fontSize = 12.sp, color = Muted)
        Spacer(Modifier.height(4.dp))
        Text("表决与议事不构成村民会议决议，不具行政效力", fontSize = 11.sp, color = Muted, lineHeight = 16.sp)

        Spacer(Modifier.height(30.dp))
        CardBox {
            Text("村民登录", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(4.dp))
            Caption("无需密码：本人手机提交注册 → 村干部人工核验 → 审核人把成员放进组织架构后即可登录。换手机或重装需重新核验。")
            Spacer(Modifier.height(10.dp))
            PrimaryButton("以村民身份进入（演示：张建国）") { onMember() }
        }

        Spacer(Modifier.height(12.dp))
        CardBox {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("管理员登录", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.height(3.dp))
                    Caption("三位超级管理员之一，用预设名称与密码进入")
                }
                Text(if (adminOpen) "收起" else "登录", fontSize = 13.sp, color = VillageRed,
                    modifier = Modifier.clickable { adminOpen = !adminOpen; err = null })
            }
            if (adminOpen) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name, onValueChange = { name = it; err = null }, singleLine = true,
                    label = { Text("名称", fontSize = 12.sp) },
                    placeholder = { Text("预设的超管名称", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pwd, onValueChange = { pwd = it; err = null }, singleLine = true,
                    label = { Text("密码", fontSize = 12.sp) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Demo2.admins.forEach { a ->
                        Text(a.name, fontSize = 11.sp, color = Color(0xFF2F6FB3),
                            modifier = Modifier.background(Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                                .clickable { name = a.name; pwd = a.pass; err = null }
                                .padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("演示密码：" + Demo2.admins.joinToString(" / ") { "${it.name} ${it.pass}" }, fontSize = 11.sp, color = Muted)
                if (err != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(err!!, fontSize = 12.sp, color = Warn)
                }
                Spacer(Modifier.height(10.dp))
                PrimaryButton("以超级管理员身份进入", enabled = name.isNotBlank() && pwd.isNotBlank()) {
                    val e = Demo2.loginAdmin(name, pwd)
                    if (e == null) onAdmin() else err = e
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        CardBox {
            Text("三位超级管理员", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(6.dp))
            Demo2.admins.forEach { a ->
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(a.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.width(6.dp))
                        Tag(a.post.substringAfter("·").ifBlank { a.post }, Muted)
                        Spacer(Modifier.weight(1f))
                        Caption("密码 ${a.pass}")
                    }
                    Caption(a.note)
                }
            }
            Spacer(Modifier.height(6.dp))
            Caption("超管之间互相制约：实名、年龄变更须另一名超管同意；删除成员须村两委全体同意；操作记录不得删除。")
        }

        Spacer(Modifier.height(40.dp))
        Text("演示版：数据均为模拟，不连接服务器", fontSize = 10.sp, color = Muted,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(30.dp))
    }
}

/** 首次以管理员身份进入：必须先改掉初始密码（双人重置由另两名超管在「言论/说明」中执行） */
@Composable
fun ChangePassPage() {
    val a = Demo2.currentAdmin
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(Paper).verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(70.dp))
        Text("先改密码", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = VillageRed)
        Spacer(Modifier.height(6.dp))
        Caption("你是第一次以管理员身份登录，${a?.name ?: ""}。初始密码写在登录页上，谁都看得到，必须换成只有你知道的。")
        Spacer(Modifier.height(16.dp))
        CardBox {
            OutlinedTextField(value = p1, onValueChange = { p1 = it; err = null }, singleLine = true,
                label = { Text("新密码", fontSize = 12.sp) },
                placeholder = { Text("至少 8 位，字母 + 数字", fontSize = 12.sp) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = p2, onValueChange = { p2 = it; err = null }, singleLine = true,
                label = { Text("再输一次", fontSize = 12.sp) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth())
            if (err != null) {
                Spacer(Modifier.height(6.dp))
                Text(err!!, fontSize = 12.sp, color = Warn)
            }
            Spacer(Modifier.height(10.dp))
            PrimaryButton("改好，进入", enabled = p1.isNotBlank() && p2.isNotBlank()) {
                if (p1 != p2) { err = "两次输入不一致"; return@PrimaryButton }
                val e = Demo2.changeAdminPass(p1)
                err = e
            }
        }
        Spacer(Modifier.height(12.dp))
        CardBox {
            Text("忘了怎么办", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(4.dp))
            Caption("由另外两名超管联合重置：两人同时在场，一人发起、一人确认，重置后本人下次登录须再改。单人不能重置自己的密码。")
        }
        Spacer(Modifier.height(20.dp))
    }
}
