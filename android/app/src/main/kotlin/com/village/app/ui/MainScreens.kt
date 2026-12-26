package com.village.app.ui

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.village.app.data.VM
import com.village.app.data.bool
import com.village.app.data.int
import com.village.app.data.long
import com.village.app.data.str
import org.json.JSONObject

private val TABS = listOf("公告", "议事", "消息", "我的")

@Composable
fun MainScreen(vm: VM) {
    var tab by remember { mutableStateOf(0) }
    var showReview by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Paper)) {
        val subtitle = when {
            vm.noticeDetail != null -> "公告详情"
            vm.agendaDetail != null -> "议题"
            vm.currentChannelId != 0L -> "群聊"
            showReview -> "审核"
            else -> TABS[tab]
        }
        StatusBar(title = "村民议事 · $subtitle", offline = vm.offline) {
            if (vm.noticeDetail != null || vm.agendaDetail != null ||
                vm.currentChannelId != 0L || showReview
            ) {
                Text("返回", color = Color.White, fontSize = 14.sp,
                    modifier = Modifier.clickable {
                        showReview = false
                        vm.back()
                    })
            }
        }

        Box(Modifier.weight(1f)) {
            when {
                vm.noticeDetail != null -> NoticeDetail(vm, vm.noticeDetail!!)
                vm.agendaDetail != null -> AgendaDetail(vm, vm.agendaDetail!!)
                vm.currentChannelId != 0L -> ChatScreen(vm)
                showReview -> ReviewScreen(vm)
                tab == 0 -> NoticeList(vm)
                tab == 1 -> AgendaList(vm)
                tab == 2 -> ChannelList(vm)
                else -> MineScreen(vm) { showReview = true }
            }
        }

        BottomTabs(tab) { tab = it; showReview = false; vm.back() }
    }
}

@Composable
private fun BottomTabs(current: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color.White).safeBottom().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        TABS.forEachIndexed { i, name ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onSelect(i) }.padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Text(
                    name,
                    fontSize = 14.sp,
                    fontWeight = if (current == i) FontWeight.Bold else FontWeight.Normal,
                    color = if (current == i) VillageRed else Muted
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier.width(16.dp).height(2.dp).background(
                        if (current == i) VillageRed else Color.Transparent,
                        RoundedCornerShape(1.dp)
                    )
                )
            }
        }
    }
}

// ---------------- 公告 ----------------

@Composable
private fun NoticeList(vm: VM) {
    if (vm.notices.isEmpty()) {
        Empty("暂无公告")
        return
    }
    LazyColumn(contentPadding = ListPad()) {
        items(vm.notices) { n ->
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (n.str("level") == "IMPORTANT") { Tag("重要"); Spacer(Modifier.width(6.dp)) }
                    Text(n.str("title"), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink,
                        modifier = Modifier.weight(1f))
                    if (!n.bool("read")) Tag("未读", Warn)
                }
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tag(n.str("org"), Muted)
                    Spacer(Modifier.width(6.dp))
                    Caption(n.str("publishedAt").take(16))
                }
                Spacer(Modifier.height(6.dp))
                Caption(n.str("summary"))
                Spacer(Modifier.height(8.dp))
                Row {
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.weight(1f))
                    Text("查看", fontSize = 13.sp, color = VillageRed,
                        modifier = Modifier.clickable { vm.openNotice(n.long("id")) })
                }
            }
        }
    }
}

@Composable
private fun NoticeDetail(vm: VM, n: JSONObject) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(n.str("title"), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(n.str("org"), VillageRed)
            Spacer(Modifier.width(10.dp))
            Caption(n.str("publishedAt").take(16))
            Spacer(Modifier.width(10.dp))
            if (n.bool("needReceipt")) Tag("需回执", Warn)
        }
        Spacer(Modifier.height(14.dp))
        Body(n.str("content"))
        Spacer(Modifier.height(20.dp))
        CardBox {
            Row {
                Caption("已读人数")
                Spacer(Modifier.weight(1f))
                Text("${n.int("readCount")} 人", fontSize = 14.sp, color = VillageRed,
                    fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ---------------- 议事 ----------------

@Composable
private fun AgendaList(vm: VM) {
    if (vm.agendas.isEmpty()) { Empty("暂无议题"); return }
    LazyColumn(contentPadding = ListPad()) {
        items(vm.agendas) { a ->
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(a.str("title"), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        color = Ink, modifier = Modifier.weight(1f))
                    if (a.str("status") == "OPEN") Tag("进行中", Online) else Tag("已结束", Muted)
                }
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tag(a.str("org"), VillageRed)
                    Spacer(Modifier.width(6.dp))
                    Text(a.str("scopeText"), fontSize = 11.sp, color = Muted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(6.dp))
                Caption(a.str("summary"))
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Caption("${a.int("votes")} 人表达意见")
                    Spacer(Modifier.weight(1f))
                    if (a.bool("voted")) Tag("已表达") else Tag("待表达", Warn)
                    Spacer(Modifier.width(10.dp))
                    Text("进入", fontSize = 13.sp, color = VillageRed,
                        modifier = Modifier.clickable { vm.openAgenda(a.long("id")) })
                }
            }
        }
    }
}

@Composable
private fun AgendaDetail(vm: VM, a: JSONObject) {
    val open = a.str("status") == "OPEN"
    val voted = a.bool("voted")
    val canVote = a.bool("canVote")
    var selected by remember { mutableStateOf(0L) }
    val options = a.optJSONArray("options")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(a.str("title"), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(8.dp))
        Row {
            Caption("截止 " + a.str("endAt").take(16))
            Spacer(Modifier.width(10.dp))
            if (open) Tag("进行中", Online) else Tag("已结束", Muted)
        }
        Spacer(Modifier.height(12.dp))
        CardBox {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption("归属组织")
                Spacer(Modifier.weight(1f))
                Text(a.str("org"), fontSize = 13.sp, color = Ink, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption("谁有权表决")
                Spacer(Modifier.weight(1f))
                Text(a.str("scopeText"), fontSize = 13.sp, color = Ink)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption("有权人数（分母）")
                Spacer(Modifier.weight(1f))
                Text("${a.int("activeMembers")} 人", fontSize = 13.sp, color = Ink)
            }
        }

        Spacer(Modifier.height(14.dp))
        Body(a.str("content"))

        Spacer(Modifier.height(18.dp))
        Text("意见选项", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))

        if (options != null) {
            for (i in 0 until options.length()) {
                val o = options.optJSONObject(i) ?: continue
                val picked = selected == o.long("id")
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .background(if (picked) VillageRed.copy(alpha = 0.10f) else Color.White,
                            RoundedCornerShape(10.dp))
                        .clickable(enabled = open && !voted && canVote) { selected = o.long("id") }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        (if (picked) "● " else "○ ") + o.str("label"),
                        fontSize = 14.sp, color = Ink, modifier = Modifier.weight(1f)
                    )
                    if (voted || !open) {
                        Text("${o.int("count")} 票 · ${o.str("percent")}",
                            fontSize = 12.sp, color = Muted)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        if (!canVote) {
            CardBox {
                Text("你不在本次表决范围内", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Warn)
                Spacer(Modifier.height(5.dp))
                Text(
                    "本议题属「${a.str("org")}」，仅${a.str("scopeText")}可表达意见。" +
                        "这是按组织章程划分的表决权池——集体资产事项的基数不是全村人口，" +
                        "用全村人数算参与率会得出错误结论。",
                    fontSize = 12.sp, color = Muted, lineHeight = 18.sp
                )
            }
        } else if (open && !voted) {
            PrimaryButton("提交我的意见", enabled = selected > 0) {
                vm.vote(a.long("id"), selected)
            }
        } else if (voted) {
            CardBox {
                Text("你已表达过意见，不能重复提交。", fontSize = 13.sp, color = Online)
            }
        }

        Spacer(Modifier.height(16.dp))
        CardBox {
            Row {
                Caption("参与情况")
                Spacer(Modifier.weight(1f))
                Text(
                    "${a.int("totalVotes")}/${a.int("activeMembers")} 人 · ${a.str("participationRate")}",
                    fontSize = 13.sp, color = VillageRed
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().background(Warn.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                .padding(12.dp)
        ) {
            Text(a.str("disclaimer"), fontSize = 12.sp, color = Color(0xFF9A6A1E), lineHeight = 18.sp)
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ---------------- 消息 ----------------

@Composable
private fun ChannelList(vm: VM) {
    if (vm.channels.isEmpty()) { Empty("暂无可用群聊"); return }
    LazyColumn(contentPadding = ListPad()) {
        items(vm.channels) { c ->
            Row(
                Modifier.fillMaxWidth().background(Color.White).padding(16.dp)
                    .clickable { vm.openChannel(c.long("id")) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(c.str("name"), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.height(3.dp))
                    Caption(if (c.str("type") == "VILLAGE") "全村可见" else "本组可见")
                }
                Text("›", fontSize = 20.sp, color = Muted)
            }
            Divider8()
        }
    }
}

@Composable
private fun ChatScreen(vm: VM) {
    var input by remember { mutableStateOf("") }
    val state = rememberLazyListState()

    LaunchedEffect(vm.messages.size) {
        if (vm.messages.isNotEmpty()) state.animateScrollToItem(vm.messages.size - 1)
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = state,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)
        ) {
            items(vm.messages) { m ->
                val mine = m.long("senderId") == vm.me?.long("id")
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                ) {
                    Box(
                        Modifier.background(
                            if (mine) VillageRed else Color.White,
                            RoundedCornerShape(10.dp)
                        ).padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            m.str("content"),
                            fontSize = 14.sp,
                            color = if (mine) Color.White else Ink
                        )
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(Color.White)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input, onValueChange = { input = it },
                placeholder = { Text("说点什么…", fontSize = 13.sp) },
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.background(VillageRed, RoundedCornerShape(8.dp))
                    .clickable {
                        vm.sendMessage(input); input = ""; vm.openChannel(vm.currentChannelId)
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) { Text("发送", color = Color.White, fontSize = 14.sp) }
        }
    }
}

// ---------------- 我的 ----------------

@Composable
private fun MineScreen(vm: VM, onReview: () -> Unit) {
    val me = vm.me
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        CardBox {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.width(48.dp).height(48.dp)
                        .background(VillageRed.copy(alpha = 0.12f), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) { Text(me?.str("nickname")?.take(1) ?: "村", color = VillageRed, fontSize = 18.sp) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(me?.str("nickname") ?: "", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Caption("${me?.int("age") ?: 0} 岁 · ${me?.str("phoneMasked") ?: ""}")
                }
            }
            Spacer(Modifier.height(10.dp))
            Divider8()
            Spacer(Modifier.height(8.dp))
            Row {
                Caption("实名状态")
                Spacer(Modifier.weight(1f))
                Tag("已核验", Online)
            }
            if (me?.bool("isAuditor") == true) {
                Spacer(Modifier.height(6.dp))
                Row {
                    Caption("审核权限")
                    Spacer(Modifier.weight(1f))
                    Tag(
                        if (me?.str("auditorScope") == "ALL") "全村"
                        else "仅 " + me?.str("auditorGroups").orEmpty(),
                        VillageRed
                    )
                }
            }
        }

        val posts = me?.optJSONArray("postList")
        if (posts != null && posts.length() > 0) {
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("我的任职", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Tag("${posts.length()} 个组织", VillageRed)
                }
                Spacer(Modifier.height(4.dp))
                Caption("同一人可在多个组织任职（交叉任职），各职务权限相互独立")
                Spacer(Modifier.height(8.dp))
                for (i in 0 until posts.length()) {
                    val o = posts.optJSONObject(i) ?: continue
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(o.str("org"), fontSize = 13.sp, color = Ink, modifier = Modifier.weight(1f))
                        Tag(o.str("post"), Muted)
                    }
                }
                if (me?.bool("isShareholder") == true) {
                    Spacer(Modifier.height(8.dp))
                    Divider8()
                    Spacer(Modifier.height(8.dp))
                    Row {
                        Caption("合作社持股")
                        Spacer(Modifier.weight(1f))
                        Text("${me?.int("shareCount")} 股 · 有资产表决权", fontSize = 12.sp, color = Online)
                    }
                }
            }
        }

        if (me?.bool("isAuditor") == true) {
            CardBox {
                Row(
                    Modifier.fillMaxWidth().clickable { onReview() },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("成员审核", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(3.dp))
                        Caption("审核新成员注册与换机申请")
                    }
                    Text("›", fontSize = 20.sp, color = Muted)
                }
            }
        }

        CardBox {
            Column {
                Text("换机迁移码", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Caption("换手机或重装时，在旧机生成 6 位码，新机输入即可，无需重新审核。")
                Spacer(Modifier.height(10.dp))
                if (vm.migrateCode == null) {
                    TabChip("生成迁移码", false) { vm.genMigrateCode() }
                } else {
                    Text(vm.migrateCode!!, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                        color = VillageRed)
                    Spacer(Modifier.height(4.dp))
                    Caption("10 分钟内有效，仅可使用一次")
                }
            }
        }

        CardBox {
            Column {
                Text("服务器", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Caption(com.village.app.data.Store.baseUrl)
                Spacer(Modifier.height(8.dp))
                Caption("在线人数：${vm.onlineCount}")
            }
        }

        Spacer(Modifier.height(16.dp))
        TabChip("退出登录（本机将解绑）", false) { vm.logout() }
        Spacer(Modifier.height(30.dp))
    }
}
