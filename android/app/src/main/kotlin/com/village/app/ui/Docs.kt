package com.village.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.village.app.data.Demo2

/** 使用说明：普通成员版 / 管理员版（管理员版需以超管身份登录才能看） */

private data class Sec(val title: String, val items: List<String>)

private val memberDoc = listOf(
    Sec("一、怎么进来", listOf(
        "手机下载安装后，在登录页点「村民登录」，填写昵称、真名、手机号提交注册。",
        "不设密码。注册提交后由村干部当面或上门人工核验（看证件、问清是哪家的），通过后即可长期在线。",
        "卸载重装、换手机需要重新人工核验；也可以向管理员申请「一机迁移码」接管旧身份。",
        "断网时以本机数据为准，页面顶部会显示离线状态；恢复网络后自动同步。"
    )),
    Sec("二、我的资料", listOf(
        "昵称、手机号、邮箱、社交账号：自己随便填、随便改，不涉实名，改完立即生效。",
        "真名、年龄：本人不能直接改。要改只能提交申请并写理由，由超级管理员同意后才生效。",
        "年龄只存出生年，每年过完年自动加 1，不需要任何人维护。"
    )),
    Sec("三、村务栏", listOf(
        "公告、议事、红白事、公开四类合并在一页，可按类别和级别（全村 / 小组）筛选。",
        "点标题进详情：议事可看进度、表达意见；你的个人意见会在下方实名公示。",
        "顶部彩色提示条是催缴电费、停水、断电、天气预警，点一下能看详情。",
        "议事表决只是协商性意见收集，不构成村民会议决议，不作为村务决策的法定依据。"
    )),
    Sec("四、意见箱", listOf(
        "只能实名，不提供匿名。纯文本，最多 500 字。",
        "自己的意见和留言可随时删除；删除别人的内容必须经村两委 5 人 + 监委会主任共 6 人同意。",
        "每条意见下可以实名留言，每条最多 100 字，删除规则同上。"
    )),
    Sec("五、聊天", listOf(
        "全村广播全员必读，不可退出、不可删除；其他群聊和单聊可以退出，退出后本机记录一并清除。",
        "发起单聊或拉群要对方同意才建立；对方不同意不建立会话。",
        "群里能看到每条消息是谁发的、哪个小组，以及群成员构成。",
        "聊天记录保存在本机；服务器只为多端同步缓存群聊，村广播 90 天、其他 30 天，到期即清。",
        "单个文件不能超过 10 MB；聊天支持拍照、图片、短视频、任意文件、语音（按住说话，松手发送）。",
        "消息栏顶部「与我相关的提醒」会告诉你：广播里是否提到你、催缴名单里有没有你、停水断电是否涉及你所在小组。",
        "临时群 30 天没有新聊天会自动解散，服务器上该群的缓存一并清除；村级广播与固定群不受影响。",
        "**不要在聊天里发重要信息和私密内容**：证件、户口本、银行卡、存折、密码、验证码、病历、家庭矛盾细节都不要在聊天里发，可截图转发、删了也可能已被存下；交材料当面交给经办人或走村务栏目提交。"
    )),
    Sec("六、组织架构", listOf(
        "架构页能看全村组织：党支部、村委会、村股份经济合作社、村务监督委员会，以及各片区、各小组。",
        "点任意组织可看名单，点成员可直接发起一对一或拉群。",
        "搜索框可按姓名、小组、职务找人。"
    )),
    Sec("七、隐私与边界", listOf(
        "注册只核验实名与手机号，不采集、不保存身份证号。",
        "单聊内容不落服务器；数据不出村，导出归档由管理员在客户端完成。",
        "操作记录是村务底账，任何人不得删除，只能申请封存，封存后仍可依法调取。",
        "如果发言被限制，输入框会变成一条提示：写明是哪种限制、到哪天、什么原因；仍可正常查看消息和村务。"
    ))
)

private val adminDoc = listOf(
    Sec("一、管理员登录", listOf(
        "登录页点「管理员登录」，输入预设名称与密码，成功即为三位超级管理员之一。",
        "三席与密码：张建国 / cz2026（村党支部书记、村委会副主任）；王德海 / wdb2026（村委会文书）；李秀兰 / lxl2026（村委会妇女主任）。",
        "正式版首次登录强制改密；忘记密码由另外两名超管联合重置。",
        "退出登录后回到普通村民身份，权限同步收回。"
    )),
    Sec("二、服务器与连接", listOf(
        "服务器地址：${Demo2.SERVER_URL}（示例，正式部署后由服务器探测生成）。",
        "接入方式：服务器端探测可用地址 → 生成二维码 → 客户端扫码 → 校验域名与证书 → 写入本地配置建连，全程 HTTPS（TLS）。",
        "换地址或换机房，只需重新生成二维码让各端重扫，不用逐台改配置。",
        "无电脑后台：只有电脑、安卓、苹果、华为四端客户端，管理员在客户端里就能改架构、审成员。"
    )),
    Sec("三、注册审核", listOf(
        "人工核验：本人到场出示证件，或网格员上门核验并拍证件照存档；不采集身份证号，只核验不看存。",
        "先点「放入架构」把新成员放进正确小组（可多选兼任组织），落位后才允许「通过并开通账号」。",
        "通过的成员立即进入成员表、架构名单与相应权限；驳回必须写原因，原因写入操作记录、成员可复查。",
        "审核权限可授权给多个已注册成员，不必全靠三位超管。"
    )),
    Sec("四、组织架构与职务", listOf(
        "架构设置里可新增 / 改名 / 删除大队（片区）、小组，也可新增村级组织（老年协会、妇代会等）。",
        "删除单位有硬约束：仍有下级单位或仍有在册成员时不允许删除。",
        "职务只设到村级组织：书记、主任、理事长、监事长、文书、妇女主任、民兵连长、报账员等。村级以下不挂职务名。",
        "一把手类岗位（书记、主任、理事长、监事长等）只坐一人，新任命自动让原任职者卸任，避免出现两个主任。",
        "小组、片区这级只给权限不给职务名：发起本组公告、发起本组议事、本组群发，谁管事给谁，人走了收回。"
    )),
    Sec("五、权限", listOf(
        "个人授权与职务权限取并集：坐到这个位置就自动有这些权限，换人不用重新点。",
        "权限项可自加（如“管理集体资产台账”），加完即可授出；仍有人在用的权限不能删除。",
        "所有授权、收回、任免都写操作记录。"
    )),
    Sec("六、村务与提示条", listOf(
        "公告、议事、红白事、公开可发起、导入附件、撤回；村级与小组级权限不同。",
        "催缴电费、停水、断电、天气四类提示条可新增、修改、隐藏、删除，改完立即在村务页显示。",
        "公开栏承载财务、人事、项目、救助台账，等效村委门口公示栏，支持表格导入后公示。"
    )),
    Sec("七、意见箱与删除", listOf(
        "意见箱全员实名、纯文本、500 字；留言 100 字。",
        "本人可删自己的内容；删除他人意见或留言必须经村两委 5 人 + 监委会主任共 6 人同意。",
        "删除成员须村两委全体同意；操作记录任何人不得删除，只能申请封存（说明理由 → 监委会审核 → 公示 7 天）。",
        "删除的复核人不是写死的姓名，而是按当前在任职务动态取：村两委 5 人 + 监委会主任，换届换人后名单自动跟着变。",
        "言论管理（「我的」→ 言论管理）：可删除村广播和任意群里的具体某条消息（原文不再显示，只留“已删除 + 原因”）；可对成员执行三种处置——禁言村广播、禁言全部聊天、禁止发起会话，期限 1/3/7/30 天，必须填原因，本人登录后能看到自己的限制与原因；随时可解除。",
        "处置只针对言论与发言权，不因观点不同处置任何人；本人有异议可到意见箱实名反映，由 6 人复核。"
    )),
    Sec("八、临时群与清理", listOf(
        "临时群（非固定群）30 天没有新聊天就自动解散，服务器上该群缓存整群清除，本机历史仍保留到你手动退出。",
        "村广播与固定群不受静默规则影响。"
    )),
    Sec("九、存储与清理", listOf(
        "村务栏所有信息存服务器，可导入、修改、删除；服务器最多保存 ${Demo2.SERVER_QUOTA_GB} GB。",
        "接近或超过 2 GB 时服务器通知管理员：先导出归档到硬盘并校验，再清理服务器副本。",
        "群聊服务器缓存：村广播 ${Demo2.CACHE_BROADCAST_DAYS} 天、其他 ${Demo2.CACHE_CHAT_DAYS} 天；私聊不落服务器。",
        "单个聊天文件上限 ${Demo2.MAX_FILE_MB} MB。"
    )),
    Sec("十、明文提示", listOf(
        "首次以管理员身份登录会强制改密（至少 8 位、字母 + 数字），改完才进主界面；忘记密码由另外两名超管联合重置，单人不能重置自己的。",
        "本演示版仍把初始密码写在登录页，方便试用；正式版首发包里不会出现明文。",
        "管理员可在此页以下身份管理全部设置，但改不了自己的实名与年龄：需另一名超管同意。"
    ))
)

@Composable
fun DocPage(isAdminDoc: Boolean) {
    if (isAdminDoc && !Demo2.isAdmin()) {
        AdminDocLocked()
        return
    }
    val doc = if (isAdminDoc) adminDoc else memberDoc
    var open by remember { mutableStateOf(0) }

    Column(Modifier.fillMaxSize().background(Paper)) {
        Column(Modifier.padding(16.dp)) {
            Text(if (isAdminDoc) "使用说明 · 管理员版" else "使用说明 · 普通成员版",
                fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(4.dp))
            Caption(
                if (isAdminDoc) "含登录密码、服务器地址等管理信息，仅管理员可见"
                else "本村村民日常操作与各项限制，共 ${doc.size} 部分"
            )
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            doc.forEachIndexed { i, sec ->
                CardBox {
                    Row(Modifier.fillMaxWidth().clickable { open = if (open == i) -1 else i },
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(sec.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink,
                            modifier = Modifier.weight(1f))
                        Text(if (open == i) "收起" else "${sec.items.size} 条", fontSize = 11.sp, color = Muted)
                    }
                    if (open == i) {
                        Spacer(Modifier.height(6.dp))
                        Divider8()
                        Spacer(Modifier.height(6.dp))
                        sec.items.forEach { t ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                                Text("·", fontSize = 13.sp, color = Muted)
                                Spacer(Modifier.width(6.dp))
                                Text(t, fontSize = 12.sp, color = Ink, lineHeight = 19.sp)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun AdminDocLocked() {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Spacer(Modifier.height(30.dp))
        Text("管理员版需要以管理员身份登录后查看", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(8.dp))
        Caption("这一版包含登录密码、服务器地址、审核与授权流程等管理信息，普通成员身份看不到。")
        Spacer(Modifier.height(6.dp))
        Caption("请退出后在登录页选择「管理员登录」，用三位超级管理员之一的名称与密码进入，再回到这里。")
        Spacer(Modifier.height(14.dp))
        CardBox {
            Text("当前身份", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.height(4.dp))
            Caption("${Demo2.nameOf(Demo2.me)}（${Demo2.groupOf(Demo2.me)}）· 普通成员")
            Spacer(Modifier.height(4.dp))
            Caption("可先阅读「使用说明 · 普通成员版」。")
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().background(Color(0xFFF2EEE7), RoundedCornerShape(10.dp)).padding(12.dp)) {
            Text("提示：管理员版中的密码为演示密码，正式版将改为首次登录强制改密。",
                fontSize = 11.sp, color = Muted, lineHeight = 17.sp)
        }
    }
}
