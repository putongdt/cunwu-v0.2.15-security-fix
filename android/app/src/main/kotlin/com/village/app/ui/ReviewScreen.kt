package com.village.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.village.app.data.VM
import com.village.app.data.int
import com.village.app.data.long
import com.village.app.data.str
import org.json.JSONObject

/** 审核员：待审核成员 + 待激活设备。所有动作在服务端留痕（谁审的、何时）。 */
@Composable
fun ReviewScreen(vm: VM) {
    LaunchedEffect(Unit) { vm.loadReview() }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
            item {
                Text("待审核成员（${vm.pendingMembers.size}）",
                    fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 8.dp))
            }
            if (vm.pendingMembers.isEmpty()) {
                item { Caption("暂无待审核成员") }
            }
            items(vm.pendingMembers) { m -> MemberCard(vm, m) }

            item {
                Spacer(Modifier.height(16.dp))
                Text("换机/重装待激活（${vm.pendingDevices.size}）",
                    fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 8.dp))
            }
            if (vm.pendingDevices.isEmpty()) {
                item { Caption("暂无待激活设备") }
            }
            items(vm.pendingDevices) { d -> DeviceCard(vm, d) }
        }
    }
}

@Composable
private fun MemberCard(vm: VM, m: JSONObject) {
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(m.str("realName"), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.width(8.dp))
            Tag(m.str("groupName"))
            Spacer(Modifier.weight(1f))
            Caption("${m.int("age")} 岁")
        }
        Spacer(Modifier.height(6.dp))
        Caption("昵称：${m.str("nickname")} · 手机：${m.str("phoneMasked")}")
        if (m.str("socialAccount").isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Caption("社交账号：${m.str("socialAccount")}")
        }
        Spacer(Modifier.height(10.dp))
        Row {
            Box(
                Modifier.background(VillageRed, RoundedCornerShape(8.dp))
                    .clickable { vm.approve(m.long("id")) }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) { Text("当面核实·通过", color = Color.White, fontSize = 13.sp) }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.background(Color(0xFFEFE9E1), RoundedCornerShape(8.dp))
                    .clickable { vm.reject(m.long("id"), "信息与户籍不符") }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) { Text("驳回", color = Ink, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun DeviceCard(vm: VM, d: JSONObject) {
    CardBox {
        Text("${d.str("realName")} 申请新设备登录",
            fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(6.dp))
        Caption("${d.str("groupName")} · 设备：${d.str("deviceName")}")
        Spacer(Modifier.height(4.dp))
        Caption("手机：${d.str("phoneMasked")}")
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.background(VillageRed, RoundedCornerShape(8.dp))
                .clickable { vm.activateDevice(d.str("deviceId")) }
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) { Text("确认是本村村民·激活", color = Color.White, fontSize = 13.sp) }
    }
}
