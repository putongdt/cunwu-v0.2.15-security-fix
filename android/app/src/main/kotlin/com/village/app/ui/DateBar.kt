package com.village.app.ui

import android.icu.util.ChineseCalendar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import kotlin.math.abs

private val LUNAR_MONTH = listOf(
    "正月", "二月", "三月", "四月", "五月", "六月",
    "七月", "八月", "九月", "十月", "冬月", "腊月"
)
private val LUNAR_DAY = listOf(
    "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
    "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
    "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十"
)
private val WEEK = listOf("星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六")

/** 21 世纪节气 C 值（小寒起） */
private val TERMS = listOf(
    "小寒" to 5.4055, "大寒" to 20.12, "立春" to 3.87, "雨水" to 18.73,
    "惊蛰" to 5.63, "春分" to 20.646, "清明" to 4.81, "谷雨" to 20.1,
    "立夏" to 5.52, "小满" to 21.04, "芒种" to 5.678, "夏至" to 21.37,
    "小暑" to 7.108, "大暑" to 22.83, "立秋" to 7.5, "处暑" to 23.13,
    "白露" to 7.646, "秋分" to 23.042, "寒露" to 8.318, "霜降" to 23.438,
    "立冬" to 7.438, "小雪" to 22.36, "大雪" to 7.18, "冬至" to 21.94
)

private fun termDay(year: Int, index: Int): Int {
    val y = year % 100
    val c = TERMS[index].second
    var d = (y * 0.2422 + c).toInt() - (y / 4)
    // 少数年份修正
    if (index == 0 && y == 1) d -= 1
    if (index == 2 && (y == 0 || y == 5 || y == 20)) d -= 1
    if (index == 3 && y == 2) d += 1
    if (index == 6 && y == 3) d -= 1
    return d
}

/** 当前所处或最近的节气 */
private fun termOf(year: Int, month: Int, day: Int): Pair<String, Int>? {
    var best: Pair<String, Int>? = null
    var bestGap = 999
    for (i in 0 until 24) {
        val m = i / 2 + 1
        val d = termDay(year, i)
        // 同月内比较
        val gap = if (m == month) abs(day - d) else 99
        if (gap < bestGap) { bestGap = gap; best = TERMS[i].first to d }
    }
    return if (bestGap <= 15) best else null
}

private val SOLAR_FESTIVAL = mapOf(
    "1-1" to "元旦", "2-14" to "情人节", "3-8" to "妇女节", "3-12" to "植树节",
    "5-1" to "劳动节", "5-4" to "青年节", "6-1" to "儿童节", "7-1" to "建党节",
    "8-1" to "建军节", "9-10" to "教师节", "10-1" to "国庆节", "12-26" to "毛泽东诞辰"
)

private val LUNAR_FESTIVAL = mapOf(
    "1-1" to "春节", "1-15" to "元宵节", "2-2" to "龙抬头", "5-5" to "端午节",
    "7-7" to "七夕", "7-15" to "中元节", "8-15" to "中秋节", "9-9" to "重阳节",
    "12-8" to "腊八节", "12-23" to "小年"
)

data class DateInfo(
    val solar: String, val week: String, val lunar: String,
    val term: String, val festival: String
)

fun todayInfo(): DateInfo {
    val c = Calendar.getInstance()
    val y = c.get(Calendar.YEAR)
    val m = c.get(Calendar.MONTH) + 1
    val d = c.get(Calendar.DAY_OF_MONTH)
    val w = c.get(Calendar.DAY_OF_WEEK) - 1

    var lunar = ""
    var lm = 0
    var ld = 0
    try {
        val cc = ChineseCalendar()
        cc.timeInMillis = c.timeInMillis
        lm = cc.get(ChineseCalendar.MONTH) + 1
        ld = cc.get(ChineseCalendar.DAY_OF_MONTH)
        val leap = cc.get(ChineseCalendar.IS_LEAP_MONTH) == 1
        val mn = LUNAR_MONTH.getOrElse(lm - 1) { "" }
        val dn = LUNAR_DAY.getOrElse(ld - 1) { "" }
        lunar = (if (leap) "闰" else "") + mn + dn
    } catch (e: Exception) {
        lunar = ""
    }

    val term = termOf(y, m, d)?.let { "${it.first} ${m}月${it.second}日" } ?: ""
    val festival = SOLAR_FESTIVAL["$m-$d"]
        ?: LUNAR_FESTIVAL["$lm-$ld"]
        ?: ""
    return DateInfo("${y}年${m}月${d}日", WEEK.getOrElse(w) { "" }, lunar, term, festival)
}

/** 村务页顶部：公历 / 农历 / 节气 / 节日，一行两行内放下 */
@Composable
fun DateBar() {
    val info = remember { todayInfo() }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
            .background(Color.White, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(info.solar, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.width(6.dp))
            Text(info.week, fontSize = 11.sp, color = Muted)
            Spacer(Modifier.weight(1f))
            if (info.lunar.isNotEmpty()) {
                Text("农历 " + info.lunar, fontSize = 12.sp, color = VillageRed)
            }
        }
        if (info.term.isNotEmpty() || info.festival.isNotEmpty()) {
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (info.term.isNotEmpty()) {
                    Text(info.term, fontSize = 10.sp, color = Color(0xFF2F6FB3))
                    Spacer(Modifier.width(10.dp))
                }
                if (info.festival.isNotEmpty()) {
                    Text(info.festival, fontSize = 10.sp, color = Color(0xFF8B5E9E))
                }
            }
        }
    }
}
