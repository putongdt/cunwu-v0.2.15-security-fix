package com.village.v2

import com.village.model.AdminUser
import com.village.model.Channel
import com.village.model.Member
import com.village.repo.AdminUserRepository
import com.village.repo.ChannelRepository
import com.village.repo.MemberRepository
import com.village.repo.VGroupRepository
import com.village.model.VGroup
import com.village.v2.model.*
import com.village.v2.repo.*
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 演示/首次部署种子数据（profile=demo 时执行，库为 H2 文件库）
 *
 * 目的：让审核者不需要手搭一整套组织架构就能把服务跑起来看接口。
 * 结构与演示版 App 的模拟数据一致：村 → 东片/西片 → 一二三四组，四类组织挂在村下。
 */
@Component
@Profile("demo")
class DemoSeed(
    private val unitRepo: UnitNodeRepository,
    private val memberUnitRepo: MemberUnitRepository,
    private val postRepo: PostCatalogRepository,
    private val rolePermRepo: RolePermRepository,
    private val memberRepo: MemberRepository,
    private val adminRepo: AdminUserRepository,
    private val groupRepo: VGroupRepository,
    private val channelRepo: ChannelRepository,
    private val feedRepo: FeedItemRepository,
    private val optionRepo: FeedOptionRepository,
    private val alertRepo: AlertRepository,
    private val ideaRepo: IdeaRepository,
    private val ledgerRepo: LedgerRepository,
    private val sessionRepo: ChatSessionRepository,
    private val sessionMemberRepo: SessionMemberRepository
) : ApplicationRunner {

    private val enc = BCryptPasswordEncoder()

    @Transactional
    override fun run(args: ApplicationArguments) {
        if (unitRepo.count() > 0) return

        // ---------- 组织单元 ----------
        val village = unitRepo.save(UnitNode(name = "示例村", type = "VILLAGE", sort = 0))
        val east = unitRepo.save(UnitNode(name = "东片", type = "SECTION", parentId = village.id!!, sort = 1))
        val west = unitRepo.save(UnitNode(name = "西片", type = "SECTION", parentId = village.id!!, sort = 2))
        val g1 = unitRepo.save(UnitNode(name = "一组", type = "GROUP", parentId = east.id!!, sort = 1))
        val g2 = unitRepo.save(UnitNode(name = "二组", type = "GROUP", parentId = east.id!!, sort = 2))
        val g3 = unitRepo.save(UnitNode(name = "三组", type = "GROUP", parentId = west.id!!, sort = 3))
        val g4 = unitRepo.save(UnitNode(name = "四组", type = "GROUP", parentId = west.id!!, sort = 4))
        val party = unitRepo.save(UnitNode(name = "村党支部", type = "ORG", parentId = village.id!!, orgKind = "PARTY", sort = 11))
        val vc = unitRepo.save(UnitNode(name = "村民委员会", type = "ORG", parentId = village.id!!, orgKind = "AUTONOMY", sort = 12))
        val coop = unitRepo.save(UnitNode(name = "村股份经济合作社", type = "ORG", parentId = village.id!!, orgKind = "ECONOMIC", shareholding = 1, sort = 13))
        val sup = unitRepo.save(UnitNode(name = "村务监督委员会", type = "ORG", parentId = village.id!!, orgKind = "SUPERVISE", sort = 14))

        // 兼容旧接口：同步一份 vgroup
        listOf(g1, g2, g3, g4).forEachIndexed { i, u ->
            groupRepo.save(VGroup(villageId = 1, name = u.name, sort = i + 1))
        }

        // ---------- 职务目录（只到村级） ----------
        listOf(
            "村党支部书记" to 1, "村委会主任" to 1, "村股份经济合作社理事长" to 1,
            "村务监督委员会主任" to 1, "村委会副主任" to 0, "村委会文书" to 0,
            "村委会妇女主任" to 0, "村民兵连长" to 0, "村报账员" to 0, "村委委员" to 0
        ).forEachIndexed { i, (name, exclusive) ->
            postRepo.save(PostCatalog(name = name, exclusive = exclusive, sort = i + 1))
        }

        // ---------- 默认职务权限 ----------
        val roleDefaults = mapOf(
            "村党支部书记" to listOf(Perms.POST_NOTICE, Perms.POST_AGENDA, Perms.REVIEW_REGISTER, Perms.VIEW_LOGS, Perms.BROADCAST),
            "村委会主任" to listOf(Perms.POST_NOTICE, Perms.POST_AGENDA, Perms.REVIEW_REGISTER, Perms.BROADCAST, Perms.PUBLISH_PUBLIC),
            "村股份经济合作社理事长" to listOf(Perms.POST_NOTICE, Perms.PUBLISH_PUBLIC, Perms.BROADCAST),
            "村务监督委员会主任" to listOf(Perms.VIEW_LOGS, Perms.REVIEW_SEAL, Perms.PUBLISH_PUBLIC),
            "村委会文书" to listOf(Perms.POST_NOTICE, Perms.MANAGE_FILE, Perms.BROADCAST),
            "村委会妇女主任" to listOf(Perms.POST_NOTICE, Perms.POST_EVENT),
            "村报账员" to listOf(Perms.PUBLISH_PUBLIC, Perms.EXPORT_ARCHIVE)
        )
        roleDefaults.forEach { (post, perms) -> perms.forEach { rolePermRepo.save(RolePerm(post = post, perm = it)) } }

        // ---------- 成员 ----------
        fun mk(name: String, nick: String, phone: String, birth: Int, gender: Int, unit: Long?, post: String? = null): Member {
            val m = memberRepo.save(
                Member(
                    villageId = 1, groupId = null, nickname = nick, realName = name, phone = phone,
                    birthYear = birth, gender = gender, status = "ACTIVE",
                    verifyMethod = "MANUAL", verifiedAt = LocalDateTime.now()
                )
            )
            memberUnitRepo.save(MemberUnit(memberId = m.id!!, unitId = unit ?: 0L, post = post, isLeader = if (post == null) 0 else 1))
            return m
        }

        val zhang = mk("张建国", "建国", "13900000001", 1972, 1, party.id, "村党支部书记")
        memberUnitRepo.save(MemberUnit(memberId = zhang.id!!, unitId = vc.id!!, post = "村委会副主任"))
        memberUnitRepo.save(MemberUnit(memberId = zhang.id!!, unitId = g1.id!!))
        val wang = mk("王德海", "德海", "13900000002", 1980, 1, vc.id, "村委会文书")
        memberUnitRepo.save(MemberUnit(memberId = wang.id!!, unitId = g2.id!!))
        val li = mk("李秀兰", "秀兰", "13900000003", 1978, 2, vc.id, "村委会妇女主任")
        memberUnitRepo.save(MemberUnit(memberId = li.id!!, unitId = g3.id!!))
        val zhao = mk("赵国强", "国强", "13900000004", 1975, 1, vc.id, "村委会主任")
        memberUnitRepo.save(MemberUnit(memberId = zhao.id!!, unitId = g1.id!!))
        val zhou = mk("周文斌", "文斌", "13900000005", 1985, 1, coop.id, "村股份经济合作社理事长")
        val liu = mk("刘桂英", "桂英", "13900000006", 1969, 2, sup.id, "村务监督委员会主任")
        val sun = mk("孙立平", "立平", "13900000007", 1990, 1, g4.id)
        val chen = mk("陈小满", "小满", "13900000008", 1995, 2, g2.id)
        val hu = mk("胡大山", "大山", "13900000009", 1963, 1, g3.id)
        val ma = mk("马红梅", "红梅", "13900000010", 1988, 2, g4.id)

        // ---------- 三席超管账号（演示密码，正式版首登必改） ----------
        listOf(
            Triple("zhangjianguo", "cz2026", zhang),
            Triple("wangdehai", "wdb2026", wang),
            Triple("lixiulan", "lxl2026", li)
        ).forEach { (u, p, m) ->
            adminRepo.save(
                AdminUser(
                    username = u, passwordHash = enc.encode(p), displayName = m.realName,
                    memberId = m.id, isSuper = 1,
                    // 正式版口径：初始密码写在文档/演示登录页，首次登录必须自己改
                    mustChangePass = 1
                )
            )
        }

        // ---------- 全村广播频道 + 会话 ----------
        val bc = channelRepo.save(Channel(villageId = 1, name = "全村广播", type = "VILLAGE"))
        val sess = sessionRepo.save(
            ChatSession(
                villageId = 1, kind = "VILLAGE", name = "全村广播", ownerId = zhang.id!!,
                channelId = bc.id, state = "ACTIVE", locked = 1
            )
        )
        listOf(zhang, wang, li, zhao, zhou, liu, sun, chen, hu, ma).forEach {
            sessionMemberRepo.save(SessionMember(sessionId = sess.id!!, memberId = it.id!!, state = "JOINED"))
        }
        val g1ch = channelRepo.save(Channel(villageId = 1, name = "一组群", type = "GROUP"))
        val g1sess = sessionRepo.save(
            ChatSession(villageId = 1, kind = "GROUP", name = "一组群", ownerId = zhang.id!!, channelId = g1ch.id, state = "ACTIVE", unitId = g1.id!!)
        )
        listOf(zhang, zhao).forEach {
            sessionMemberRepo.save(SessionMember(sessionId = g1sess.id!!, memberId = it.id!!, state = "JOINED"))
        }

        // ---------- 村务事项 ----------
        val vote = feedRepo.save(
            FeedItem(
                villageId = 1, category = "AGENDA", level = "IMPORTANT",
                title = "关于村内主干道亮化工程的协商", needVote = 1,
                body = "拟在村内主干道安装太阳能路灯 40 盏，预算约 6.8 万元，资金来源为村级公益事业奖补。现征求全体村民意见。",
                createdBy = zhao.id!!, endAt = LocalDateTime.now().plusDays(7), status = "OPEN"
            )
        )
        listOf("赞成，尽快实施", "赞成，但预算要再压", "暂缓，先修水渠").forEachIndexed { i, t ->
            optionRepo.save(FeedOption(feedId = vote.id!!, label = t, sort = i))
        }
        feedRepo.save(
            FeedItem(
                villageId = 1, category = "NOTICE", level = "NORMAL",
                title = "关于本周六开展环境卫生集中整治的通知",
                body = "本周六上午 8:30 在村委会集合，分片清理沟渠与路边杂物，请各户派人参加。",
                createdBy = wang.id!!, status = "OPEN"
            )
        )
        feedRepo.save(
            FeedItem(
                villageId = 1, category = "FUNERAL", level = "NORMAL", unitId = g2.id!!,
                title = "二组陈家白事简办情况公示",
                body = "陈家定于本周三办理丧事，按村规民约简办，不摆流水席，不收礼金。",
                createdBy = li.id!!, status = "OPEN"
            )
        )

        // ---------- 提示条 ----------
        alertRepo.save(
            Alert(
                villageId = 1, kind = "ARREARS", title = "本月电费催缴（还剩 3 天）",
                body = "未缴名单见下，请到村委会或线上缴纳。", names = "张建国,刘桂英,王德海"
            )
        )
        alertRepo.save(Alert(villageId = 1, kind = "WATER", title = "本周四 8:00-16:00 停水", body = "东片管网改造，请提前储水。", unitId = east.id!!))
        alertRepo.save(Alert(villageId = 1, kind = "POWER", title = "今晚 22:00 短时停电", body = "线路检修，约 30 分钟。", unitId = g1.id!!))
        alertRepo.save(Alert(villageId = 1, kind = "WEATHER", title = "寒潮蓝色预警", body = "今夜到明天气温下降 8-10℃，注意防冻。"))

        // ---------- 意见箱 ----------
        ideaRepo.save(Idea(villageId = 1, memberId = sun.id!!, kind = "SUGGEST", text = "建议在村口加装减速带，孩子上学那条路车速太快。"))
        ideaRepo.save(Idea(villageId = 1, memberId = chen.id!!, kind = "PROBLEM", text = "三组垃圾点清运不及时，夏天味道大，希望能增加清运频次。"))
        ideaRepo.save(Idea(villageId = 1, memberId = hu.id!!, kind = "SUGGEST", text = "老年活动室的棋牌桌坏了两个，能不能修一下。"))

        // ---------- 公开栏 ----------
        ledgerRepo.save(
            Ledger(
                villageId = 1, kind = "FINANCE", period = "2026-11", title = "2026 年 11 月财务收支公开",
                rowsJson = """[{"项目":"办公费","金额":"1,280.00","说明":"打印纸、耗材"},{"项目":"路灯维修","金额":"860.00","说明":"更换灯头 4 个"},{"项目":"集体资产租金收入","金额":"12,000.00","说明":"鱼塘承包款"}]""",
                createdBy = zhou.id!!
            )
        )
        ledgerRepo.save(
            Ledger(
                villageId = 1, kind = "PERSONNEL", period = "2026", title = "村级公益岗位人员公示",
                rowsJson = """[{"姓名":"孙立平","岗位":"保洁员","备注":"四组"},{"姓名":"胡大山","岗位":"护林员","备注":"三组"}]""",
                createdBy = wang.id!!
            )
        )
    }
}
