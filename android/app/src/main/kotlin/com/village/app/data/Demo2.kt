package com.village.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList

/** v0.2 演示数据：组织架构树、合并栏目、意见公示、批量群发、公开栏 */

object Demo2 {

    const val DISCLAIMER =
        "本次表决为协商性意见收集，不构成村民会议或村民代表会议决议，不作为村务决策的法定依据。"

    // ---------------- 成员 ----------------

    data class M(
        val id: Long,
        val name: String,
        val group: String,          // 所在小组
        val brigade: String,        // 所在大队（村民小组之上的片区）
        val posts: List<String>,    // ["村民委员会·副主任"]
        val orgs: List<String>,     // 所属组织
        val isShareholder: Boolean,
        val share: Int = 0,
        val phone: String,
        val age: Int
    )

    /** 当前登录人：村民登录默认 1001；管理员登录后切换为三位超管之一 */
    var meId by mutableStateOf(1001L)

    private val meSeed = M(
        1001L, "张建国", "一组", "东片", listOf("村党支部·委员", "村民委员会·副主任", "村股份经济合作社·监事"),
        listOf("村党支部", "村民委员会", "村股份经济合作社"), true, 12, "138****6621", 56
    )

    val me: M get() = member(meId) ?: meSeed

    private val seedMembers: List<M> by lazy {
        val surnames = listOf("王", "李", "张", "刘", "陈", "杨", "赵", "孙", "周", "吴", "徐", "马", "朱", "胡", "郭")
        val given = listOf("德海", "秀兰", "桂英", "春梅", "立军", "庆丰", "小燕", "梦", "国强", "建军",
            "玉兰", "志强", "海燕", "文斌", "翠萍", "守义", "红梅", "长青", "小雨", "兆林")
        val groups = listOf("一组" to "东片", "二组" to "东片", "三组" to "西片", "四组" to "西片")
        val list = mutableListOf(meSeed)
        var id = 2000L
        for (g in groups) {
            for (i in 0 until 30) {
                id++
                val name = surnames[(id % surnames.size).toInt()] + given[((id * 7) % given.size).toInt()]
                // 村级以下不标职务：组长、网格员等身份改为直接授权限，不出现在职务栏
                val post = when {
                    i == 1 && g.first == "三组" -> "村务监督委员会·主任"
                    i == 2 && g.first == "二组" -> "村股份经济合作社·理事"
                    else -> ""
                }
                list.add(
                    M(
                        id, name, g.first, g.second,
                        if (post.isEmpty()) emptyList() else listOf(post),
                        buildList {
                            add("村民小组")
                            if (post.contains("监督")) add("村务监督委员会")
                            if (post.contains("理事")) add("村股份经济合作社")
                        },
                        isShareholder = (id % 10).toInt() != 3,
                        share = if ((id % 10).toInt() != 3) (id % 20).toInt() else 0,
                        phone = "1${3 + (id % 5)}8****${(id % 9000 + 1000)}",
                        age = 22 + (id % 60).toInt()
                    )
                )
            }
        }
        list
    }

    /** 已审核通过的全部成员（可随注册审核增长） */
    val members: SnapshotStateList<M> = mutableStateListOf<M>().apply { addAll(seedMembers) }

    fun member(id: Long): M? = members.firstOrNull { it.id == id }

    // ---------------- 年龄：只存出生年，每年自动 +1 ----------------

    val thisYear: Int get() = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

    /** 成员出生年（默认由演示年龄反推，改动后以这里为准） */
    val memberBirth = mutableStateMapOf<Long, Int>()

    fun birthOf(m: M): Int = memberBirth[m.id] ?: (2026 - m.age)

    /** 界面上一律用这个算年龄，过完年自动加 1，不需要任何人手动改 */
    fun ageOf(m: M): Int = (thisYear - birthOf(m)).coerceAtLeast(0)

    // ---------------- 组织架构（管理员预先搭建、可随时调整） ----------------

    data class Node(
        val id: Long,
        val name: String,           // 组织/单位名
        val type: String,           // 村 / 大队 / 小组 / 合作社 / 监委会 / 村委会 / 党支部
        val note: String,           // 人数 / 职务说明
        val memberIds: List<Long>,
        val children: List<Node> = emptyList()
    )

    /** 架构单元：parentId = 0 表示顶级。type 决定它挂在哪类结构下 */
    data class Unit(val id: Long, val name: String, val type: String, val parentId: Long)

    val units = mutableStateListOf(
        Unit(1, "村党支部", "党支部", 0),
        Unit(2, "村民委员会", "村委会", 0),
        Unit(3, "村股份经济合作社", "合作社", 0),
        Unit(4, "村务监督委员会", "监委会", 0),
        Unit(10, "村民小组", "村", 0),
        Unit(11, "东片", "大队", 10),
        Unit(12, "西片", "大队", 10),
        Unit(111, "一组", "小组", 11),
        Unit(112, "二组", "小组", 11),
        Unit(121, "三组", "小组", 12),
        Unit(122, "四组", "小组", 12)
    )

    private var unitSeq = 500L
    fun newUnitId(): Long = ++unitSeq

    /** 成员 → 所在「小组/大队」单元。审核时由审核人放入，之后管理员可调整 */
    val memberUnit = mutableStateMapOf<Long, Long>()

    /** 成员 → 兼任组织（覆盖默认，管理员可增减） */
    val memberOrgs = mutableStateMapOf<Long, List<String>>()

    init {
        members.forEach { m ->
            memberUnit[m.id] = units.firstOrNull { it.type == "小组" && it.name == m.group }?.id ?: 111L
        }
    }

    fun unit(id: Long): Unit? = units.firstOrNull { it.id == id }
    fun unitName(id: Long): String = unit(id)?.name ?: ""
    fun childrenOf(pid: Long): List<Unit> = units.filter { it.parentId == pid }
    fun orgsOf(m: M): List<String> = memberOrgs[m.id] ?: m.orgs

    fun unitOf(m: M): Unit? = unit(memberUnit[m.id] ?: 0L)

    fun groupOf(m: M): String {
        val u = unitOf(m) ?: return m.group
        return if (u.type == "小组" || u.type == "大队") u.name else m.group
    }

    fun brigadeOf(m: M): String {
        var u = unitOf(m)
        while (u != null) {
            if (u.type == "大队") return u.name
            u = unit(u.parentId)
        }
        return m.brigade
    }

    /** 组织类单元的成员：兼任组织含该名，或职务为该组织下的职务 */
    private fun orgMembers(name: String): List<Long> =
        members.filter { m -> orgsOf(m).contains(name) || postsOf(m).any { it.startsWith("$name·") } }.map { it.id }

    fun tree(): List<Node> {
        val rootType = setOf("党支部", "村委会", "合作社", "监委会")
        fun build(u: Unit): Node {
            val kids = childrenOf(u.id).map { build(it) }
            val ids = if (u.type in rootType) orgMembers(u.name) else {
                val sub = mutableSetOf<Long>()
                fun collect(x: Unit) { sub.add(x.id); childrenOf(x.id).forEach { collect(it) } }
                collect(u)
                members.filter { m -> memberUnit[m.id]?.let { sub.contains(it) } == true }.map { it.id }
            }
            val note = when (u.type) {
                "合作社" -> "${ids.size} 名成员"
                "大队" -> kids.joinToString("、") { it.name } + " · ${ids.size} 人"
                else -> "${ids.size} 人"
            }
            return Node(u.id, u.name, u.type, note, ids, kids)
        }
        return units.filter { it.parentId == 0L }.map { build(it) }
    }

    fun nodeById(id: Long): Node? {
        fun walk(list: List<Node>): Node? {
            list.forEach { n -> if (n.id == id) return n; walk(n.children)?.let { return it } }
            return null
        }
        return walk(tree())
    }

    /** 架构层数上限：村 → 大队（片区）→ 小组 → 下级，最多四层 */
    const val MAX_DEPTH = 4

    fun depthOf(id: Long): Int {
        var d = 1
        var cur = unit(id)
        while (cur != null && cur.parentId != 0L) {
            d += 1
            cur = unit(cur.parentId)
        }
        return d
    }

    fun depthUnder(parentId: Long): Int = if (parentId == 0L) 1 else depthOf(parentId) + 1

    /** 能不能在某个单位下面再加一层 */
    fun canAddUnder(parentId: Long): String? =
        if (depthUnder(parentId) > MAX_DEPTH)
            "架构最多 $MAX_DEPTH 层，这个位置已是第 ${depthOf(parentId)} 层，不能再加下级。请按实际情况精简层级。"
        else null

    fun addUnit(name: String, type: String, parentId: Long): Long {
        if (canAddUnder(parentId) != null) return -1L
        val id = newUnitId()
        units.add(Unit(id, name, type, parentId))
        addLog("调整组织架构", "新增$type", name, "上级：${unitName(parentId).ifBlank { "顶级" }}")
        return id
    }

    fun renameUnit(id: Long, name: String) {
        val i = units.indexOfFirst { it.id == id }
        if (i < 0) return
        val old = units[i].name
        units[i] = units[i].copy(name = name)
        addLog("调整组织架构", "重命名", name, "原名：$old")
    }

    /** 删除单元：有下级或在册成员时不允许，返回原因 */
    fun deleteUnit(id: Long): String? {
        val u = unit(id) ?: return "单元不存在"
        if (u.parentId == 0L) return "顶级组织不可删除"
        if (childrenOf(id).isNotEmpty()) return "还有下级单位（${childrenOf(id).size} 个），请先处理下级"
        val n = members.count { memberUnit[it.id] == id }
        if (n > 0) return "仍有 $n 名成员在此单位，请先把他们移到别处"
        units.removeAll { it.id == id }
        addLog("调整组织架构", "删除单位", u.name, "类型：${u.type}")
        return null
    }

    /** 调整成员位置（审核时放入 / 之后变动都走这里） */
    fun moveMember(mid: Long, unitId: Long, by: String = "张建国") {
        val u = unit(unitId) ?: return
        val m = member(mid) ?: return
        val from = unitName(memberUnit[mid] ?: 0L).ifBlank { "未分配" }
        if (from == u.name) return
        memberUnit[mid] = unitId
        addLog("调整成员位置", "移动成员", m.name, "$from → ${u.name}（操作人 $by）")
    }

    // ---------------- 职务与任职（村级职务可随时调整；村级以下只授权不设职务） ----------------

    /** 组织 → 该组织的职务目录（可增删职务名） */
    val postCatalog = mutableStateMapOf(
        "村党支部" to listOf("书记", "副书记", "委员", "党小组长"),
        "村民委员会" to listOf("主任", "副主任", "委员", "文书", "妇女主任", "民兵连长", "报账员"),
        "村股份经济合作社" to listOf("理事长", "副理事长", "理事", "监事长", "监事", "会计"),
        "村务监督委员会" to listOf("主任", "副主任", "委员")
    )

    fun catalogOf(org: String): List<String> = postCatalog[org] ?: emptyList()

    fun addPostName(org: String, name: String) {
        if (name.isBlank()) return
        postCatalog[org] = (catalogOf(org) + name.trim()).distinct()
        addLog("调整职务目录", "新增职务", org, name.trim())
    }

    fun removePostName(org: String, name: String) {
        val holding = members.count { postsOf(it).contains("$org·$name") }
        if (holding > 0) return
        postCatalog[org] = catalogOf(org) - name
        addLog("调整职务目录", "删除职务", org, name)
    }

    /** 成员 → 职务串（"组织·职务"），改过就覆盖生成的默认值 */
    val memberPosts = mutableStateMapOf<Long, List<String>>()

    fun postsOf(m: M): List<String> = memberPosts[m.id] ?: m.posts

    /** 一把手类职务只坐一人，新任命自动让原任职者卸任 */
    private val uniquePosts = setOf(
        "书记", "副书记", "主任", "副主任", "理事长", "副理事长", "监事长", "会计", "文书", "党小组长"
    )

    fun assignPost(mid: Long, org: String, post: String, on: Boolean) {
        val m = member(mid) ?: return
        val full = "$org·$post"
        val cur = postsOf(m).toMutableList()
        if (on) {
            if (post in uniquePosts) {
                members.forEach { o ->
                    if (o.id != mid && postsOf(o).contains(full)) memberPosts[o.id] = postsOf(o) - full
                }
            }
            if (!cur.contains(full)) cur.add(full)
            if (!catalogOf(org).contains(post)) addPostName(org, post)
            addLog("设置职务", "任命", m.name, full)
        } else {
            cur.remove(full)
            addLog("设置职务", "免职", m.name, full)
        }
        memberPosts[mid] = cur
    }

    // ---------------- 注册审核（人工核验 + 放入架构） ----------------

    data class Apply(
        val id: Long,
        val name: String,
        val phone: String,
        val age: Int,
        val note: String,           // 核验依据
        val at: String,
        val unitId: Long,           // 审核人指定的落位，未定为 0
        val orgs: List<String> = emptyList(),
        val posts: List<String> = emptyList()
    )

    val applies = mutableStateListOf(
        Apply(1, "王小雨", "139****2287", 34, "本人到村委会出示身份证，一组王德海之女，婚入本村，户口已迁入", "12-26 08:40", 0),
        Apply(2, "李长顺", "137****5512", 41, "二组李秀兰之弟，外出务工返乡，户口在本村", "12-26 09:10", 0),
        Apply(3, "赵春梅", "136****9034", 29, "三组赵国强之女，嫁入本村，本人到场核验", "12-26 09:55", 0),
        Apply(4, "孙兆林", "135****7741", 63, "四组，行动不便，由网格员上门核验并拍摄证件照片存档", "12-26 10:20", 0)
    )

    private var memberSeq = 90000L

    fun setApplyUnit(id: Long, unitId: Long, orgs: List<String> = emptyList()) {
        val i = applies.indexOfFirst { it.id == id }
        if (i >= 0) applies[i] = applies[i].copy(unitId = unitId, orgs = orgs)
    }

    /** 审核通过：建号 + 落到架构位置 */
    fun approveApply(id: Long, by: String = "张建国"): String? {
        val a = applies.firstOrNull { it.id == id } ?: return "申请不存在"
        if (a.unitId == 0L) return "请先把他放到组织架构的正确位置"
        val u = unit(a.unitId) ?: return "位置无效"
        val mid = ++memberSeq
        members.add(
            M(mid, a.name, u.name, brigadeOfUnit(u), a.posts, a.orgs, false, 0, a.phone, a.age)
        )
        memberUnit[mid] = a.unitId
        if (a.orgs.isNotEmpty()) memberOrgs[mid] = a.orgs
        applies.removeAll { it.id == id }
        addLog("审核通过注册", "人工核验", a.name, "${u.name}；${a.age} 岁；核验人 $by")
        return null
    }

    fun rejectApply(id: Long, reason: String, by: String = "张建国") {
        val a = applies.firstOrNull { it.id == id } ?: return
        applies.removeAll { it.id == id }
        addLog("驳回注册申请", "人工核验", a.name, "$reason（核验人 $by）")
    }

    private fun brigadeOfUnit(u: Unit): String {
        var x: Unit? = u
        while (x != null) {
            if (x.type == "大队") return x.name
            x = unit(x.parentId)
        }
        return ""
    }

    fun addLog(action: String, target: String, detail: String, extra: String = "") {
        logs.add(
            0, Log("12-26 现在", "张建国", action, target,
                if (extra.isBlank()) detail else "$detail · $extra")
        )
    }

    // ---------------- 合并栏目：村务（公告/议事/红白事/公开） ----------------

    data class Feed(
        val id: Long,
        val cat: String,            // 公告 / 议事 / 红白事 / 公开
        val level: String,          // 全村 / 小组
        val org: String,            // 发起主体
        val target: String,         // 全村 / 一组 / 东片
        val title: String,
        val summary: String,
        val at: String,
        val mine: Boolean,          // 我发起的（可撤回）
        val withdrawn: Boolean = false,
        val attach: String = "",    // 附件类型：表格/图片/视频/音频/文件
        val urgent: String = "",    // 提示类型：电费/停水/天气/无
        val status: String = "OPEN",
        val canVote: Boolean = true,
        val scopeText: String = "",
        val votes: Int = 0,
        val pool: Int = 0,
        val voted: Boolean = false,
        val endAt: String = ""
    )

    val feed: List<Feed> = listOf(
        Feed(1, "公告", "全村", "村民委员会", "全村", "关于开展冬季取暖安全排查的通知",
            "本周对独居老人、低保户逐户上门检查一氧化碳报警器", "12-25 08:30", false,
            urgent = "天气", attach = "表格"),
        Feed(2, "公告", "全村", "村股份经济合作社", "全村", "2026 年度集体资产收益分配方案（征求意见稿）",
            "拟按股权比例分配 86.4 万元，每股 215 元", "12-24 16:20", false, attach = "表格"),
        Feed(3, "议事", "全村", "村民委员会", "全村", "村内主干道安装太阳能路灯（一期 40 盏）",
            "单价 1,150 元，上级奖补 3.2 万 + 村自筹 1.4 万", "12-23 09:10", false,
            scopeText = "全村 18 周岁以上村民", votes = 512, pool = 847, endAt = "12-31 18:00", attach = "图片"),
        Feed(4, "议事", "全村", "村股份经济合作社", "合作社成员", "集体鱼塘 2027—2029 年发包方案",
            "整体发包，年租金底价 6.8 万元", "12-23 15:00", false,
            scopeText = "本社在册持股成员（402 人）", votes = 246, pool = 402, endAt = "12-30 18:00"),
        Feed(5, "议事", "全村", "村股份经济合作社", "合作社成员", "闲置厂房出租给外村加工企业（年租 12 万）",
            "租期 5 年，须成员代表大会审议", "12-22 10:00", false,
            scopeText = "本社成员代表（37 人）", votes = 31, pool = 37, canVote = false,
            endAt = "12-28 18:00", attach = "文件"),
        Feed(6, "红白事", "小组", "村民委员会", "一组", "一组王德海父亲丧事（12月27日）",
            "按村规民约简办，不设吹打、不摆流水席，随礼不超过 200 元", "12-25 19:00", true,
            urgent = "无", attach = "图片"),
        Feed(7, "红白事", "小组", "村民委员会", "三组", "三组刘桂英女儿婚宴（1月2日）",
            "婚宴 18 桌，已向村委会报备", "12-24 20:10", false),
        Feed(8, "公开", "全村", "村务监督委员会", "全村", "11 月份村级财务收支审核情况",
            "审核单据 47 张、18.6 万元，退回不合规单据 2 张", "12-20 09:00", false, attach = "表格"),
        Feed(9, "公开", "全村", "村民委员会", "全村", "村内主干道硬化工程决算公示",
            "全长 1.8 公里，总投资 42.6 万元，附决算明细", "12-22 10:05", false, attach = "表格"),
        Feed(10, "公告", "小组", "村民小组", "一组", "一组自来水管维修停水通知（12月27日 8:00—16:00）",
            "请提前接水，老人户由网格员送水", "12-26 07:10", false, urgent = "停水"),
        Feed(11, "公告", "全村", "村民委员会", "全村", "2026 年度城乡居民医保、电费集中催缴",
            "尚有 63 户未缴，请于 12 月 31 日前完成", "12-26 06:30", false, urgent = "电费")
    )

    // ---------------- 议事意见（公开） ----------------

    data class Opinion(val id: Long, val member: String, val group: String, val option: String,
                       val text: String, val at: String)

    val opinions: Map<Long, List<Opinion>> = mapOf(
        3L to listOf(
            Opinion(1, "王德海", "一组", "同意安装", "村口那截最黑，先装这一段就行", "12-23 10:12"),
            Opinion(2, "李秀兰", "一组", "同意安装", "希望装到我家巷口，晚上接孩子看不见路", "12-23 11:40"),
            Opinion(3, "刘桂英", "三组", "先装一半看看效果", "先装 20 盏，看一个冬天耗电和亮度再说", "12-23 14:05"),
            Opinion(4, "孙立军", "二组", "不同意", "钱不如先修西头那座危桥", "12-24 08:22")
        ),
        4L to listOf(
            Opinion(5, "赵国强", "三组", "同意发包", "底价 6.8 万偏低，去年邻村是 8.2 万", "12-24 09:30"),
            Opinion(6, "周文斌", "四组", "提高底价后再议", "建议底价提到 7.5 万并公示投标过程", "12-24 16:45")
        )
    )

    // ---------------- 意见箱（实名、纯文本、可评论） ----------------

    data class IdeaComment(
        val id: Long,
        val name: String,
        val text: String,
        val at: String,
        val mine: Boolean = false
    )

    data class Idea(
        val id: Long,
        val memberId: Long,
        val name: String,
        val group: String,
        val kind: String,           // 意见 / 建议 / 反映问题
        val text: String,
        val at: String,
        val mine: Boolean,
        val comments: List<IdeaComment> = emptyList()
    )

    val ideaKinds = listOf("意见", "建议", "反映问题")

    val ideas = mutableStateListOf(
        Idea(1, 2001, "王德海", "一组", "反映问题",
            "一组东头三盏路灯连续黑了两个月，晚上老人走夜路不安全。已经跟网格员说过两次，还没修。希望能定个期限，修好之前把这个位置先挂个反光警示。",
            "12-26 08:10", false, listOf(
                IdeaComment(1, "李秀兰", "我晚上接孩子也走那段，确实黑。", "12-26 08:22"),
                IdeaComment(2, "张建国", "已转给路灯施工方，本周内先换灯泡。", "12-26 09:05")
            )),
        Idea(2, 2033, "刘桂英", "三组", "建议",
            "建议把每月 5 号的集中缴费改到周末。现在工作日很多人不在家，老人又不会用手机交，来回跑两趟。",
            "12-25 19:40", false, listOf(
                IdeaComment(3, "赵春梅", "赞成，周末人齐，还能顺便把医保一起办。", "12-25 20:02")
            )),
        Idea(3, meId, "张建国", "一组", "意见",
            "村里公共开支的明细建议每月 10 号前挂到公开栏，现在有些账目隔两个月才见，村民容易起疑。",
            "12-24 16:30", true)
    )

    private var ideaSeq = 1000L
    private var commentSeq = 5000L

    /** 发表：实名、纯文本、500 字以内 */
    fun addIdea(kind: String, text: String): String? {
        val t = text.trim()
        if (t.isEmpty()) return "内容不能为空"
        if (t.length > 500) return "超过 500 字上限（当前 ${t.length} 字）"
        val m = me
        ideas.add(
            0,
            Idea(++ideaSeq, m.id, nameOf(m), groupOf(m), kind, t, "12-26 现在", true)
        )
        addLog("发表意见", kind, t.take(20) + if (t.length > 20) "…" else "", "意见箱 · 实名")
        return null
    }

    /** 留言：实名、100 字以内 */
    fun addComment(ideaId: Long, text: String): String? {
        val t = text.trim()
        if (t.isEmpty()) return "留言不能为空"
        if (t.length > 100) return "超过 100 字上限（当前 ${t.length} 字）"
        val i = ideas.indexOfFirst { it.id == ideaId }
        if (i < 0) return "该意见不存在"
        val m = me
        val c = IdeaComment(++commentSeq, nameOf(m), t, "12-26 现在", true)
        ideas[i] = ideas[i].copy(comments = ideas[i].comments + c)
        addLog("意见留言", ideas[i].name, t.take(20), "意见箱 · 实名")
        return null
    }

    /** 删除意见/留言：本人直接删；他人删须村委全体 5 人同意 */
    /** 删除意见/留言的表决体：村两委 5 人 + 村务监督委员会主任，共 6 人 */
    /** 复核职务：村两委 5 人 + 监委会主任，共 6 岗 */
    val reviewerPosts = listOf(
        "村党支部书记", "村委会主任", "村委会副主任", "村委会文书", "村委会妇女主任", "监委会主任"
    )

    /** 复核人：按当前在任职务动态取 6 人（换届换人自动跟着变，不写死姓名） */
    val reviewerSix: List<String>
        get() = reviewerPosts.mapNotNull { key ->
            members.firstOrNull { m -> postsOf(m).any { it.contains(key) } }?.name
        }.distinct().take(6)

    /** 兼容旧引用：等于当前在任的 6 人 */
    val committeeSix: List<String> get() = reviewerSix
    val delVotes = mutableStateMapOf<String, MutableSet<String>>()

    fun voteKeyForIdea(id: Long) = "idea:$id"
    fun voteKeyForComment(ideaId: Long, cid: Long) = "comment:$ideaId:$cid"

    fun deleteIdea(id: Long): String? {
        val i = ideas.indexOfFirst { it.id == id }
        if (i < 0) return "该意见不存在"
        if (ideas[i].mine) {
            val t = ideas[i]
            ideas.removeAt(i)
            addLog("删除意见", t.name, t.text.take(20), "本人删除")
            return null
        }
        val key = voteKeyForIdea(id)
        val v = delVotes.getOrPut(key) { mutableSetOf() }
        if (me.name in reviewerSix) v.add(me.name)
        return if (v.size >= reviewerSix.size) {
            val t = ideas[i]
            ideas.removeAt(i); delVotes.remove(key)
            addLog("删除意见", t.name, t.text.take(20), "村两委+监委会主任共 ${reviewerSix.size} 人同意后删除")
            null
        } else "已提请删除：需村两委 5 人 + 监委会主任共 ${reviewerSix.size} 人同意，当前 ${v.size}/${reviewerSix.size}"
    }

    fun deleteComment(ideaId: Long, cid: Long): String? {
        val i = ideas.indexOfFirst { it.id == ideaId }
        if (i < 0) return "该意见不存在"
        val c = ideas[i].comments.firstOrNull { it.id == cid } ?: return "留言不存在"
        if (c.mine) {
            ideas[i] = ideas[i].copy(comments = ideas[i].comments.filter { it.id != cid })
            addLog("删除留言", c.name, c.text.take(20), "本人删除")
            return null
        }
        val key = voteKeyForComment(ideaId, cid)
        val v = delVotes.getOrPut(key) { mutableSetOf() }
        if (me.name in reviewerSix) v.add(me.name)
        return if (v.size >= reviewerSix.size) {
            ideas[i] = ideas[i].copy(comments = ideas[i].comments.filter { it.id != cid })
            delVotes.remove(key)
            addLog("删除留言", c.name, c.text.take(20), "村委全体同意后删除")
            null
        } else "已提请删除：需村两委 5 人 + 监委会主任共 ${reviewerSix.size} 人同意，当前 ${v.size}/${reviewerSix.size}"
    }

    fun voteCountOf(key: String): Int = delVotes[key]?.size ?: 0

    // ---------------- 服务器与存储（四端客户端，无电脑后台） ----------------

    /** 服务器地址由服务器端探测后生成二维码，客户端扫码写入 */
    const val SERVER_URL = "https://cun.example.cn"
    const val CACHE_BROADCAST_DAYS = 90
    const val CACHE_CHAT_DAYS = 30
    const val MAX_FILE_MB = 10
    const val SERVER_QUOTA_GB = 2.0
    var serverUsedGB by mutableStateOf(1.42)

    // ---------------- 特色提示 ----------------

    data class Alert(
        val id: Long,
        val type: String,           // 电费 / 停水 / 断电 / 天气
        val title: String,
        val detail: String,
        val action: String,
        val on: Boolean = true      // 是否在村务页顶部显示
    )

    val alertTypes = listOf("电费", "停水", "断电", "天气")

    val alerts = mutableStateListOf(
        Alert(1, "电费", "电费催缴", "全村 63 户未缴，涉及金额 8,420 元，12 月 31 日截止", "查看名单"),
        Alert(2, "停水", "计划停水", "12 月 27 日 8:00—16:00 一组管网维修，请提前接水", "已接水"),
        Alert(3, "天气", "寒潮预警", "今夜至明晨 -12℃，风力 6 级，注意水管防冻", "防冻提示")
    )

    private var alertSeq = 10L

    /** 谁能改提示条：超管，或拿到“发起公告”权限的人 */
    fun canEditAlerts(): Boolean = currentAdmin != null || permsOf(meId).contains("发起公告")

    fun addAlert(type: String, title: String, detail: String, action: String): String? {
        if (title.isBlank() || detail.isBlank()) return "标题和内容都要填"
        alerts.add(Alert(++alertSeq, type, title.trim(), detail.trim(), action.trim().ifBlank { "查看" }))
        addLog("设置提示", type, title.trim(), "村务页顶部提示条")
        return null
    }

    fun updateAlert(id: Long, type: String, title: String, detail: String, action: String) {
        val i = alerts.indexOfFirst { it.id == id }
        if (i < 0) return
        val old = alerts[i]
        alerts[i] = old.copy(type = type, title = title.trim(), detail = detail.trim(),
            action = action.trim().ifBlank { "查看" })
        addLog("修改提示", type, title.trim(), "原：${old.title} · ${old.detail.take(16)}")
    }

    fun toggleAlert(id: Long) {
        val i = alerts.indexOfFirst { it.id == id }
        if (i < 0) return
        alerts[i] = alerts[i].copy(on = !alerts[i].on)
        addLog(if (alerts[i].on) "恢复显示" else "隐藏提示", alerts[i].type, alerts[i].title)
    }

    fun removeAlert(id: Long): String? {
        val a = alerts.firstOrNull { it.id == id } ?: return "提示不存在"
        alerts.removeAll { it.id == id }
        addLog("删除提示", a.type, a.title)
        return null
    }

    // ---------------- 聊天 ----------------

    data class Msg(val id: Long, val senderId: Long, val sender: String, val group: String,
                  val content: String, val at: String, val kind: String = "文本",
                  val attach: String = "", val audioPath: String = "", val seconds: Int = 0,
                  val fileName: String = "", val size: Long = 0)

    /** scope：全员可见 / 某小组 / 某职务群 */
    data class Ch(val id: Long, val name: String, val count: Int, val scope: String)

    val channels = listOf(
        Ch(1L, "全村广播", 1123, "全村"),
        Ch(2L, "一组·邻里", 32, "一组"),
        Ch(3L, "二组·邻里", 31, "二组"),
        Ch(4L, "三组·邻里", 32, "三组"),
        Ch(5L, "村两委工作群", 9, "两委"),
        Ch(6L, "合作社理事会", 7, "理事会")
    )

    /** 已退出/删除的会话，仅存本机 */
    val quitChannels = mutableStateListOf<Long>()

    /** 会话请求（需对方同意才建立） */
    val chatRequests = mutableStateListOf(
        Triple(2010L, "王德海", "希望和你建立一对一沟通（关于路灯施工分工）"),
        Triple(2013L, "李秀兰", "希望加入「路灯施工协调」临时群")
    )

    fun quitChannel(id: Long) {
        if (id == 1L) return              // 村级广播不可退出
        if (!quitChannels.contains(id)) quitChannels.add(id)
        chatStore[id]?.clear()            // 退出即删除本机记录
        chatStore.remove(id)
    }

    /** 只显示：全村广播 + 本人所在小组 + 本人所在职务群 */
    fun visibleChannels(m: M = me): List<Ch> = channels.filter { !quitChannels.contains(it.id) }.filter {
        it.id !in left && (it.scope == "全村" || it.scope == groupOf(m) ||
            (it.scope == "两委" && m.posts.any { p -> p.startsWith("村民委员会") || p.startsWith("村党支部") }) ||
            (it.scope == "理事会" && m.posts.any { p -> p.contains("合作社") }))
    }

    val chats: Map<Long, List<Msg>> = mapOf(
        1L to listOf(
            Msg(1, 2005, "李秀兰", "一组", "谁知道明天还停水不？", "12-26 08:12"),
            Msg(2, 2001, "王德海", "一组", "群里通知说上午8点到下午4点，管道维修", "12-26 08:15"),
            Msg(3, meId, "张建国", "一组", "对，水务站的通知我转一下，大家提前接点水", "12-26 08:20"),
            Msg(4, 2033, "刘桂英", "三组", "我家老人腿脚不便，能不能麻烦谁帮接两桶", "12-26 08:31"),
            Msg(5, 2001, "王德海", "一组", "我顺路，一会儿给你送过去", "12-26 08:33"),
            Msg(6, 2033, "刘桂英", "三组", "太谢谢了", "12-26 08:34"),
            Msg(7, 2065, "赵春梅", "二组", "路灯那个表决到几号截止？", "12-26 09:02"),
            Msg(8, meId, "张建国", "一组", "31号下午6点截止，还没表达意见的抓紧", "12-26 09:05"),
            Msg(9, 2027, "孙立军", "二组", "[图片] 西头桥面裂缝", "12-26 09:40", "图片", "图片"),
            Msg(10, 2098, "周文斌", "四组", "[表格] 四组各户人口统计.xlsx", "12-26 10:02", "表格", "表格"),
            Msg(11, 2005, "李秀兰", "一组", "[语音] 我家水表在哪呢", "12-26 10:15", "语音", "", "", 4),
            Msg(12, 2001, "王德海", "一组", "张建国，电费催缴名单里有你家和老刘家，麻烦你带个话。另外明早 8 点停水，一组都受影响。", "12-26 10:32")
        ),
        2L to listOf(
            Msg(11, 2001, "王德海", "一组", "一组的灯装到哪了？", "12-26 08:40"),
            Msg(12, meId, "张建国", "一组", "装到村口了，这两天往东推进", "12-26 08:44"),
            Msg(13, 2005, "李秀兰", "一组", "晚上回来看着亮多了", "12-26 08:50")
        )
    )

    // ---------------- 与我相关的提醒（广播点名 / 催缴名单 / 停水断电 / 待表决） ----------------

    /** 模拟催缴电费名单（真实版由服务器按户下发） */
    val arrears = listOf("张建国", "刘桂英", "王德海")

    data class Reminder(val kind: String, val from: String, val title: String, val detail: String)

    /** 消息提醒：只显示与我有关的待查看事项，并标明来源 */
    fun remindersFor(m: M = me): List<Reminder> {
        val mine = nameOf(m)
        val out = mutableListOf<Reminder>()

        // 1) 村级广播/群里点名提到我
        (chats[1L] ?: emptyList()).filter { it.senderId != m.id && it.content.contains(mine) }.forEach { msg ->
            out.add(
                Reminder("群广播提到我", msg.sender, "「全村广播」里提到了你", msg.content.take(40) + "…")
            )
        }

        // 2) 催缴水电名单里有我
        if (arrears.contains(mine)) {
            out.add(Reminder("催缴电费", "村民委员会", "你在电费催缴名单里", "12 月 31 日截止，可在村务页查看名单与金额"))
        }

        // 3) 停水 / 断电预告涉及我所在小组
        alerts.filter { it.on && (it.type == "停水" || it.type == "断电") && it.detail.contains(groupOf(m)) }
            .forEach { out.add(Reminder("${it.type}预告", "村民委员会", it.title, it.detail)) }

        // 4) 议事还没表达意见（我在此表决池内）
        feed.filter { it.cat == "议事" && !it.voted && it.canVote }.take(2).forEach { f ->
            out.add(Reminder("议事待办", f.org, f.title, "截止 ${f.endAt}，你还没表达意见"))
        }
        return out
    }

    // ---------------- 公开栏（小微权力） ----------------

    data class Ledger(val cat: String, val title: String, val amount: String, val org: String,
                      val at: String, val attach: String)

    val ledgers = listOf(
        Ledger("财务", "11 月村级收支明细（47 笔）", "收入 12.4 万 / 支出 18.6 万", "村民委员会", "12-18", "表格"),
        Ledger("财务", "合作社 2026 年经营收益", "收入 118.6 万 / 可分配 86.4 万", "村股份经济合作社", "12-24", "表格"),
        Ledger("人事", "村民小组长调整", "三组组长由 刘桂英 调整为 赵国强", "村民委员会", "12-10", "文件"),
        Ledger("项目", "主干道硬化工程", "合同 42.6 万 · 决算 42.1 万 · 已验收", "村民委员会", "12-20", "表格"),
        Ledger("项目", "鱼塘发包（在办）", "底价 6.8 万/年 · 招标未开始", "村股份经济合作社", "12-23", "文件"),
        Ledger("决策", "村规民约第三版修订", "已征集 623 人意见 · 待村民会议审议", "村民委员会", "12-16", ""),
        Ledger("救助", "低保、临时救助名单（12 月）", "低保 18 户 · 临时救助 4 户 8,000 元", "村民委员会", "12-15", "表格")
    )

    /** 演示中本人身份为超级管理员（村干部兼监事），用于权限收敛演示 */
    const val isSuper = true

    /** 已退出/已关闭的会话：退出后本机不再出现该聊天及其记录 */
    val left = mutableStateListOf<Long>()

    data class Invite(
        val id: Long,
        val title: String,          // 会话名
        val kind: String,           // 单聊 / 群聊
        val fromName: String,
        val fromGroup: String,
        val at: String,
        val incoming: Boolean,      // true=待我确认；false=我发起的，等对方
        val note: String
    )

    val invites = mutableStateListOf(
        Invite(1, "一组路灯施工协调", "群聊", "王德海", "一组", "12-26 09:30", true,
            "拉了 6 人：王德海、李秀兰、孙立军等"),
        Invite(2, "与 刘桂英 的单聊", "单聊", "刘桂英", "三组", "12-25 20:10", false,
            "已发送，等待对方同意")
    )

    // ---------------- 可变的聊天存储（删除/搜索/导入都改这里） ----------------

    private val chatStore = mutableMapOf<Long, SnapshotStateList<Msg>>()

    fun chatOf(cid: Long): SnapshotStateList<Msg> =
        chatStore.getOrPut(cid) { mutableStateListOf<Msg>().apply { addAll(chats[cid] ?: emptyList()) } }

    /** 退出/删除会话时连同本机记录一起清掉 */
    fun purgeChat(cid: Long) { chatStore.remove(cid) }

    // ---------------- 超级管理员（登录页输入名称与密码，登录后即为三位之一） ----------------

    data class Admin(val name: String, val pass: String, val post: String, val note: String)

    /** 预设的三位超级管理员：名称 + 密码，登录成功即为其中一位 */
    val admins = mutableStateListOf(
        Admin("张建国", "cz2026", "村党支部书记 · 村委会副主任", "村主账号：全村最高权限，可授权他人审核注册"),
        Admin("王德海", "wdb2026", "村民委员会·文书", "第二位：可管理文件、群发通知、审核注册"),
        Admin("李秀兰", "lxl2026", "村民委员会·妇女主任", "第三位：可发起公告、群发通知")
    )

    /** 当前管理员身份；为 null 表示以普通村民身份使用 */
    var currentAdmin by mutableStateOf<Admin?>(null)

    /** 管理员登录：名称与密码都对才成立，返回错误文案或 null */
    fun loginAdmin(name: String, pass: String): String? {
        val n = name.trim(); val pw = pass.trim()
        if (n.isEmpty()) return "请填写管理员名称"
        if (pw.isEmpty()) return "请填写密码"
        val a = admins.firstOrNull { it.name == n } ?: return "没有叫「$n」的管理员，请核对名称"
        if (a.pass != pw) return "密码不正确（连续错误请找村支书重置）"
        currentAdmin = a
        members.firstOrNull { it.name == a.name }?.let { meId = it.id }
        mustChangePass = passChanged[a.name] != true
        addLog("管理员登录", "登录成功", a.name, a.post)
        return null
    }

    /** 首登强制改密：演示版仍留明文提示，但第一次以管理员进入时必须改一次 */
    var mustChangePass by mutableStateOf(false)
    val passChanged = mutableStateMapOf<String, Boolean>()

    /** 改密规则：至少 8 位，且同时含字母和数字；不允许与初始密码相同 */
    fun changeAdminPass(newPass: String): String? {
        val a = currentAdmin ?: return "请先以管理员身份登录"
        val p = newPass.trim()
        if (p.length < 8) return "至少 8 位"
        if (!p.any { it.isLetter() } || !p.any { it.isDigit() }) return "要同时含字母和数字"
        if (p == a.pass) return "不能和当前密码相同"
        val i = admins.indexOfFirst { it.name == a.name }
        if (i >= 0) admins[i] = admins[i].copy(pass = p)
        val nc = admins[i].copy()
        currentAdmin = nc
        passChanged[a.name] = true
        mustChangePass = false
        addLog("管理员登录", "修改密码", a.name, "首次登录强制改密已完成")
        return null
    }

    fun isAdmin(): Boolean = currentAdmin != null

    fun logoutAdmin() {
        val a = currentAdmin ?: return
        addLog("管理员登录", "退出登录", a.name, "回到普通村民身份")
        currentAdmin = null
        meId = 1001L
    }

    // ---------------- 权限 ----------------

    val ALL_PERMS = mutableStateListOf(
        "发起公告", "发起议事", "发起红白事", "发布公开", "审核注册",
        "群发通知", "导出归档", "管理文件", "查看操作记录",
        "调整组织架构", "设置职务", "调整成员位置", "审核封存申请", "言论管理",
        "发起本组公告", "发起本组议事", "本组群发"
    )

    /** 职务 → 默认权限（按职务批量授权，人员变动自动跟着走） */
    val rolePerms = mutableStateMapOf<String, MutableSet<String>>(
        "村民委员会·主任" to mutableSetOf("发起公告", "发起议事", "审核注册", "群发通知"),
        "村民委员会·文书" to mutableSetOf("发起公告", "管理文件", "群发通知"),
        "村民委员会·委员" to mutableSetOf("发起公告"),
        "村党支部·书记" to mutableSetOf("发起公告", "发起议事", "审核注册", "查看操作记录", "言论管理"),
        "村股份经济合作社·理事长" to mutableSetOf("发起议事", "发布公开", "群发通知"),
        "村股份经济合作社·监事" to mutableSetOf("发布公开"),
        "村务监督委员会·主任" to mutableSetOf("查看操作记录", "发布公开", "审核封存申请")
    )

    val GROUP_PERMS = listOf("发起本组公告", "发起本组议事", "本组群发")

    /** 村级以下不设职务，只按小组给权限 */
    fun toggleGroupPerms(mid: Long, unitId: Long, on: Boolean) {
        val m = member(mid) ?: return
        val set = perms.getOrPut(mid) { mutableSetOf() }
        if (on) {
            set.addAll(GROUP_PERMS)
            addLog("授权", "${unitName(unitId)}本组权限", m.name, GROUP_PERMS.joinToString("、"))
        } else {
            set.removeAll(GROUP_PERMS)
            addLog("收回权限", "${unitName(unitId)}本组权限", m.name, "不再可发本组公告/议事、本组群发")
        }
    }

    fun rolePermsOf(m: M): Set<String> = postsOf(m).flatMap { rolePerms[it] ?: emptySet() }.toSet()

    /** 成员 → 已授权限。超级管理员天然全有，不在表里 */
    val perms = mutableStateMapOf<Long, MutableSet<String>>(
        2000L to mutableSetOf("发起公告", "发起议事", "审核注册"),
        2001L to mutableSetOf("发起公告", "发起红白事", "群发通知"),
        2060L to mutableSetOf("发起议事", "发布公开")
    )

    /** 村级以下不设职务：各组联络人只拿“本组范围”的权限 */
    init {
        members.filter { (it.id - 2001L) % 30 == 0L }.forEach { m ->
            if (m.id == meId) return@forEach
            val set = perms.getOrPut(m.id) { mutableSetOf() }
            set.addAll(GROUP_PERMS)
        }
    }

    fun permsOf(id: Long): Set<String> =
        if (id == meId) ALL_PERMS.toSet()
        else ((perms[id] ?: emptySet()) + (member(id)?.let { rolePermsOf(it) } ?: emptySet())).toSet()

    // ---------------- 操作记录 ----------------

    data class Log(val at: String, val actor: String, val action: String, val target: String,
                   val detail: String, val sensitive: Boolean = false)

    val logs = mutableStateListOf<Log>(
        Log("12-26 10:42", "张建国", "审核通过注册", "王庆丰", "人工核验：当面确认，一组，1968 年生"),
        Log("12-26 10:40", "张建国", "授权", "李秀兰", "新增权限：群发通知、发起公告"),
        Log("12-26 09:58", "张建国", "删除聊天记录", "一组·邻里", "按条件删除：7 天前、纯文本，共 43 条"),
        Log("12-26 09:20", "王德海", "发起议事", "路灯安装（一期 40 盏）", "归属村民委员会，表决池=全村成年村民"),
        Log("12-25 21:15", "赵国强", "发布公开", "11 月合作社收益", "附件：收益明细.xlsx"),
        Log("12-25 20:02", "张建国", "撤回公告", "取暖安全排查", "误发重复通知，撤回后村民端不再显示"),
        Log("12-25 16:30", "村务监督委员会", "审核财务", "11 月村级收支", "退回不合规单据 2 张", sensitive = true),
        Log("12-25 09:12", "系统", "设备解绑", "刘桂英", "换机迁移码接管，旧设备置为已解绑")
    )

    // ---------------- 村两委成员（删除成员需其全体同意） ----------------

    data class Vote(val name: String, val post: String, val agree: Boolean)

    val committee = listOf(
        Vote("张建国", "村委会副主任", true),
        Vote("王德海", "村委会委员", true),
        Vote("李秀兰", "村委会委员", false),
        Vote("赵国强", "村党支部书记", false),
        Vote("周文斌", "村党支部委员", false)
    )

    // ---------------- 个人资料（自由字段自己改；实名、年龄要走审批） ----------------

    val memberName = mutableStateMapOf<Long, String>()
    val memberNick = mutableStateMapOf<Long, String>()
    val memberPhone = mutableStateMapOf<Long, String>()
    val memberEmail = mutableStateMapOf<Long, String>()
    val memberSocial = mutableStateMapOf<Long, String>()

    fun nameOf(m: M): String = memberName[m.id] ?: m.name
    fun nickOf(m: M): String = memberNick[m.id] ?: m.name
    fun phoneOf(m: M): String = memberPhone[m.id] ?: m.phone
    fun emailOf(m: M): String = memberEmail[m.id] ?: ""
    fun socialOf(m: M): String = memberSocial[m.id] ?: ""

    /** 昵称、手机、邮箱、社交账号：本人随时改，不涉实名，直接生效 */
    fun saveFreeProfile(mid: Long, nick: String, phone: String, email: String, social: String) {
        val m = member(mid) ?: return
        if (nick.isNotBlank()) memberNick[mid] = nick.trim()
        if (phone.isNotBlank()) memberPhone[mid] = phone.trim()
        memberEmail[mid] = email.trim()
        memberSocial[mid] = social.trim()
        addLog("修改资料", nameOf(m), "昵称/手机/邮箱/社交账号", "本人操作")
    }

    // ---------------- 实名 / 年龄变更申请（须超级管理员同意） ----------------

    data class Req(
        val id: Long,
        val memberId: Long,
        val name: String,
        val field: String,      // 真名 / 年龄
        val from: String,
        val to: String,
        val at: String,
        val note: String
    )

    val editReqs = mutableStateListOf(
        Req(1, 2001, "王德海", "真名", "王德海", "王德海（登记曾用名 王海）", "12-26 09:00",
            "补登曾用名，附户口本照片"),
        Req(2, 2033, "刘桂英", "年龄", "48", "51", "12-26 09:20",
            "当年登记时录错 3 岁，附户口本与身份证")
    )

    private var reqSeq = 100L

    /** 提交变更申请：本人或经办人都不能直接改实名、年龄 */
    fun submitEdit(mid: Long, field: String, to: String, note: String): String? {
        val m = member(mid) ?: return "成员不存在"
        if (to.isBlank()) return "新值不能为空"
        val from = if (field == "真名") nameOf(m) else ageOf(m).toString()
        if (from == to) return "与现有一致，无需变更"
        val id = ++reqSeq
        editReqs.add(0, Req(id, mid, nameOf(m), field, from, to, "12-26 现在", note.ifBlank { "本人提交" }))
        addLog("提交变更申请", nameOf(m), "$field：$from → $to", "待超级管理员同意")
        return null
    }

    /** 超级管理员同意后才真正写入；年龄按“新年龄”换算出生年，之后每年自动 +1 */
    fun approveEdit(id: Long, by: String = "超级管理员"): String? {
        val r = editReqs.firstOrNull { it.id == id } ?: return "申请不存在"
        val m = member(r.memberId) ?: return "成员不存在"
        when (r.field) {
            "真名" -> memberName[r.memberId] = r.to
            "年龄" -> {
                val newAge = r.to.toIntOrNull() ?: return "年龄必须是数字"
                memberBirth[r.memberId] = thisYear - newAge
            }
            else -> return "未知字段"
        }
        editReqs.removeAll { it.id == id }
        addLog("同意变更", nameOf(m), "${r.field}：${r.from} → ${r.to}", "批准人 $by（已写入实名档案）")
        return null
    }

    fun rejectEdit(id: Long, reason: String, by: String = "超级管理员") {
        val r = editReqs.firstOrNull { it.id == id } ?: return
        editReqs.removeAll { it.id == id }
        addLog("驳回变更", r.name, "${r.field}：${r.from} → ${r.to}", "$reason（$by）")
    }

    // ---------------- 群发名单 ----------------

    /** 模拟"从电子表格复制一列姓名粘贴进来"的批量匹配 */
    fun matchNames(raw: String): List<M> {
        val tokens = raw.split('\n', ',', '，', '、', ' ', '\t', ';', '；')
            .map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        val out = mutableListOf<M>()
        for (t in tokens) {
            val hit = members.firstOrNull { it.name == t }
                ?: members.firstOrNull { it.name.contains(t) && t.length >= 2 }
            if (hit != null && out.none { it.id == hit.id }) out.add(hit)
        }
        return out
    }
    // ---------------- 言论管理：清理出格言论、禁言、暂停会话 ----------------

    /** 三种处置：禁言村广播 / 禁言全部聊天 / 禁止发起会话（仍可看，不可说） */
    val MOD_KINDS = listOf("禁言广播", "禁言全部聊天", "禁止发起会话")
    val MOD_DAYS = listOf(1, 3, 7, 30)

    data class Ban(val id: Long, val memberId: Long, val kind: String,
                   val reason: String, val at: String, val until: String, val by: String)

    /** 清理留痕：删了哪条、谁删的、为什么 */
    data class ModRec(val at: String, val actor: String, val action: String,
                      val target: String, val reason: String)

    var banSeq = 100L

    val bans = mutableStateListOf<Ban>(
        Ban(1L, 2105L, "禁言广播", "在村广播里连续转发与村务无关的广告链接", "12-24 20:10",
            "12-31 20:10（7 天）", "张建国")
    )

    val modRecs = mutableStateListOf<ModRec>(
        ModRec("12-24 20:12", "张建国", "删除消息", "陈立冬 · 全村广播", "广告刷屏，已电话告知本人")
    )

    fun bansOf(id: Long) = bans.filter { it.memberId == id }

    fun isMutedAll(id: Long) = bans.any { it.memberId == id && it.kind == "禁言全部聊天" }
    fun isMutedBroadcast(id: Long) = bans.any { it.memberId == id && it.kind == "禁言广播" }
    fun isBlockedNewChat(id: Long) = bans.any { it.memberId == id && it.kind == "禁止发起会话" }

    /** 这个人在这个会话里还能不能说话 */
    fun canSpeak(chId: Long, id: Long): Boolean =
        if (isMutedAll(id)) false else !(chId == 1L && isMutedBroadcast(id))

    /** 被限制时给本人的提示语 */
    fun muteTip(chId: Long, id: Long): String? {
        val b = bans.firstOrNull { it.memberId == id && (it.kind == "禁言全部聊天" || (chId == 1L && it.kind == "禁言广播")) }
            ?: return null
        return "你已被管理员限制发言（${b.kind}），截至 ${b.until}。原因：${b.reason}。有异议可到意见箱实名反映。"
    }

    fun addBan(memberId: Long, kind: String, reason: String, days: Int) {
        val m = member(memberId) ?: return
        banSeq += 1
        val by = currentAdmin?.name ?: "管理员"
        val r = reason.ifBlank { "未填写原因" }
        bans.add(Ban(banSeq, memberId, kind, r, "今天", "今天起 $days 天", by))
        modRecs.add(0, ModRec("今天", by, kind, m.name, r))
        addLog(kind, m.name, "$r（$days 天）")
    }

    fun liftBan(id: Long) {
        val b = bans.firstOrNull { it.id == id } ?: return
        bans.remove(b)
        val by = currentAdmin?.name ?: "管理员"
        modRecs.add(0, ModRec("今天", by, "解除限制", "${member(b.memberId)?.name ?: ""} · ${b.kind}", "经核实后解除"))
        addLog("解除限制", member(b.memberId)?.name ?: "", b.kind)
    }

    /** 被管理员删除的消息：按「会话-消息」定位，正文不再显示，只留删除说明 */
    val deletedMsgs = mutableStateListOf<String>()
    val delNote = mutableStateMapOf<String, String>()

    fun msgKey(chId: Long, msgId: Long) = "$chId-$msgId"

    fun isDeleted(chId: Long, msgId: Long) = deletedMsgs.contains(msgKey(chId, msgId))

    fun delReason(chId: Long, msgId: Long): String = delNote[msgKey(chId, msgId)] ?: "违反村规民约"

    /** 管理员删除某条聊天消息（村广播与各群都适用），原文不再显示，处置留痕 */
    fun deleteMsg(chId: Long, msgId: Long, sender: String, channel: String, reason: String) {
        val k = msgKey(chId, msgId)
        if (!deletedMsgs.contains(k)) deletedMsgs.add(k)
        val r = reason.ifBlank { "违反村规民约" }
        delNote[k] = r
        markDeleted(r, sender, channel, r)
    }

    /** 管理员删除某条消息：正文替换为留痕说明，原文不再显示 */
    fun markDeleted(content: String, sender: String, channel: String, reason: String) {
        val by = currentAdmin?.name ?: "管理员"
        modRecs.add(0, ModRec("今天", by, "删除消息", "$sender · $channel",
            if (reason.isBlank()) "未填写原因" else reason))
        addLog("删除消息", "$sender · $channel", reason.ifBlank { "未填写原因" })
    }

}

/** ==================== 会话（一对一 / 群聊）生命周期 ====================
 * state：已建立 / 待我确认 / 待对方确认 / 已关闭
 * 一对一和群聊都必须对方先同意才成立；退出即删除本机记录；全村广播不可退出。
 */
object Sessions {

    data class S(
        val id: Long,
        val name: String,
        val kind: String,          // 一对一 / 群聊 / 广播
        val state: String,          // 已建立 / 待我确认 / 待对方确认 / 已关闭
        val owner: Long,            // 群主 / 发起人
        val peer: String = "",      // 一对一对方昵称
        val members: Int = 2,
        val note: String = "",
        val locked: Boolean = false, // 村级广播
        val idleDays: Int = 0        // 距最近一条消息的天数（临时群静默计时）
    )

    val list = mutableStateListOf(
        S(1, "全村广播", "广播", "已建立", 0, members = 1123,
            note = "村级广播：全员必读，不可退出、不可删除", locked = true),
        S(2, "一组·邻里", "群聊", "已建立", 1001, members = 32, note = "本组固定群"),
        S(5, "村两委工作群", "群聊", "已建立", 1001, members = 9, note = "仅两委成员"),
        S(6, "合作社理事会", "群聊", "已建立", 2002, members = 7, note = "仅理事会成员"),
        S(101, "王德海", "一对一", "已建立", 2001, peer = "王德海", members = 2),
        // 我发起、等对方同意
        S(102, "赵国强", "一对一", "待对方确认", 1001, peer = "赵国强", members = 2,
            note = "已发出会话请求，等待对方同意"),
        S(103, "路灯施工协调（临时群）", "群聊", "待对方确认", 1001, members = 6,
            note = "邀请 5 人，已有 2 人同意，3 人待确认"),
        // 别人邀请我
        S(104, "李秀兰", "一对一", "待我确认", 2005, peer = "李秀兰", members = 2,
            note = "李秀兰 请求与你单独会话"),
        S(105, "西头危桥维修议事群", "群聊", "待我确认", 2003, members = 8,
            note = "刘桂英 邀请你加入，说明：商量西头桥面维修"),
        // 已关闭
        S(106, "2026年春节筹备（已结束）", "群聊", "已关闭", 1001, members = 11,
            note = "群主已关闭，仅可查看历史，不可再发言"),
        // 30 天静默被系统解散的临时群（服务器缓存已整群清除）
        S(107, "秋收帮工互助（临时群）", "群聊", "已关闭", 2003, members = 9,
            note = "30 天无新聊天，已自动解散，服务器缓存已整群清除", idleDays = 31)
    )

    /** 临时群静默上限：30 天没有新聊天就自动解散并清服务器缓存 */
    const val TEMP_GROUP_IDLE_DAYS = 30

    /** 系统巡检：把静默超期的临时群解散（村级广播与固定群不受影响） */
    fun sweepIdleGroups(): Int {
        if (list.none { !it.locked && it.kind == "群聊" && it.idleDays >= TEMP_GROUP_IDLE_DAYS && it.state == "已建立" }) return 0
        var n = 0
        list.indices.forEach { i ->
            val s = list[i]
            if (!s.locked && s.kind == "群聊" && s.state == "已建立" && s.idleDays >= TEMP_GROUP_IDLE_DAYS) {
                list[i] = s.copy(
                    state = "已关闭",
                    note = "$TEMP_GROUP_IDLE_DAYS 天无新聊天，已自动解散，服务器缓存已整群清除"
                )
                Demo2.purgeChat(s.id)
                n += 1
            }
        }
        return n
    }

    fun byId(id: Long) = list.firstOrNull { it.id == id }
    fun established() = list.filter { it.state == "已建立" }
    fun incoming() = list.filter { it.state == "待我确认" }
    fun outgoing() = list.filter { it.state == "待对方确认" }
    fun closed() = list.filter { it.state == "已关闭" }

    fun accept(id: Long) {
        val i = list.indexOfFirst { it.id == id }
        if (i >= 0) list[i] = list[i].copy(state = "已建立", note = "对方已同意，会话已建立")
    }
    fun reject(id: Long) {
        val i = list.indexOfFirst { it.id == id }
        if (i >= 0) list.removeAt(i)
        Demo2.purgeChat(id)
    }
    fun leave(id: Long) {
        val s = byId(id) ?: return
        if (s.locked) return
        list.removeAll { it.id == id }
        Demo2.purgeChat(id)
    }
    fun close(id: Long) {
        val i = list.indexOfFirst { it.id == id }
        if (i >= 0 && !list[i].locked) list[i] = list[i].copy(state = "已关闭", note = "群主已关闭该群")
    }
}
