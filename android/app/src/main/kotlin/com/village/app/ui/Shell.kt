package com.village.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.village.app.data.Demo2
import com.village.app.data.Sessions

private val TABS2 = listOf("村务", "架构", "消息", "我的")

/** v0.2 演示外壳：村务合并栏目 / 组织架构 / 消息与群发 / 我的 */
@Composable
fun ShellScreen() {
    var tab by remember { mutableStateOf(0) }
    var feed by remember { mutableStateOf<Demo2.Feed?>(null) }
    var member by remember { mutableStateOf<Demo2.M?>(null) }
    var chatId by remember { mutableStateOf<Long?>(null) }
    var broadcast by remember { mutableStateOf(false) }
    var node by remember { mutableStateOf<Demo2.Node?>(null) }
    var page by remember { mutableStateOf<String?>(null) }
    var quitVersion by remember { mutableStateOf(0) }

    val deep = feed != null || member != null || chatId != null || broadcast || node != null || page != null
    BackHandler(enabled = deep) {
        if (page != null) page = null
        else { feed = null; node = null; member = null; chatId = null; broadcast = false }
    }
    val sub = when {
        page == "perms" -> "权限管理"
        page == "audit" -> "操作记录"
        page == "chatadmin" -> "聊天记录管理"
        page == "files" -> "文件与记录"
        page == "review" -> "注册审核"
        page == "orgedit" -> "组织架构设置"
        page == "move" -> "调整成员位置"
        page == "committee" -> "村级职务与小组权限"
        page == "posts" -> "职务与任职"
        page == "roleperm" -> "按职务授权"
        page == "profile" -> "我的资料"
        page == "approval" -> "实名与年龄变更"
        page == "idea" -> "意见箱"
        page == "server" -> "服务器与存储"
        page == "alerts" -> "水电与天气提示"
        page == "doc_member" -> "使用说明 · 成员版"
        page == "doc_admin" -> "使用说明 · 管理员版"
        page == "moderation" -> "言论管理"
        feed != null -> "详情"
        node != null -> node!!.name
        member != null -> member!!.name
        chatId != null -> Sessions.byId(chatId ?: 0L)?.name ?: "聊天"
        broadcast -> "群发"
        else -> TABS2[tab]
    }

    Column(Modifier.fillMaxSize().background(Paper)) {
        StatusBar("村民议事 · $sub", offline = false) {
            if (deep) Text("返回", color = Color.White, fontSize = 14.sp,
                modifier = Modifier.clickable {
                    feed = null; node = null; member = null; chatId = null; broadcast = false
                })
        }

        Box(Modifier.weight(1f)) {
            when {
                page == "perms" -> PermissionsPage()
                page == "audit" -> AuditPage()
                page == "chatadmin" -> ChatAdminPage(chatId ?: 1L)
                page == "files" -> FilesPage()
                page == "review" -> ReviewPage()
                page == "orgedit" -> OrgEditPage()
                page == "move" -> MovePage()
                page == "committee" -> CommitteePage()
                page == "posts" -> PostsPage()
                page == "roleperm" -> RolePermPage()
                page == "profile" -> ProfilePage()
                page == "approval" -> ApprovalPage()
                page == "idea" -> IdeaBoxPage()
                page == "server" -> ServerPage()
                page == "alerts" -> AlertEditPage()
                page == "doc_member" -> DocPage(false)
                page == "doc_admin" -> DocPage(true)
                page == "moderation" -> ModerationPage(onBack = { page = null })
                feed != null -> FeedDetail(feed!!) { feed = null }
                node != null -> NodePage(node!!) { m -> member = m }
                chatId != null -> ChatPage(chatId!!, onAdmin = { page = "chatadmin" }, onExit = { chatId = null })
                member != null -> MemberPage(member!!) { chatId = it; member = null }
                broadcast -> BroadcastPage { broadcast = false }
                tab == 0 -> VillageTab(onOpen = { feed = it }, onBroadcast = { broadcast = true },
                    onIdea = { page = "idea" }, onAlerts = { page = "alerts" })
                tab == 1 -> OrgTab(onNode = { node = it }, onEdit = { page = "orgedit" },
                    onReview = { page = "review" }, onMove = { page = "move" },
                    onCommittee = { page = "committee" })
                tab == 2 -> MsgTab(onChat = { chatId = it }, onBroadcast = { broadcast = true })
                else -> MineTab { page = it }
            }
        }

        if (!deep) TabBar(tab) { tab = it }
    }
}

@Composable
private fun TabBar(cur: Int, onSel: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Color.White).safeBottom().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly) {
        TABS2.forEachIndexed { i, n ->
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onSel(i) }.padding(horizontal = 12.dp, vertical = 4.dp)) {
                Text(n, fontSize = 14.sp,
                    fontWeight = if (cur == i) FontWeight.Bold else FontWeight.Normal,
                    color = if (cur == i) VillageRed else Muted)
                Spacer(Modifier.height(3.dp))
                Box(Modifier.width(16.dp).height(2.dp).background(
                    if (cur == i) VillageRed else Color.Transparent, RoundedCornerShape(1.dp)))
            }
        }
    }
}

private fun catColor(c: String) = when (c) {
    "公告" -> VillageRed
    "议事" -> Color(0xFF2F6FB3)
    "红白事" -> Color(0xFF8B5E9E)
    else -> Color(0xFF2E9E5B)
}

// ==================== 村务（公告+议事+红白事+公开 合并） ====================

@Composable
private fun VillageTab(
    onOpen: (Demo2.Feed) -> Unit,
    onBroadcast: () -> Unit,
    onIdea: () -> Unit = {},
    onAlerts: () -> Unit = {}
) {
    var cat by remember { mutableStateOf("全部") }
    var level by remember { mutableStateOf("全部") }
    val cats = listOf("全部", "公告", "议事", "红白事", "公开", "意见箱")
    val levels = listOf("全部", "全村", "小组")

    val list = Demo2.feed.filter {
        (cat == "全部" || it.cat == cat) && (level == "全部" || it.level == level)
    }

    LazyColumn(contentPadding = ListPad()) {
        item {
            DateBar()
            Spacer(Modifier.height(4.dp))
            // 紧凑提示条：一行放完，不占版面
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Demo2.alerts.filter { it.on }.forEach { a ->
                    val c = when (a.type) {
                        "停水" -> Color(0xFF2F6FB3); "断电" -> Color(0xFFB8860B)
                        "天气" -> Color(0xFF8B5E9E); else -> Warn
                    }
                    Row(
                        Modifier.padding(end = 6.dp)
                            .background(c.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .clickable { onAlerts() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when (a.type) { "电费" -> "⚡"; "停水" -> "💧"; "断电" -> "🔌"; else -> "❄" },
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(a.title, fontSize = 11.sp, color = c, fontWeight = FontWeight.Bold)
                    }
                }
                if (Demo2.canEditAlerts()) {
                    Row(
                        Modifier.background(Ink.copy(alpha = 0.06f), RoundedCornerShape(8.dp))
                            .clickable { onAlerts() }.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) { Text("编辑提示", fontSize = 11.sp, color = Ink) }
                }
            }

            // 分类筛选
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                cats.forEach { c ->
                    val on = c == cat
                    Box(Modifier.padding(end = 6.dp).background(
                        if (on) catColor(c).copy(alpha = 0.14f) else Color.White, RoundedCornerShape(8.dp))
                        .clickable { if (c == "意见箱") onIdea() else cat = c }
                        .padding(horizontal = 10.dp, vertical = 5.dp)) {
                        Text(if (c == "全部") c else c, fontSize = 12.sp,
                            color = if (on) catColor(c) else Muted,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                levels.forEach { l ->
                    val on = l == level
                    Box(Modifier.padding(end = 6.dp).background(
                        if (on) Ink.copy(alpha = 0.08f) else Color.White, RoundedCornerShape(6.dp))
                        .border(1.dp, if (on) Ink.copy(alpha = 0.25f) else Color(0xFFE6DFD6), RoundedCornerShape(6.dp))
                        .clickable { level = l }.padding(horizontal = 9.dp, vertical = 3.dp)) {
                        Text(if (l == "全部") "全部级别" else l, fontSize = 11.sp,
                            color = if (on) Ink else Muted)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("发起", fontSize = 12.sp, color = VillageRed,
                    modifier = Modifier.clickable { onBroadcast() }.padding(4.dp))
            }
            Spacer(Modifier.height(4.dp))
        }

        items(list) { f -> FeedCard(f) { onOpen(f) } }
    }
}

@Composable
private fun FeedCard(f: Demo2.Feed, onClick: () -> Unit) {
    CardBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(f.cat, catColor(f.cat))
            Spacer(Modifier.width(6.dp))
            Tag(if (f.level == "全村") "全村" else f.target,
                if (f.level == "全村") VillageRed else Muted)
            Spacer(Modifier.weight(1f))
            if (f.withdrawn) Tag("已撤回", Muted)
            else if (f.mine) Tag("我发起", Online)
        }
        Spacer(Modifier.height(6.dp))
        // 点标题直接进入
        Text(f.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink,
            modifier = Modifier.clickable { onClick() })
        Spacer(Modifier.height(5.dp))
        Caption(f.summary)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caption("${f.org} · ${f.at}")
            Spacer(Modifier.weight(1f))
            if (f.attach.isNotEmpty()) { Tag(attachLabel(f.attach), Muted); Spacer(Modifier.width(6.dp)) }
            if (f.cat == "议事") {
                Text("${f.votes}/${f.pool} 人", fontSize = 11.sp, color = catColor("议事"))
                Spacer(Modifier.width(8.dp))
            }
            Text("›", fontSize = 17.sp, color = Muted)
        }
    }
}

private fun attachLabel(t: String) = when (t) {
    "表格" -> "表格"; "图片" -> "图片"; "视频" -> "视频"; "音频" -> "音频"; else -> "文件"
}

@Composable
private fun FeedDetail(f: Demo2.Feed, onBack: () -> Unit) {
    var withdrawn by remember { mutableStateOf(f.withdrawn) }
    var opinion by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(0L) }
    val extra = remember { mutableStateListOf<Demo2.Opinion>() }
    val base = Demo2.opinions[f.id] ?: emptyList()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(f.cat, catColor(f.cat)); Spacer(Modifier.width(6.dp)); Tag(f.org, Muted)
            Spacer(Modifier.width(6.dp)); Tag(if (f.level == "全村") "全村" else f.target, VillageRed)
        }
        Spacer(Modifier.height(8.dp))
        Text(f.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(6.dp))
        Caption("${f.org} 发起 · ${f.at}${if (f.endAt.isNotEmpty()) " · 截止 ${f.endAt}" else ""}")

        if (f.urgent.isNotEmpty() && f.urgent != "无") {
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().background(Warn.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                .padding(12.dp)) {
                Text(urgentText(f.urgent), fontSize = 12.sp, color = Color(0xFF8A5A16), lineHeight = 18.sp)
            }
        }

        Spacer(Modifier.height(12.dp))
        Body(f.summary)
        Spacer(Modifier.height(10.dp))
        Body(demoBody(f))

        if (f.attach.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("附件", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row {
                listOf("表格", "图片", "视频", "音频", "文件").forEachIndexed { i, t ->
                    if (t == f.attach) Box(
                        Modifier.background(Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text("$t 1 个", fontSize = 12.sp, color = Ink)
                    }
                    Spacer(Modifier.width(6.dp))
                }
            }
        }

        if (f.cat == "议事") {
            Spacer(Modifier.height(16.dp))
            CardBox {
                Row { Caption("归属组织"); Spacer(Modifier.weight(1f))
                    Text(f.org, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(5.dp))
                Row { Caption("谁有权表决"); Spacer(Modifier.weight(1f))
                    Text(f.scopeText, fontSize = 13.sp) }
                Spacer(Modifier.height(5.dp))
                Row { Caption("有权人数（分母）"); Spacer(Modifier.weight(1f))
                    Text("${f.pool} 人", fontSize = 13.sp) }
            }

            Spacer(Modifier.height(12.dp))
            Text("意见选项", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            val opts = when (f.id) {
                3L -> listOf("同意安装", "不同意", "先装一半看看效果")
                4L -> listOf("同意发包", "不同意", "提高底价后再议")
                else -> listOf("同意", "不同意", "需要再议")
            }
            opts.forEachIndexed { i, o ->
                val on = picked == (i + 1).toLong()
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    .background(if (on) catColor("议事").copy(alpha = 0.10f) else Color.White,
                        RoundedCornerShape(10.dp))
                    .clickable(enabled = !withdrawn && f.canVote) { picked = (i + 1).toLong() }
                    .padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text((if (on) "● " else "○ ") + o, fontSize = 14.sp,
                        modifier = Modifier.weight(1f), color = Ink)
                    Text("${30 + i * 12 + (f.id * 7 % 40).toInt()} 票", fontSize = 11.sp, color = Muted)
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = opinion, onValueChange = { opinion = it },
                placeholder = { Text("补充你的具体意见（提交后在本页下方公开）", fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp)
            )
            Spacer(Modifier.height(8.dp))
            if (!f.canVote) {
                Box(Modifier.fillMaxWidth().background(Warn.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                    .padding(12.dp)) {
                    Text("你不在本次表决范围内：本议题属「${f.org}」，仅${f.scopeText}可表达意见。",
                        fontSize = 12.sp, color = Color(0xFF8A5A16), lineHeight = 18.sp)
                }
            } else {
                PrimaryButton(if (withdrawn) "已撤回" else "提交意见（选项 + 个人意见）",
                    enabled = !withdrawn && (picked > 0 || opinion.isNotBlank())) {
                    extra.add(0, Demo2.Opinion(System.currentTimeMillis(), "张建国", "一组",
                        opts.getOrElse((picked - 1).toInt()) { "" }, opinion.ifBlank { "（未填文字意见）" }, "刚刚"))
                    opinion = ""; picked = 0
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("个人意见公示", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp))
                Tag("${base.size + extra.size} 条", Muted)
            }
            Spacer(Modifier.height(4.dp))
            Caption("所有成员提交的意见原文公开，按提交时间倒序，不留匿名")
            Spacer(Modifier.height(8.dp))
            (extra + base).forEach { o ->
                Box(Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    .background(Color.White, RoundedCornerShape(10.dp)).padding(11.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(o.member, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
                            Spacer(Modifier.width(6.dp))
                            Tag(o.group, Muted)
                            Spacer(Modifier.weight(1f))
                            Caption(o.at)
                        }
                        Spacer(Modifier.height(4.dp))
                        if (o.option.isNotBlank()) Tag(o.option, catColor("议事"))
                        Spacer(Modifier.height(5.dp))
                        Text(o.text, fontSize = 13.sp, color = Ink, lineHeight = 19.sp)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().background(Warn.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                .padding(12.dp)) {
                Text(Demo2.DISCLAIMER, fontSize = 12.sp, color = Color(0xFF9A6A1E), lineHeight = 18.sp)
            }
        }

        if (f.cat == "红白事") {
            Spacer(Modifier.height(14.dp))
            CardBox {
                Row { Caption("报备状态"); Spacer(Modifier.weight(1f)); Tag("已报备", Online) }
                Spacer(Modifier.height(5.dp))
                Row { Caption("办理人"); Spacer(Modifier.weight(1f)); Text("王德海（一组）", fontSize = 13.sp) }
                Spacer(Modifier.height(5.dp))
                Row { Caption("村规民约约束"); Spacer(Modifier.weight(1f)); Text("随礼 ≤200 元 · 不设吹打", fontSize = 12.sp) }
            }
        }

        Spacer(Modifier.height(16.dp))
        if (f.mine && !withdrawn) {
            Text("撤回本条（撤回后村民端不再显示，操作留痕可追溯）", fontSize = 12.sp, color = Warn,
                modifier = Modifier.clickable { withdrawn = true }.padding(4.dp))
        }
        Spacer(Modifier.height(28.dp))
    }
}

private fun urgentText(t: String) = when (t) {
    "电费" -> "⚡ 电费催缴：请核对本户电费，逾期将影响正常用电。名单与金额见附件，可到村委会现场核对。"
    "停水" -> "💧 计划停水：请提前储备生活用水，家中如有卧床老人、婴幼儿，可联系网格员送水。"
    "天气" -> "❄ 寒潮预警：请检查水管、水表防冻，独居老人由网格员上门查看。"
    else -> ""
}

private fun demoBody(f: Demo2.Feed) = when (f.cat) {
    "议事" -> "（示例正文）本事项先征求村民意见，形成多数意见倾向后，再按村民会议或成员大会法定程序审议决定。"
    "红白事" -> "（示例正文）按《村规民约》第三版简办要求办理，村委会已登记备案，红白理事会协助操办。"
    "公开" -> "（示例正文）明细见附件表格，可到村委门口公开栏现场核对，也可在本页下载查看。"
    else -> "（示例正文）请各村民小组按通知要求落实，有疑问在群内提出或联系网格员。"
}

// ==================== 架构 ====================

@Composable
private fun OrgTab(
    onNode: (Demo2.Node) -> Unit,
    onEdit: () -> Unit = {},
    onReview: () -> Unit = {},
    onMove: () -> Unit = {},
    onCommittee: () -> Unit = {}
) {
    var q by remember { mutableStateOf("") }
    val hits = if (q.isBlank()) emptyList() else Demo2.members.filter {
        it.name.contains(q) || Demo2.groupOf(it).contains(q) || it.posts.any { p -> p.contains(q) }
    }.take(30)

    LazyColumn(contentPadding = ListPad()) {
        item {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                OutlinedTextField(
                    value = q, onValueChange = { q = it },
                    placeholder = { Text("搜索成员姓名 / 小组 / 职务", fontSize = 12.sp) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Caption("点组织进入名单，点成员可发起一对一或拉群")
                Spacer(Modifier.height(4.dp))
                Row {
                    Text("架构设置", fontSize = 12.sp, color = VillageRed, modifier = Modifier.clickable { onEdit() })
                    Spacer(Modifier.width(14.dp))
                    Text("注册审核 ${Demo2.applies.size}", fontSize = 12.sp, color = Color(0xFF2F6FB3),
                        modifier = Modifier.clickable { onReview() })
                    Spacer(Modifier.width(14.dp))
                    Text("调整位置", fontSize = 12.sp, color = Muted, modifier = Modifier.clickable { onMove() })
                    Spacer(Modifier.width(14.dp))
                    Text("村级职务", fontSize = 12.sp, color = Warn, modifier = Modifier.clickable { onCommittee() })
                }
            }
        }
        if (q.isNotBlank()) {
            items(hits) { m -> MemberRow(m, null) }
        } else {
            items(Demo2.tree()) { n -> OrgNodeCard(n, 0) { onNode(it) } }
        }
    }
}

@Composable
private fun OrgNodeCard(n: Demo2.Node, depth: Int, onClick: (Demo2.Node) -> Unit) {
    CardBox {
        Row(Modifier.fillMaxWidth().clickable { onClick(n) }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(16.dp)
                .background(
                    when (n.type) { "党支部" -> Color(0xFFB33A2B); "合作社" -> Color(0xFF2F6FB3);
                        "监委会" -> Color(0xFF2E9E5B); "大队" -> Warn; else -> Muted },
                    RoundedCornerShape(2.dp)))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(n.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(2.dp))
                Caption(n.note)
            }
            Text("›", fontSize = 18.sp, color = Muted)
        }
        if (n.children.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Divider8()
            Spacer(Modifier.height(6.dp))
            n.children.forEach { c ->
                Row(Modifier.fillMaxWidth().clickable { onClick(c) }.padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("└", fontSize = 12.sp, color = Muted)
                    Spacer(Modifier.width(6.dp))
                    Text(c.name, fontSize = 13.sp, color = Ink, modifier = Modifier.weight(1f))
                    Caption(c.note)
                }
            }
        }
    }
}

@Composable
private fun NodePage(nIn: Demo2.Node, onMember: (Demo2.M) -> Unit) {
    val n = Demo2.nodeById(nIn.id) ?: nIn
    val list = n.memberIds.mapNotNull { Demo2.member(it) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(16.dp)) {
            Text(n.name, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(4.dp))
            Caption(n.note)
            if (n.children.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Caption("下属单位：" + n.children.joinToString("、") { it.name })
            }
        }
        LazyColumn(contentPadding = ListPad()) {
            items(list) { m -> MemberRow(m, onMember) }
        }
    }
}

@Composable
private fun MemberRow(m: Demo2.M, onPick: ((Demo2.M) -> Unit)?) {
    Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 14.dp, vertical = 10.dp)
        .clickable { onPick?.invoke(m) }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(34.dp).height(34.dp).background(VillageRed.copy(alpha = 0.10f), RoundedCornerShape(17.dp)),
            contentAlignment = Alignment.Center) { Text(m.name.take(1), fontSize = 14.sp, color = VillageRed) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.width(6.dp))
                Tag(Demo2.groupOf(m), Muted)
                if (m.isShareholder) { Spacer(Modifier.width(4.dp)); Tag("股东 ${m.share}股", Color(0xFF2F6FB3)) }
            }
            Spacer(Modifier.height(3.dp))
            Caption(Demo2.postsOf(m).joinToString("、").ifBlank { "${Demo2.ageOf(m)} 岁 · ${Demo2.brigadeOf(m)}" })
        }
        Text("›", fontSize = 17.sp, color = Muted)
    }
    Divider8()
}

@Composable
private fun MemberPage(m: Demo2.M, onChat: (Long) -> Unit) {
    var requested by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        CardBox {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(52.dp).height(52.dp).background(VillageRed.copy(alpha = 0.12f), RoundedCornerShape(26.dp)),
                    contentAlignment = Alignment.Center) { Text(m.name.take(1), fontSize = 20.sp, color = VillageRed) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(m.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.height(3.dp))
                    Caption("${Demo2.groupOf(m)} · ${Demo2.brigadeOf(m)} · ${Demo2.ageOf(m)} 岁 · ${Demo2.phoneOf(m)}")
                }
            }
            Spacer(Modifier.height(10.dp)); Divider8(); Spacer(Modifier.height(8.dp))
            Row { Caption("所在组织"); Spacer(Modifier.weight(1f)); Text(m.orgs.joinToString("、"), fontSize = 12.sp) }
            if (m.posts.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row { Caption("职务"); Spacer(Modifier.weight(1f)); Text(m.posts.joinToString("、"), fontSize = 12.sp) }
            }
            if (m.isShareholder) {
                Spacer(Modifier.height(6.dp))
                Row { Caption("合作社持股"); Spacer(Modifier.weight(1f)); Text("${m.share} 股", fontSize = 12.sp) }
            }
        }

        Spacer(Modifier.height(10.dp))
        var invited by remember { mutableStateOf(false) }
        PrimaryButton(if (invited) "已发送邀请，等待对方同意" else "发起一对一会话", enabled = !invited) {
            invited = true
        }
        if (invited) {
            Spacer(Modifier.height(4.dp))
            Caption("对方在消息页收到邀请，同意后才建立会话；拒绝或 7 天未确认自动失效")
        }
        Spacer(Modifier.height(10.dp))
        if (m.id != Demo2.meId) MemberDeleteCard(m) { }

        Spacer(Modifier.height(8.dp))
        CardBox {
            Text("拉人建群", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Caption("勾选本页成员或从架构里继续选人，成立临时群（如“一组路灯施工协调”）")
            Spacer(Modifier.height(8.dp))
            var invited2 by remember { mutableStateOf(false) }
            Text(
                if (invited2) "群邀请已发送，等待被邀请人同意（任一拒绝则不建群）"
                else "＋ 新建临时群（含 ${m.name}），需被邀请人全部同意",
                fontSize = 13.sp, color = VillageRed,
                modifier = Modifier.clickable { invited2 = true }
            )
        }
    }
}

// ==================== 消息 ====================

@Composable
private fun MsgTab(onChat: (Long) -> Unit, onBroadcast: () -> Unit) {
    var tick by remember { mutableStateOf(0) }
    val S = Sessions
    val incoming = S.incoming()
    val outgoing = S.outgoing()
    val established = S.established()
    val closed = S.closed()

    // 进消息页先巡检一次：静默满 30 天的临时群自动解散并清服务器缓存
    LaunchedEffect(Unit) { if (Sessions.sweepIdleGroups() > 0) tick++ }

    LazyColumn(contentPadding = ListPad()) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Caption("会话需对方同意；退出即删除本机记录")
                Spacer(Modifier.weight(1f))
                Text("群发", fontSize = 12.sp, color = VillageRed,
                    modifier = Modifier.clickable { onBroadcast() })
            }
        }

        // 村级广播：固定在顶部，不可退出、不可删
        item {
            val bc = S.byId(1L)
            if (bc != null) {
                CardBox {
                    Row(Modifier.fillMaxWidth().clickable { onChat(1L) },
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(34.dp).height(34.dp)
                            .background(VillageRed.copy(alpha = 0.12f), RoundedCornerShape(17.dp)),
                            contentAlignment = Alignment.Center) { Text("广", fontSize = 13.sp, color = VillageRed) }
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("全村广播", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                                Spacer(Modifier.width(6.dp))
                                Tag("全员必读", VillageRed)
                            }
                            Spacer(Modifier.height(2.dp))
                            Caption("${bc.members} 人 · 不可退出、不可删除")
                        }
                        Tag("2 条未读", Warn)
                    }
                }
            }
        }

        // 与我相关的提醒：广播点名 / 催缴名单 / 停水断电 / 待表决
        item {
            val rs = Demo2.remindersFor()
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("与我相关的提醒", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.width(6.dp))
                    Tag("${rs.size} 条待查看", if (rs.isEmpty()) Muted else Warn)
                }
                Spacer(Modifier.height(4.dp))
                if (rs.isEmpty()) {
                    Caption("暂时没有提到你的广播、催缴名单或与你小组有关的停水断电通知。")
                }
                rs.forEach { r ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                        Tag(r.kind, when {
                            r.kind.contains("催缴") -> Warn
                            r.kind.contains("广播") -> VillageRed
                            r.kind.contains("停水") -> Color(0xFF2F6FB3)
                            r.kind.contains("断电") -> Color(0xFFB8860B)
                            else -> Color(0xFF2F6FB3)
                        })
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.title, fontSize = 13.sp, color = Ink)
                            Spacer(Modifier.height(2.dp))
                            Caption("来源：${r.from} · ${r.detail}")
                        }
                        Text("查看", fontSize = 11.sp, color = VillageRed,
                            modifier = Modifier.clickable { if (r.kind.contains("广播")) onChat(1L) })
                    }
                }
            }
        }

        if (incoming.isNotEmpty()) {
            item { SecTitle("待我确认", incoming.size) }
            items(incoming) { c ->
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Tag(c.kind, Color(0xFF2F6FB3))
                        Spacer(Modifier.width(6.dp))
                        Text(c.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.weight(1f))
                        Caption("${c.members} 人")
                    }
                    Spacer(Modifier.height(4.dp))
                    Caption(c.note)
                    Spacer(Modifier.height(8.dp))
                    Row {
                        Box(Modifier.weight(1f).background(VillageRed, RoundedCornerShape(8.dp))
                            .clickable { S.accept(c.id); tick++ }.padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center) {
                            Text("同意", color = Color.White, fontSize = 13.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f).background(Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                            .clickable { S.reject(c.id); tick++ }.padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center) {
                            Text("拒绝", color = Muted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        if (outgoing.isNotEmpty()) {
            item { SecTitle("我发出的邀请", outgoing.size) }
            items(outgoing) { c ->
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Tag(c.kind, Muted)
                        Spacer(Modifier.width(6.dp))
                        Text(c.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.weight(1f))
                        Tag("待对方同意", Warn)
                    }
                    Spacer(Modifier.height(4.dp))
                    Caption(c.note)
                    Spacer(Modifier.height(6.dp))
                    Text("撤回邀请", fontSize = 11.sp, color = Muted,
                        modifier = Modifier.clickable { S.reject(c.id); tick++ })
                }
            }
        }

        item { SecTitle("会话", (established.size - 1).coerceAtLeast(0)) }
        items(established.filter { !it.locked }) { c ->
            Row(Modifier.fillMaxWidth().background(Color.White).padding(14.dp)
                .clickable { onChat(c.id) }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.width(6.dp))
                        if (c.locked) Tag("不可退出", VillageRed) else Tag(c.kind, Muted)
                    }
                    Spacer(Modifier.height(3.dp))
                    Caption("${c.members} 人 · ${c.note}")
                    if (c.kind == "群聊") {
                        Spacer(Modifier.height(3.dp))
                        val left = Sessions.TEMP_GROUP_IDLE_DAYS - c.idleDays
                        Caption(if (left > 0) "已静默 ${c.idleDays} 天，再有 $left 天无新聊天将自动解散" else "静默已满 ${Sessions.TEMP_GROUP_IDLE_DAYS} 天，自动解散")
                    }
                }
                Text("›", fontSize = 18.sp, color = Muted)
            }
            Divider8()
        }

        if (closed.isNotEmpty()) {
            item { SecTitle("已关闭", closed.size) }
            items(closed) { c ->
                Row(Modifier.fillMaxWidth().background(Color(0xFFF7F5F1)).padding(14.dp)
                    .clickable { onChat(c.id) }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.name, fontSize = 14.sp, color = Muted)
                        Spacer(Modifier.height(3.dp))
                        Caption("${c.note} · ${c.members} 人")
                    }
                    Text("查看历史", fontSize = 11.sp, color = Muted)
                }
                Divider8()
            }
        }
    }
}

@Composable
internal fun SecTitle(t: String, n: Int) {
    Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(t, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Muted)
        Spacer(Modifier.width(5.dp))
        Tag("$n", Muted)
    }
}

@Composable
private fun ChatPage(cid: Long, onAdmin: () -> Unit = {}, onExit: () -> Unit = {}) {
    val ctx = LocalContext.current
    val S = Sessions
    val ses = S.byId(cid)
    var input by remember { mutableStateOf("") }
    var showMembers by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf(false) }
    var tip by remember { mutableStateOf<String?>(null) }
    var askLeave by remember { mutableStateOf(false) }
    var delTarget by remember { mutableStateOf<Demo2.Msg?>(null) }
    val canSpeak = Demo2.canSpeak(cid, Demo2.meId)

    val msgs = remember(cid) { Demo2.chatOf(cid) }
    val state = rememberLazyListState()
    val closed = ses?.state == "已关闭"
    val locked = ses?.locked == true
    val pendingMe = ses?.state == "待我确认"
    val pendingPeer = ses?.state == "待对方确认"

    fun add(kind: String, content: String, path: String, name: String, size: Long, secs: Int = 0) {
        if (size > Demo2.MAX_FILE_MB * 1024L * 1024L) {
            tip = "「$name」超过 ${Demo2.MAX_FILE_MB}M，不能发送（单个文件上限 ${Demo2.MAX_FILE_MB}M）"
            return
        }
        msgs.add(Demo2.Msg(System.currentTimeMillis(), Demo2.meId, "张建国", "一组", content, "刚刚",
            kind, path, path, secs, name, size))
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) add("图片", "[拍照]", saveBitmap(ctx, bmp), "拍照.jpg", 0)
        panel = false
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { val (n, sz) = uriMeta(ctx, it); add("图片", "[图片] $n", it.toString(), n, sz) }
        panel = false
    }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { val (n, sz) = uriMeta(ctx, it); add("视频", "[视频] $n", it.toString(), n, sz) }
        panel = false
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { val (n, sz) = uriMeta(ctx, it); add(kindOf(n), "[文件] $n", it.toString(), n, sz) }
        panel = false
    }

    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) state.animateScrollToItem(msgs.size - 1) }

    Column(Modifier.fillMaxSize()) {
        // 头部
        Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable { showMembers = !showMembers }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ses?.name ?: "聊天", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.width(6.dp))
                    if (locked) Tag("村级广播", VillageRed) else Tag(ses?.kind ?: "群聊", Muted)
                }
                Spacer(Modifier.height(2.dp))
                Caption("${ses?.members ?: 0} 人 · " + (ses?.note ?: ""))
            }
            if (!pendingMe && !pendingPeer) {
                Text(if (showMembers) "收起" else "成员", fontSize = 12.sp, color = VillageRed,
                    modifier = Modifier.clickable { showMembers = !showMembers })
                Spacer(Modifier.width(10.dp))
                Text("管理", fontSize = 12.sp, color = VillageRed,
                    modifier = Modifier.clickable { onAdmin() })
            }
        }

        // 隐私提醒：不要在聊天里发重要信息
        Row(Modifier.fillMaxWidth().background(Color(0xFFFBF7EF)).padding(horizontal = 14.dp, vertical = 5.dp)) {
            Text("请勿在本聊天中发送身份证号、银行卡、密码、家庭私密信息等重要内容；群聊内容会同步到服务器",
                fontSize = 10.sp, color = Muted, lineHeight = 15.sp)
        }

        // 待确认 / 已关闭 提示
        when {
            pendingMe -> Box(Modifier.fillMaxWidth().background(Color(0xFFEAF1FA)).padding(14.dp)) {
                Column {
                    Text("邀请你加入", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.height(4.dp))
                    Caption(ses?.note ?: "")
                    Spacer(Modifier.height(10.dp))
                    Row {
                        Box(Modifier.weight(1f).background(VillageRed, RoundedCornerShape(8.dp))
                            .clickable { S.accept(cid) }.padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center) { Text("同意", color = Color.White, fontSize = 13.sp) }
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f).background(Color(0xFFF2EEE7), RoundedCornerShape(8.dp))
                            .clickable { S.reject(cid); onExit() }.padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center) { Text("拒绝", color = Muted, fontSize = 13.sp) }
                    }
                }
            }
            pendingPeer -> Box(Modifier.fillMaxWidth().background(Warn.copy(alpha = 0.12f)).padding(12.dp)) {
                Text("会话尚未建立：${ses?.note ?: ""}。对方同意后才能发消息。", fontSize = 12.sp, color = Warn, lineHeight = 18.sp)
            }
            closed -> Box(Modifier.fillMaxWidth().background(Color(0xFFEDE7DF)).padding(12.dp)) {
                Text("该群已关闭，仅可查看历史消息，不能再发言。", fontSize = 12.sp, color = Muted)
            }
        }

        if (showMembers) {
            LazyColumn(Modifier.heightIn(max = 200.dp)) {
                items(Demo2.members.take(12)) { m ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(m.name, fontSize = 13.sp, color = Ink, modifier = Modifier.weight(1f))
                        Tag(Demo2.groupOf(m), Muted)
                        Spacer(Modifier.width(6.dp))
                        Caption(if (m.id == Demo2.meId) "我" else "成员")
                    }
                }
            }
            Divider8()
        }

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = state,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)
        ) {
            items(msgs.toList()) { m ->
                val mine = m.senderId == Demo2.meId
                if (Demo2.isDeleted(cid, m.id)) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(m.sender, fontSize = 11.sp, color = Muted)
                            Spacer(Modifier.width(6.dp))
                            Caption(m.at)
                        }
                        Spacer(Modifier.height(3.dp))
                        Box(Modifier.background(Color(0xFFF2EEE7), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text("该消息已被管理员删除 · 原因：${Demo2.delReason(cid, m.id)}",
                                fontSize = 12.sp, color = Muted)
                        }
                    }
                    return@items
                }
                Column(Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!mine) {
                            Text(m.sender, fontSize = 11.sp, color = Muted)
                            Spacer(Modifier.width(4.dp))
                            Tag(m.group, Muted)
                        } else Text("我", fontSize = 11.sp, color = Muted)
                        Spacer(Modifier.width(6.dp))
                        Caption(m.at)
                        if (Demo2.isAdmin()) {
                            Spacer(Modifier.width(8.dp))
                            Text("删除", fontSize = 10.sp, color = Warn,
                                modifier = Modifier.clickable { delTarget = m })
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    when (m.kind) {
                        "语音" -> VoiceBubble(if (m.seconds > 0) m.seconds else 3, m.audioPath, mine)
                        "文本" -> Box(Modifier.background(if (mine) VillageRed else Color.White, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(m.content, fontSize = 14.sp, color = if (mine) Color.White else Ink)
                        }
                        else -> AttachBubble(m.kind, m.attach, m.fileName.ifBlank { m.content }, m.size, mine)
                    }
                }
            }
        }

        tip?.let {
            Row(Modifier.fillMaxWidth().background(Warn.copy(alpha = 0.12f)).padding(horizontal = 14.dp, vertical = 5.dp)) {
                Text(it, fontSize = 11.sp, color = Warn)
            }
        }

        if (askLeave) {
            Column(Modifier.fillMaxWidth().background(Color.White).padding(14.dp)) {
                Text(if (locked) "村级广播不可退出" else "退出后本机聊天记录将被删除", fontSize = 13.sp,
                    fontWeight = FontWeight.Bold, color = if (locked) Warn else Ink)
                Spacer(Modifier.height(4.dp))
                Caption(if (locked) "村级广播是全员必读通道，任何成员都不能退出或删除。"
                else "退出只删你这台手机上的记录，不影响其他成员。群主关群则全员只可查看历史。")
                Spacer(Modifier.height(8.dp))
                Row {
                    if (!locked) {
                        Text("确认退出并删除", fontSize = 12.sp, color = Warn,
                            modifier = Modifier.clickable { S.leave(cid); onExit() })
                        Spacer(Modifier.width(16.dp))
                    }
                    Text("取消", fontSize = 12.sp, color = Muted, modifier = Modifier.clickable { askLeave = false })
                }
            }
        }

        if (panel && !closed && !pendingMe && !pendingPeer) {
            AttachmentRow(
                onCamera = { camera.launch(null) }, onImage = { pickImage.launch("image/*") },
                onVideo = { pickVideo.launch("video/*") }, onFile = { pickFile.launch("*/*") }
            )
        }

        if (!pendingMe && !pendingPeer && !closed && !canSpeak) {
            Column(Modifier.fillMaxWidth().background(Warn.copy(alpha = 0.10f))
                .windowInsetsPadding(WindowInsets.navigationBars).padding(14.dp)) {
                Text("你已被限制在这里发言", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Warn)
                Spacer(Modifier.height(4.dp))
                Caption(Demo2.muteTip(cid, Demo2.meId) ?: "")
            }
        } else if (!pendingMe && !pendingPeer && !closed) {
            Row(
                Modifier.fillMaxWidth().background(Color.White)
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(40.dp).height(40.dp)
                    .background(if (panel) VillageRed.copy(alpha = 0.12f) else Color(0xFFF2EEE7), RoundedCornerShape(10.dp))
                    .clickable { panel = !panel }, contentAlignment = Alignment.Center) {
                    Text(if (panel) "×" else "＋", fontSize = 20.sp, color = if (panel) VillageRed else Ink)
                }
                Spacer(Modifier.width(6.dp))
                OutlinedTextField(value = input, onValueChange = { input = it },
                    placeholder = { Text("说点什么…", fontSize = 13.sp) }, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(6.dp))
                VoiceButton(onRecorded = { path, secs -> add("语音", "[语音]", path, "", 0, secs) },
                    onTip = { tip = it })
                Spacer(Modifier.width(6.dp))
                Box(Modifier.background(VillageRed, RoundedCornerShape(8.dp)).clickable {
                    if (input.isNotBlank()) { add("文本", input, "", "", 0); input = "" }
                }.padding(horizontal = 12.dp, vertical = 12.dp)) {
                    Text("发送", color = Color.White, fontSize = 14.sp)
                }
                Spacer(Modifier.width(4.dp))
                if (!locked) {
                    Box(Modifier.clickable { askLeave = true }.padding(6.dp)) {
                        Text("⋯", fontSize = 18.sp, color = Muted)
                    }
                }
            }
        } else if (closed || pendingPeer) {
            Row(Modifier.fillMaxWidth().background(Color.White)
                .windowInsetsPadding(WindowInsets.navigationBars).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(if (closed) "群已关闭" else "等待对方同意", fontSize = 12.sp, color = Muted,
                    modifier = Modifier.weight(1f).padding(start = 6.dp))
                if (!locked) Text("退出会话", fontSize = 12.sp, color = Warn,
                    modifier = Modifier.clickable { askLeave = true })
            }
        }
    }

    delTarget?.let { m ->
        ReasonDialog(
            title = "删除这条消息",
            hint = "「${m.sender}」${m.at} · ${m.content.take(20)}。删除后原文不再显示，只留删除说明，处置写入操作记录。",
            onCancel = { delTarget = null },
            onOk = { r ->
                Demo2.deleteMsg(cid, m.id, m.sender, ses?.name ?: "聊天", r)
                tip = "已删除该消息并留痕"
                delTarget = null
            }
        )
    }
}

@Composable
private fun AttachmentRow(
    onCamera: () -> Unit, onImage: () -> Unit, onVideo: () -> Unit, onFile: () -> Unit
) {
    Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 8.dp, vertical = 6.dp)) {
        listOf("拍照" to "📷", "图片" to "🖼", "短视频" to "🎬", "文件" to "📄").forEachIndexed { i, it ->
            Box(
                Modifier.weight(1f).padding(horizontal = 3.dp)
                    .background(Color(0xFFF7F4EF), RoundedCornerShape(10.dp))
                    .clickable {
                        when (i) { 0 -> onCamera(); 1 -> onImage(); 2 -> onVideo(); else -> onFile() }
                    }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(it.second, fontSize = 18.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(it.first, fontSize = 11.sp, color = Ink)
                }
            }
        }
    }
}

// ==================== 群发 ====================

@Composable
private fun BroadcastPage(onBack: () -> Unit) {
    var paste by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    val picked = remember { mutableStateListOf<Demo2.M>() }
    val matched = remember(paste) { Demo2.matchNames(paste) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("群发给指定成员", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(4.dp))
        Caption("不需要一个个点：从电子表格复制一列姓名，直接粘贴，系统自动匹配成员")

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = paste, onValueChange = { paste = it },
            placeholder = { Text("粘贴姓名，换行/逗号/空格分隔，如：王德海、李秀兰、刘桂英", fontSize = 12.sp) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp)
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caption("匹配到 ${matched.size} 人")
            Spacer(Modifier.weight(1f))
            Text("全部加入", fontSize = 12.sp, color = VillageRed, modifier = Modifier.clickable {
                matched.forEach { m -> if (picked.none { it.id == m.id }) picked.add(m) }
            })
        }
        if (matched.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            matched.take(8).forEach { m ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(m.name, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Tag(Demo2.groupOf(m), Muted)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("已选 ${picked.size} 人", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        if (picked.isEmpty()) {
            Caption("也可以从「架构」里逐个勾选")
        } else {
            picked.forEach { m ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(m.name, fontSize = 13.sp, color = Ink, modifier = Modifier.weight(1f))
                    Tag(Demo2.groupOf(m), Muted)
                    Spacer(Modifier.width(8.dp))
                    Text("移除", fontSize = 11.sp, color = Muted,
                        modifier = Modifier.clickable { picked.remove(m) })
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = text, onValueChange = { text = it },
            placeholder = { Text("通知内容", fontSize = 12.sp) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp))
        Spacer(Modifier.height(12.dp))
        PrimaryButton("发送（送达后逐人记录已读）", enabled = picked.isNotEmpty() && text.isNotBlank()) { onBack() }
        Spacer(Modifier.height(10.dp))
        Caption("权限：村干部可全村群发；小组长仅限本组；合作社理事仅限成员。群发内容同时留档可导出。")
        Spacer(Modifier.height(24.dp))
    }
}

// ==================== 我的 ====================

@Composable
private fun MineTab(onNav: (String) -> Unit = {}) {
    val m = Demo2.me
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        CardBox {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(48.dp).height(48.dp).background(VillageRed.copy(alpha = 0.12f), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center) { Text(m.name.take(1), fontSize = 18.sp, color = VillageRed) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(m.name, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Caption("${Demo2.ageOf(m)} 岁 · ${Demo2.groupOf(m)} · ${Demo2.phoneOf(m)}")
                }
            }
            Spacer(Modifier.height(10.dp)); Divider8(); Spacer(Modifier.height(8.dp))
            Row { Caption("实名状态"); Spacer(Modifier.weight(1f)); Tag("已核验", Online) }
            Spacer(Modifier.height(6.dp))
            Row { Caption("审核权限"); Spacer(Modifier.weight(1f)); Tag("仅 一组、二组", VillageRed) }
            Spacer(Modifier.height(6.dp))
            Row { Caption("合作社持股"); Spacer(Modifier.weight(1f)); Tag("12 股 · 有资产表决权", Color(0xFF2F6FB3)) }
        }

        CardBox {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("我的任职", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp)); Tag("${m.posts.size} 个组织", VillageRed)
            }
            Spacer(Modifier.height(4.dp))
            Caption("交叉任职：各职务权限相互独立，办理事项记录“以哪个组织身份”")
            Spacer(Modifier.height(8.dp))
            m.posts.forEach { p ->
                val parts = p.split("·")
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(parts.getOrElse(0) { p }, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Tag(parts.getOrElse(1) { "" }, Muted)
                }
            }
        }

        CardBox {
            Text("职能入口", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            listOf(
                Triple("我的资料", "昵称、手机、邮箱、社交账号自己改；实名与年龄要超管同意", "profile"),
                Triple("实名与年龄变更", "待处理 ${Demo2.editReqs.size} 条 · 超管同意后才写入档案", "approval"),
                Triple("水电与天气提示", "催缴电费、停水、断电、天气预警的发布与修改", "alerts"),
                Triple("服务器与存储", "扫码配置、缓存期限、10M 文件上限、2G 容量与清理提醒", "server"),
                Triple("权限管理", "超级管理员：授权 / 收回特定成员的各类权限，全部留痕", "perms"),
                Triple("操作记录", "谁在什么时候做了什么；删除需全体成员表决通过", "audit"),
                Triple("注册审核", "人工核验后把新成员放入组织架构的正确位置（待审 ${Demo2.applies.size} 人）", "review"),
                Triple("组织架构设置", "预先按村里实际情况搭建大队 / 小组 / 合作社等层级", "orgedit"),
                Triple("调整成员位置", "并组、并户、搬去别片住，把成员挪到新位置", "move"),
                Triple("村级职务与小组权限", "书记、主任、理事、监事点职务就能换人；小组只授权不标职务", "committee"),
                Triple("职务与任职", "只给村级组织设职务，职务名可增删，人员随时任免", "posts"),
                Triple("按职务授权", "坐到这个位置就自动有这些权限，换人不用重新点；权限项还能自加", "roleperm"),
                Triple("发起村务", "公告 / 议事 / 红白事 / 公开，村级与小组级权限不同", ""),
                Triple("公开栏导入", "财务、人事、项目、救助台账，支持表格导入后公示", ""),
                Triple("群发通知", "按名单批量选定，或粘贴表格人名", ""),
                Triple("文件与记录", "所有上传的表格、PDF、图片、归档包，可申请删除（留痕）", "files"),
                Triple("导出归档", "快照 zip + 校验，通过后才清理服务器", "")
            ).forEach { (t, s, route) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { if (route.isNotEmpty()) onNav(route) },
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t, fontSize = 14.sp, color = Ink)
                        Spacer(Modifier.height(2.dp))
                        Caption(s)
                    }
                    Text("›", fontSize = 17.sp, color = Muted)
                }
            }
        }
        if (Demo2.isAdmin() || Demo2.permsOf(Demo2.meId).contains("言论管理")) {
            Spacer(Modifier.height(10.dp))
            CardBox {
                Row(Modifier.fillMaxWidth().clickable { onNav("moderation") },
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("言论管理", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.height(2.dp))
                        Caption("删除出格消息、禁言个别成员、暂停其发起会话")
                    }
                    Text("›", fontSize = 17.sp, color = Muted)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        CardBox {
            Text("使用说明", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(4.dp))
            Caption("全部操作与限制都写在里面：分成成员版和管理员版")
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().clickable { onNav("doc_member") },
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("使用说明 · 普通成员版", fontSize = 14.sp, color = Ink)
                    Spacer(Modifier.height(2.dp))
                    Caption("登录、资料、村务、意见箱、聊天、架构、隐私边界")
                }
                Text("›", fontSize = 17.sp, color = Muted)
            }
            Spacer(Modifier.height(8.dp))
            Divider8()
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().clickable { onNav("doc_admin") },
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("使用说明 · 管理员版", fontSize = 14.sp, color = Ink)
                        Spacer(Modifier.width(6.dp))
                        Tag(if (Demo2.isAdmin()) "已解锁" else "需管理员登录", if (Demo2.isAdmin()) Online else Warn)
                    }
                    Spacer(Modifier.height(2.dp))
                    Caption("登录密码、服务器地址、审核、架构与权限、存储清理")
                }
                Text("›", fontSize = 17.sp, color = Muted)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
