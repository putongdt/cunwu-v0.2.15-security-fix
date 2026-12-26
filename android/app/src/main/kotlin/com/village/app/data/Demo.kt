package com.village.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * 演示数据：不需要服务器，内置一个 1123 人的模拟村。
 * 只用于审阅功能架构，正式包（-Pdemo=false）不包含此逻辑。
 */
object Demo {

    const val DISCLAIMER =
        "本次表决为协商性意见收集，不构成村民会议或村民代表会议决议，不作为村务决策的法定依据。"

    // 状态：已表达过的议题 id（演示里可交互）
    private val votedIds = mutableSetOf<Long>(3L, 4L)
    private val chatStore = HashMap<Long, MutableList<JSONObject>>()

    /** 返回 null 表示不拦截，走真实网络 */
    fun handle(method: String, path: String, body: JSONObject?): JSONObject? {
        return when {
            path.startsWith("/api/me") -> me()
            path.startsWith("/api/presence/summary") -> JSONObject().put("online", 213)
            path.startsWith("/api/presence") -> JSONObject().put("online", true)
            path.startsWith("/api/notices/") -> {
                val id = path.removePrefix("/api/notices/").substringBefore("/").toLongOrNull() ?: 0
                noticeDetail(id)
            }
            path.startsWith("/api/notices") -> JSONObject().put("list", notices())
            path.startsWith("/api/agendas/") && method == "POST" -> vote(path, body)
            path.startsWith("/api/agendas/") -> {
                val id = path.removePrefix("/api/agendas/").substringBefore("/").toLongOrNull() ?: 0
                agendaDetail(id)
            }
            path.startsWith("/api/agendas") -> JSONObject().put("list", agendas())
            path.contains("/messages") && method == "POST" -> {
                val cid = path.removePrefix("/api/channels/").substringBefore("/").toLongOrNull() ?: 0
                postMessage(cid, body?.optString("content").orEmpty())
            }
            path.contains("/messages") -> {
                val cid = path.removePrefix("/api/channels/").substringBefore("/").toLongOrNull() ?: 0
                JSONObject().put("list", messages(cid))
            }
            path.startsWith("/api/channels") -> JSONObject().put("list", channels())
            path.startsWith("/api/review/pending-devices") -> JSONObject().put("list", pendingDevices())
            path.startsWith("/api/review/pending") -> JSONObject().put("list", pendingMembers())
            path.startsWith("/api/auth/migrate-code") -> JSONObject().put("code", "648213")
            path.startsWith("/api/auth/logout") -> JSONObject()
            path.startsWith("/api/orgs") -> JSONObject().put("list", orgs())
            else -> JSONObject()
        }
    }

    // ---------------- 我 ----------------

    private fun me(): JSONObject = JSONObject().apply {
        put("id", 1001)
        put("nickname", "张建国")
        put("realName", "张建国")
        put("age", 56)
        put("gender", 1)
        put("phoneMasked", "138****6621")
        put("groupId", 1)
        put("groupName", "一组")
        put("isAuditor", true)
        put("auditorScope", "GROUP")
        put("auditorGroups", "一组、二组")
        put("isShareholder", true)
        put("shareCount", 12)
        put("postList", JSONArray().apply {
            put(p("村党支部", "委员"))
            put(p("村民委员会", "副主任"))
            put(p("村股份经济合作社", "监事"))
        })
    }

    private fun p(org: String, post: String) = JSONObject().put("org", org).put("post", post)

    // ---------------- 公告 ----------------

    private fun notices(): JSONArray {
        fun n(id: Long, org: String, title: String, summary: String, level: String, at: String,
              read: Boolean, receipt: Boolean, readCount: Int, content: String) =
            JSONObject().apply {
                put("id", id); put("org", org); put("title", title); put("summary", summary)
                put("level", level); put("publishedAt", at); put("read", read)
                put("needReceipt", receipt); put("readCount", readCount); put("content", content)
            }

        return JSONArray().apply {
            put(n(1, "村民委员会", "关于开展冬季取暖安全排查的通知",
                "本周对全村独居老人、低保户逐户上门检查一氧化碳报警器", "IMPORTANT",
                "2026-12-25 08:30", false, true, 486,
                "各村民小组：\n\n入冬以来气温持续走低，为防止一氧化碳中毒事故，村两委决定即日起开展取暖安全排查。\n\n一、排查范围\n全村所有使用煤炉、炭火取暖的住户，重点是独居老人、低保户、残疾人家庭。\n\n二、时间安排\n12月25日至12月31日，由各小组长带队逐户上门。\n\n三、排查内容\n1. 一氧化碳报警器是否安装、是否有效；\n2. 烟道是否通畅、有无堵塞倒灌；\n3. 室内通风情况。\n\n四、注意事项\n发现报警器损坏的，现场登记，由村委会统一采购更换，费用从村集体公益金列支。\n\n村民委员会\n2026年12月25日"))
            put(n(2, "村股份经济合作社", "2026年度集体资产收益分配方案（征求意见稿）",
                "拟按股权比例分配可分配收益 86.4 万元，附分配明细", "IMPORTANT",
                "2026-12-24 16:20", false, true, 372,
                "各位成员：\n\n经合作社理事会研究，现将2026年度可分配收益分配方案公布如下，请各成员审阅。\n\n一、可分配收益总额\n864,000 元（已扣除公积金、公益金及下年度生产预留）。\n\n二、分配方式\n按成员持有股权比例分配，每股 215 元。\n\n三、股权基数\n在册成员 402 人，总股权 4,018 股。\n\n四、发放时间\n经成员大会审议通过后，于春节前通过银行代发到户。\n\n五、异议渠道\n对本人股权数有异议的，请于12月31日前到合作社办公室核对股权台账。\n\n村股份经济合作社理事会\n2026年12月24日"))
            put(n(3, "村民委员会", "村内主干道硬化工程完工公示",
                "全长 1.8 公里，总投资 42.6 万元，附决算明细", "NORMAL",
                "2026-12-22 10:05", true, false, 604,
                "村内主干道（村口至四组桥头）硬化工程已于12月20日完工验收。\n\n全长 1.8 公里，路面宽 4.5 米，C30 混凝土厚度 20 厘米。\n\n资金来源：上级补助 30 万元，村集体自筹 12.6 万元。\n\n决算明细已张贴于村务公开栏，同时在“财务公开”中可查。\n\n村民委员会\n2026年12月22日"))
            put(n(4, "村务监督委员会", "11月份村级财务收支审核情况",
                "本月审核单据 47 张，退回不合规单据 2 张", "NORMAL",
                "2026-12-20 09:00", true, false, 318,
                "监委会于12月18日对11月份村级财务收支进行了集中审核。\n\n一、审核单据 47 张，金额 18.6 万元。\n\n二、退回不合规单据 2 张：\n1. 一张餐饮发票无事由、无经办人签字；\n2. 一张办公用品发票金额与清单不符。\n\n三、建议\n今后单笔 2000 元以上支出须附明细清单及两名以上经办人签字。\n\n村务监督委员会\n2026年12月20日"))
            put(n(5, "村民委员会", "关于做好春节前环境卫生整治的安排",
                "各组分片包干，1月10日前完成", "NORMAL",
                "2026-12-18 15:40", true, false, 552,
                "春节前集中开展环境卫生整治，具体分工如下：\n\n一组：村口至村委会路段；\n二组：文化广场及周边；\n三组：河道两岸；\n四组：进村道路及垃圾中转点。\n\n请各组于1月10日前完成，村委会组织检查评比。\n\n村民委员会\n2026年12月18日"))
            put(n(6, "村党支部", "12月份主题党日活动通知",
                "12月28日上午9点，党员活动室", "NORMAL",
                "2026-12-16 11:00", true, false, 41,
                "全体党员：\n\n定于12月28日（周日）上午9:00在党员活动室开展主题党日活动。\n\n内容：\n1. 集中学习；\n2. 讨论今冬明春重点工作；\n3. 党员联系户走访情况汇报。\n\n请全体党员准时参加，因故不能参加的须提前请假。\n\n村党支部\n2026年12月16日"))
        }
    }

    private fun noticeDetail(id: Long): JSONObject {
        val list = notices()
        for (i in 0 until list.length()) {
            val o = list.optJSONObject(i) ?: continue
            if (o.optLong("id") == id) {
                o.put("read", true)
                return o
            }
        }
        return JSONObject()
    }

    // ---------------- 议事 ----------------

    private fun agendas(): JSONArray = JSONArray().apply {
        put(agenda(1, "村民委员会", "村内主干道安装太阳能路灯（一期 40 盏）",
            "拟在主路沿线安装 40 盏，单价 1,150 元，资金来源为上级奖补", "OPEN",
            "VILLAGER", "全村 18 周岁以上村民", 512, 847, "2026-12-31 18:00", true))
        put(agenda(2, "村股份经济合作社", "集体鱼塘 2027—2029 年发包方案",
            "拟整体发包给本村养殖户，年租金底价 6.8 万元", "OPEN",
            "ORG_MEMBER", "本社在册持股成员", 246, 402, "2026-12-30 18:00", true))
        put(agenda(3, "村股份经济合作社", "2026 年度收益分配方案是否同意",
            "按每股 215 元分配，已在公告栏公示明细", "OPEN",
            "ORG_MEMBER", "本社在册持股成员", 388, 402, "2026-12-29 18:00", true))
        put(agenda(4, "村民委员会", "《村规民约》修订稿（第三版）",
            "新增红白事简办、停车管理、宠物管理等条款", "CLOSED",
            "VILLAGER", "全村 18 周岁以上村民", 623, 847, "2026-12-15 18:00", true))
        put(agenda(5, "村股份经济合作社", "闲置厂房出租给外村加工企业（年租 12 万元）",
            "租期 5 年，需成员代表大会审议", "OPEN",
            "REPRESENTATIVE", "本社成员代表（37 人）", 31, 37, "2026-12-28 18:00", true))
        put(agenda(6, "村民委员会", "是否在村内建设电动自行车集中充电棚",
            "拟利用文化广场西侧空地建设，投资约 9.6 万元", "OPEN",
            "VILLAGER", "全村 18 周岁以上村民", 187, 847, "2027-01-05 18:00", true))
    }

    private fun agenda(
        id: Long, org: String, title: String, summary: String, status: String,
        scope: String, scopeText: String, voted: Int, pool: Int, endAt: String, canVote: Boolean
    ): JSONObject {
        val optLabels = when (id) {
            1L -> listOf("同意安装", "不同意", "先装一半看看效果")
            2L -> listOf("同意发包", "不同意", "提高底价后再议")
            3L -> listOf("同意", "不同意", "对本人股权数有异议")
            4L -> listOf("同意修订稿", "不同意", "需再修改")
            5L -> listOf("同意出租", "不同意", "缩短租期至 3 年")
            else -> listOf("同意建设", "不同意", "选址另议")
        }
        val isVoted = votedIds.contains(id)
        val counts = when (id) {
            1L -> intArrayOf(386, 71, 55)
            2L -> intArrayOf(178, 42, 26)
            3L -> intArrayOf(344, 19, 25)
            4L -> intArrayOf(498, 76, 49)
            5L -> intArrayOf(24, 5, 2)
            else -> intArrayOf(121, 40, 26)
        }
        val total = counts.sum()
        val options = JSONArray().apply {
            optLabels.forEachIndexed { i, label ->
                put(JSONObject().apply {
                    put("id", id * 100 + i + 1)
                    put("label", label)
                    put("count", counts[i])
                    put("percent", if (total == 0) "0%" else "${counts[i] * 100 / total}%")
                })
            }
        }
        val rate = if (pool == 0) "0%" else String.format("%.1f%%", total * 100.0 / pool)
        return JSONObject().apply {
            put("id", id)
            put("org", org)
            put("title", title)
            put("summary", summary)
            put("status", status)
            put("scope", scope)
            put("scopeText", scopeText)
            put("voterPool", pool)
            put("votes", total)
            put("totalVotes", total)
            put("activeMembers", pool)
            put("participationRate", rate)
            put("voted", isVoted)
            put("canVote", canVote)
            put("endAt", endAt)
            put("disclaimer", DISCLAIMER)
            put("options", options)
            put("content", contentOf(id))
        }
    }

    private fun contentOf(id: Long): String = when (id) {
        1L -> "为解决村内夜间照明不足问题，拟在主路沿线安装太阳能路灯 40 盏。\n\n" +
            "一、规格\n6 米杆、60W 光伏板、锂电池储能，单价 1,150 元（含安装）。\n\n" +
            "二、资金来源\n上级“美丽乡村”奖补资金 3.2 万元，村集体自筹 1.4 万元。\n\n" +
            "三、安装位置\n村口至四组桥头，间隔约 45 米，弯道处加密。\n\n" +
            "四、维护\n质保 3 年，之后由村集体统一维护，每年约 2,000 元。\n\n" +
            "本次征集用于了解村民意愿倾向，最终是否实施及实施范围，按村民会议程序决定。"
        2L -> "村集体鱼塘（约 42 亩）现行承包合同将于 2026 年底到期，现就新一轮发包方案征求意见。\n\n" +
            "一、发包方式\n整体发包，不拆分。\n\n" +
            "二、承包期限\n3 年（2027年1月—2029年12月）。\n\n" +
            "三、租金底价\n年租金 6.8 万元，一次性缴清当年租金。\n\n" +
            "四、同等条件优先\n本社成员在同等条件下优先承包。\n\n" +
            "五、特别说明\n本事项属集体资产经营事项，仅本社在册持股成员有表决权，全村村民不参与本项表决。"
        3L -> "2026 年度可分配收益 864,000 元，拟按股权比例分配。\n\n" +
            "一、总股本\n4,018 股，在册成员 402 人。\n\n" +
            "二、每股分配\n215 元。\n\n" +
            "三、发放方式\n经成员大会审议通过后，春节前银行代发到户。\n\n" +
            "四、股权异议\n对本户股权数有异议的，12月31日前到合作社办公室核对台账。"
        4L -> "现行《村规民约》为 2021 年版，现修订第三版，主要变化：\n\n" +
            "1. 红白事：婚宴不超过 20 桌，丧事不超过 15 桌，随礼不超过 200 元；\n" +
            "2. 停车：主干道两侧禁止长期停放，节假日开放文化广场临时停车；\n" +
            "3. 宠物：大型犬须拴养，外出须牵绳，粪便自行清理；\n" +
            "4. 环境：禁止向河道倾倒垃圾，违者承担清理费用。\n\n" +
            "修订稿全文已张贴于村务公开栏。"
        5L -> "村东闲置厂房（原粮站，建筑面积约 860 平方米）拟出租给邻村一家农产品加工企业。\n\n" +
            "一、租期\n5 年，自 2027 年 2 月起。\n\n" +
            "二、租金\n年租金 12 万元，每年递增 3%。\n\n" +
            "三、用途\n农产品初加工，不得改变房屋主体结构，不得从事有污染的加工项目。\n\n" +
            "四、本事项属集体资产重大处置，按章程须经成员代表大会审议，本次征集面向成员代表。"
        else -> "村内电动自行车保有量已超过 180 辆，楼道充电、飞线充电现象普遍，存在消防隐患。\n\n" +
            "一、选址\n文化广场西侧空地，占地约 120 平方米。\n\n" +
            "二、规模\n60 个充电位，配消防喷淋、烟感、监控。\n\n" +
            "三、投资\n约 9.6 万元，拟申请消防专项补助 4 万元，村集体承担 5.6 万元。\n\n" +
            "四、收费\n按电费成本收取，约 1 元/4 小时。"
    }

    private fun agendaDetail(id: Long): JSONObject {
        val arr = agendas()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optLong("id") == id) return o
        }
        return JSONObject()
    }

    private fun vote(path: String, body: JSONObject?): JSONObject {
        val id = path.removePrefix("/api/agendas/").substringBefore("/").toLongOrNull() ?: 0
        votedIds.add(id)
        return JSONObject().put("ok", true)
    }

    // ---------------- 消息 ----------------

    private fun channels(): JSONArray = JSONArray().apply {
        put(JSONObject().put("id", 1).put("name", "全村广播").put("type", "VILLAGE"))
        put(JSONObject().put("id", 2).put("name", "一组·邻里").put("type", "GROUP"))
        put(JSONObject().put("id", 3).put("name", "二组·邻里").put("type", "GROUP"))
        put(JSONObject().put("id", 4).put("name", "三组·邻里").put("type", "GROUP"))
        put(JSONObject().put("id", 5).put("name", "四组·邻里").put("type", "GROUP"))
    }

    private fun messages(cid: Long): JSONArray {
        val cached = chatStore[cid]
        if (cached != null) return JSONArray(cached)
        val seed = when (cid) {
            1L -> listOf(
                "李秀兰" to "谁知道明天还停水不？",
                "王德海" to "群里通知说上午8点到下午4点，管道维修",
                "张建国" to "对，水务站的通知我转一下，大家提前接点水",
                "刘桂英" to "我家老人腿脚不便，能不能麻烦谁帮接两桶",
                "王德海" to "我顺路，一会儿给你送过去",
                "刘桂英" to "太谢谢了",
                "赵春梅" to "问一下，路灯那个投票到几号截止？",
                "张建国" to "31号下午6点截止，还没表达意见的抓紧",
                "孙立军" to "合作社鱼塘发包那个我也能投不？",
                "张建国" to "那个只有持股成员能投，你户口在但股权还没定，等理事会核完就行",
                "孙立军" to "明白了"
            )
            2L -> listOf(
                "王德海" to "一组的路灯装到哪了？",
                "张建国" to "装到村口了，这两天往东推进",
                "李秀兰" to "晚上回来看着亮多了"
            )
            else -> listOf("（本组暂无新消息）" to "")
        }
        val arr = JSONArray()
        seed.forEachIndexed { i, (name, text) ->
            arr.put(JSONObject().apply {
                put("id", cid * 1000 + i)
                put("senderId", if (name == "张建国") 1001 else 2000 + i)
                put("senderName", name)
                put("content", text)
                put("createdAt", "2026-12-25 1${i % 10}:0${i % 6}")
            })
        }
        chatStore[cid] = (0 until arr.length()).map { arr.getJSONObject(it) }.toMutableList()
        return arr
    }

    private fun postMessage(cid: Long, content: String): JSONObject {
        val list = chatStore.getOrPut(cid) { mutableListOf() }
        list.add(JSONObject().apply {
            put("id", System.currentTimeMillis())
            put("senderId", 1001)
            put("senderName", "张建国")
            put("content", content)
            put("createdAt", "刚刚")
        })
        return JSONObject().put("ok", true)
    }

    // ---------------- 审核 ----------------

    private fun pendingMembers(): JSONArray = JSONArray().apply {
        put(pm(3001, "孙小燕", "一组", 1994, "159****3382", "昨天 18:20"))
        put(pm(3002, "王庆丰", "一组", 1968, "138****9071", "昨天 09:15"))
        put(pm(3003, "李梦", "二组", 2001, "177****2245", "前天 20:40"))
        put(pm(3004, "赵国强", "二组", 1975, "135****6688", "前天 14:02"))
    }

    private fun pm(id: Long, name: String, group: String, year: Int, phone: String, at: String) =
        JSONObject().apply {
            put("id", id); put("realName", name); put("groupName", group)
            put("birthYear", year); put("age", 2026 - year)
            put("phoneMasked", phone); put("applyAt", at); put("status", "PENDING")
        }

    private fun pendingDevices(): JSONArray = JSONArray().apply {
        put(JSONObject().put("deviceId", "dev-a1b2c3").put("memberName", "刘桂英")
            .put("deviceName", "Redmi Note 12").put("applyAt", "今天 07:40"))
        put(JSONObject().put("deviceId", "dev-d4e5f6").put("memberName", "孙立军")
            .put("deviceName", "vivo Y31s").put("applyAt", "昨天 21:10"))
    }

    // ---------------- 组织 ----------------

    private fun orgs(): JSONArray = JSONArray().apply {
        put(JSONObject().put("id", 1).put("name", "村党支部").put("orgType", "PARTY").put("members", 41))
        put(JSONObject().put("id", 2).put("name", "村民委员会").put("orgType", "AUTONOMY").put("members", 5))
        put(JSONObject().put("id", 3).put("name", "村股份经济合作社").put("orgType", "ECONOMIC")
            .put("members", 402).put("shareholders", 402).put("shares", 4018))
        put(JSONObject().put("id", 4).put("name", "村务监督委员会").put("orgType", "SUPERVISE").put("members", 3))
    }
}
