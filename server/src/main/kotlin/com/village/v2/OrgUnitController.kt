package com.village.v2

import com.village.common.AuthContext
import com.village.common.BizException
import com.village.common.R
import com.village.common.ok
import com.village.repo.MemberRepository
import com.village.v2.model.MemberPerm
import com.village.v2.model.MemberUnit
import com.village.v2.model.PostCatalog
import com.village.v2.model.RolePerm
import com.village.v2.model.UnitNode
import com.village.v2.repo.*
import org.springframework.web.bind.annotation.*

/**
 * 组织架构：可编辑的单元树 + 村级职务 + 权限（职务权限 / 个人权限取并集）
 *
 * 设计要点：
 * - 单元树由管理员按村里实际情况搭建：村 → 片区(大队) → 小组；四类组织挂在村下（type=ORG）
 * - 职务只到村级组织；村级以下（片区、小组）不设职务，只授予三项组级权限
 * - 成员可同时挂多个组织（交叉任职），每条挂接记录"以哪个组织身份、什么职务"
 * - 审核新成员时先"放入架构"（place），再"通过并开通账号"，保证名册与架构一体
 */
@RestController
@RequestMapping("/api")
class OrgUnitController(
    private val unitRepo: UnitNodeRepository,
    private val memberUnitRepo: MemberUnitRepository,
    private val postRepo: PostCatalogRepository,
    private val rolePermRepo: RolePermRepository,
    private val memberPermRepo: MemberPermRepository,
    private val memberRepo: MemberRepository,
    private val s: Support
) {

    // ---------------- 读取：树与名册 ----------------

    @GetMapping("/units")
    fun units(): R<List<Map<String, Any?>>> {
        val list = s.units()
        val counts = list.associate { u -> u.id!! to memberUnitRepo.countByUnitIdAndActive(u.id!!, 1) }
        return ok(
            list.map {
                mapOf(
                    "id" to it.id,
                    "name" to it.name,
                    "type" to it.type,
                    "parentId" to it.parentId,
                    "sort" to it.sort,
                    "orgKind" to it.orgKind,
                    "shareholding" to it.shareholding,
                    "memberCount" to (counts[it.id] ?: 0L),
                    "path" to s.unitPath(it.id)
                )
            }
        )
    }

    @GetMapping("/units/{id}/members")
    fun unitMembers(@PathVariable id: Long): R<List<Map<String, Any?>>> {
        val unit = unitRepo.findById(id).orElseThrow { BizException(404, "单元不存在") }
        val list = memberUnitRepo.findByUnitIdAndActiveOrderByIdAsc(id, 1).mapNotNull { mu ->
            val m = s.member(mu.memberId) ?: return@mapNotNull null
            mapOf(
                "memberId" to m.id,
                "name" to s.maskName(m.realName),
                "nickname" to m.nickname,
                "post" to mu.post,
                "isLeader" to mu.isLeader,
                "unitName" to unit.name,
                "status" to m.status
            )
        }
        return ok(list)
    }

    @GetMapping("/members")
    fun members(@RequestParam(required = false) kw: String?): R<List<Map<String, Any?>>> {
        val all = memberRepo.findAll().filter { it.status == "ACTIVE" }
        val hit = if (kw.isNullOrBlank()) all.take(200) else all.filter {
            it.realName.contains(kw) || it.nickname.contains(kw) || it.phone.contains(kw)
        }.take(200)
        return ok(hit.map { s.card(it) })
    }

    @GetMapping("/members/{id}")
    fun memberDetail(@PathVariable id: Long): R<Map<String, Any?>> {
        val m = s.member(id) ?: throw BizException(404, "成员不存在")
        return ok(s.card(m))
    }

    /** 我的权限（职务权限 ∪ 个人权限），客户端据此显示/隐藏入口 */
    @GetMapping("/me/perms")
    fun myPerms(): R<Map<String, Any?>> {
        val me = AuthContext.get().requireMember()
        val postNames = s.posts(me.id!!).mapNotNull { it.post }
        return ok(
            mapOf(
                "perms" to s.permsOf(me.id!!),
                "posts" to postNames,
                "allPerms" to Perms.ALL,
                "groupPerms" to Perms.GROUP_ONLY
            )
        )
    }

    // ---------------- 管理：单元增删改 ----------------

    private fun requireSuper() {
        if (!s.isSuper()) throw BizException(403, "仅超级管理员可调整组织架构")
    }

    @PostMapping("/admin/units")
    fun addUnit(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        requireSuper()
        val name = (body["name"] as? String)?.trim().orEmpty()
        if (name.isBlank()) throw BizException(400, "请填写单元名称")
        val type = (body["type"] as? String) ?: "GROUP"
        if (type !in setOf("SECTION", "GROUP", "ORG")) throw BizException(400, "单元类型不合法")
        val parentId = (body["parentId"] as? Number)?.toLong()
        val orgKind = body["orgKind"] as? String
        if (type == "ORG" && orgKind.isNullOrBlank()) throw BizException(400, "村级组织需指定类别")
        val sort = (body["sort"] as? Number)?.toInt() ?: (unitRepo.count() + 1).toInt()
        val u = unitRepo.save(
            UnitNode(
                villageId = 1, name = name, type = type, parentId = parentId,
                sort = sort, orgKind = orgKind,
                shareholding = if (body["shareholding"] == true) 1 else 0
            )
        )
        s.log("新增架构", "UNIT", u.id, "${s.unitPath(u.id)}（$type）")
        return ok(mapOf("id" to u.id, "name" to u.name))
    }

    @PostMapping("/admin/units/{id}")
    fun editUnit(@PathVariable id: Long, @RequestBody body: Map<String, Any?>): R<Nothing> {
        requireSuper()
        val u = unitRepo.findById(id).orElseThrow { BizException(404, "单元不存在") }
        (body["name"] as? String)?.trim()?.takeIf { it.isNotBlank() }?.let { u.name = it }
        (body["sort"] as? Number)?.let { u.sort = it.toInt() }
        (body["orgKind"] as? String)?.let { u.orgKind = it }
        unitRepo.save(u)
        s.log("修改架构", "UNIT", id, "改为 ${u.name}")
        return ok(null)
    }

    /** 删除单元：仍有下级单元或在册成员时拒绝（不允许挂空） */
    @DeleteMapping("/admin/units/{id}")
    fun deleteUnit(@PathVariable id: Long): R<Nothing> {
        requireSuper()
        val u = unitRepo.findById(id).orElseThrow { BizException(404, "单元不存在") }
        if (u.type == "VILLAGE") throw BizException(400, "村级根节点不可删除")
        if (unitRepo.countByParentId(id) > 0) throw BizException(400, "该单元下还有下级单元，请先处理下级")
        if (memberUnitRepo.countByUnitIdAndActive(id, 1) > 0) throw BizException(400, "该单元还有在册成员，请先调整成员位置")
        unitRepo.delete(u)
        s.log("删除架构", "UNIT", id, u.name)
        return ok(null)
    }

    // ---------------- 管理：成员落位与离任 ----------------

    @PostMapping("/admin/place")
    fun place(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        val me = AuthContext.get()
        if (!s.isSuper()) {
            // 非超管需要"调整成员位置"或"审核注册"权限
            val mid = me.member?.id
            val allowed = mid != null && (
                s.hasPerm(mid, Perms.MOVE_MEMBER) || s.hasPerm(mid, Perms.REVIEW_REGISTER)
                )
            if (!allowed) throw BizException(403, "没有调整成员位置的权限")
        }
        val memberId = (body["memberId"] as? Number)?.toLong() ?: throw BizException(400, "缺少成员")
        val unitId = (body["unitId"] as? Number)?.toLong() ?: throw BizException(400, "缺少单元")
        val post = (body["post"] as? String)?.trim()?.takeIf { it.isNotBlank() }
        val unit = unitRepo.findById(unitId).orElseThrow { BizException(404, "单元不存在") }
        // 不能把外村成员放进本村架构
        if (unit.villageId != 1L) throw BizException(400, "单元不属于本村")
        memberRepo.findById(memberId).orElse(null)?.let {
            if (it.status == "DELETED") throw BizException(400, "该成员已删除，不能再挂到架构上")
        } ?: throw BizException(404, "成员不存在")

        if (post != null) {
            if (unit.type != "ORG") throw BizException(400, "职务只能设在村级组织上，小组/片区请只授权限")
            val catalog = postRepo.findByName(post) ?: throw BizException(400, "职务「$post」不在职务目录里")
            if (catalog.exclusive == 1) {
                // 一把手只坐一人：原任职者自动卸任
                memberUnitRepo.findByPostAndActive(post, 1).filter { it.memberId != memberId }.forEach {
                    it.active = 0
                    s.log("自动卸任", "MEMBER_UNIT", it.id, "$post 由他人接任，原任职自动卸任")
                }
            }
        }

        if (post != null) {
            // 同一个人不能在两个不同单元同时挂同一个职务（避免"一职两处"重复计票）
            memberUnitRepo.findByMemberIdAndActive(memberId, 1)
                .filter { it.post == post && it.unitId != unitId }
                .forEach {
                    it.active = 0
                    memberUnitRepo.save(it)
                    s.log("职务转移", "MEMBER_UNIT", it.id, "$post 转至 ${s.unitPath(unitId)}，原单元自动卸任")
                }
        }
        val exist = memberUnitRepo.findByMemberIdAndUnitIdAndActive(memberId, unitId, 1)
        val mu = exist ?: MemberUnit(memberId = memberId, unitId = unitId)
        mu.post = post
        mu.isLeader = if (post != null) 1 else 0
        mu.active = 1
        memberUnitRepo.save(mu)
        s.log("调整位置", "MEMBER", memberId, "放入 ${s.unitPath(unitId)}${post?.let { "，职务 $it" } ?: ""}")
        return ok(mapOf("id" to mu.id, "unitName" to s.unitPath(unitId)))
    }

    @PostMapping("/admin/place/{id}/leave")
    fun leave(@PathVariable id: Long): R<Nothing> {
        val me = AuthContext.get()
        val mid = me.member?.id
        if (!s.isSuper() && (mid == null || !s.hasPerm(mid, Perms.MOVE_MEMBER)))
            throw BizException(403, "没有调整成员位置的权限")
        val mu = memberUnitRepo.findById(id).orElseThrow { BizException(404, "记录不存在") }
        mu.active = 0
        memberUnitRepo.save(mu)
        s.log("离任", "MEMBER_UNIT", id, "${s.nameOf(mu.memberId)} 离开 ${s.unitName(mu.unitId)}")
        return ok(null)
    }

    // ---------------- 职务目录 ----------------

    @GetMapping("/posts")
    fun posts(): R<List<Map<String, Any?>>> = ok(
        postRepo.findAllByOrderBySortAscIdAsc().map {
            mapOf(
                "id" to it.id, "name" to it.name, "level" to it.level,
                "exclusive" to it.exclusive,
                "holders" to memberUnitRepo.findByPostAndActive(it.name, 1).map { mu -> s.nameOf(mu.memberId) }
            )
        }
    )

    @PostMapping("/admin/posts")
    fun addPost(@RequestBody body: Map<String, Any?>): R<Map<String, Any?>> {
        requireSuper()
        val name = (body["name"] as? String)?.trim().orEmpty()
        if (name.isBlank()) throw BizException(400, "请填写职务名称")
        if (postRepo.existsByName(name)) throw BizException(400, "职务已存在")
        val p = postRepo.save(
            PostCatalog(
                name = name, level = "VILLAGE",
                exclusive = if (body["exclusive"] == true) 1 else 0,
                sort = (postRepo.count() + 1).toInt()
            )
        )
        s.log("新增职务", "POST", p.id, name)
        return ok(mapOf("id" to p.id, "name" to p.name))
    }

    @DeleteMapping("/admin/posts/{name}")
    fun removePost(@PathVariable name: String): R<Nothing> {
        requireSuper()
        val p = postRepo.findByName(name) ?: throw BizException(404, "职务不存在")
        if (memberUnitRepo.findByPostAndActive(name, 1).isNotEmpty()) throw BizException(400, "仍有成员在此职务上，请先换人")
        rolePermRepo.findByPost(name).forEach { rolePermRepo.delete(it) }
        postRepo.delete(p)
        s.log("删除职务", "POST", p.id, name)
        return ok(null)
    }

    // ---------------- 权限：按职务 / 按个人 ----------------

    @GetMapping("/admin/perms")
    fun permMatrix(): R<Map<String, Any?>> {
        val roleMap = rolePermRepo.findAllByOrderByPostAsc()
            .groupBy { it.post ?: "" }
            .mapValues { e -> e.value.map { it.perm } }
        val memberMap = memberPermRepo.findAll().groupBy { it.memberId }
            .mapValues { e -> e.value.map { it.perm } }
        return ok(
            mapOf(
                "allPerms" to Perms.ALL,
                "groupPerms" to Perms.GROUP_ONLY,
                "rolePerms" to roleMap,
                "memberPerms" to memberMap
            )
        )
    }

    @PostMapping("/admin/role-perm")
    fun grantRole(@RequestBody body: Map<String, Any?>): R<Nothing> {
        requireSuper()
        val post = (body["post"] as? String)?.trim().orEmpty()
        val perm = (body["perm"] as? String)?.trim().orEmpty()
        if (post.isBlank() || perm.isBlank()) throw BizException(400, "参数不完整")
        if (rolePermRepo.findByPostAndPerm(post, perm) == null) rolePermRepo.save(RolePerm(post = post, perm = perm))
        s.log("职务授权", "ROLE_PERM", null, "$post → $perm")
        return ok(null)
    }

    @DeleteMapping("/admin/role-perm")
    fun revokeRole(@RequestParam post: String, @RequestParam perm: String): R<Nothing> {
        requireSuper()
        rolePermRepo.findByPostAndPerm(post, perm)?.let { rolePermRepo.delete(it) }
        s.log("收回职务权限", "ROLE_PERM", null, "$post ✕ $perm")
        return ok(null)
    }

    @PostMapping("/admin/member-perm")
    fun grantMember(@RequestBody body: Map<String, Any?>): R<Nothing> {
        requireSuper()
        val memberId = (body["memberId"] as? Number)?.toLong() ?: throw BizException(400, "缺少成员")
        val perm = (body["perm"] as? String)?.trim().orEmpty()
        if (perm.isBlank()) throw BizException(400, "缺少权限项")
        if (memberPermRepo.findByMemberIdAndPerm(memberId, perm) == null) {
            memberPermRepo.save(MemberPerm(memberId = memberId, perm = perm, grantedBy = AuthContext.get().admin?.memberId ?: 0))
        }
        s.log("个人授权", "MEMBER", memberId, "${s.nameOf(memberId)} → $perm")
        return ok(null)
    }

    @DeleteMapping("/admin/member-perm")
    fun revokeMember(@RequestParam memberId: Long, @RequestParam perm: String): R<Nothing> {
        requireSuper()
        memberPermRepo.findByMemberIdAndPerm(memberId, perm)?.let { memberPermRepo.delete(it) }
        s.log("收回个人权限", "MEMBER", memberId, "${s.nameOf(memberId)} ✕ $perm")
        return ok(null)
    }
}
