package com.village.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val VillageRed = Color(0xFFB33A2B)
val VillageRedDark = Color(0xFF8E2C21)
val Paper = Color(0xFFFAF7F2)
val Ink = Color(0xFF27221D)
val Muted = Color(0xFF8A8179)
val Online = Color(0xFF2E9E5B)
val Offline = Color(0xFF9E938A)
val Warn = Color(0xFFE08B2D)

@Composable
fun VillageTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = VillageRed,
            onPrimary = Color.White,
            background = Paper,
            surface = Color.White,
            onSurface = Ink
        )
    ) { content() }
}

/** 顶部状态条：在线 / 离线·只读缓存 */
@Composable
fun StatusBar(title: String, offline: Boolean, right: @Composable (() -> Unit)? = null) {
    Column(Modifier.statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().background(VillageRed).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            right?.invoke()
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(8.dp).background(if (offline) Offline else Online, CircleShape))
            Spacer(Modifier.width(5.dp))
            Text(
                if (offline) "离线" else "在线",
                color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp
            )
        }
        if (offline) {
            Row(
                Modifier.fillMaxWidth().background(Warn.copy(alpha = 0.15f))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text("当前处于离线状态，显示的是本地缓存内容", fontSize = 12.sp, color = Warn)
            }
        }
    }
}

@Composable
fun PageTitle(text: String) {
    Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, numeric: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 13.sp) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    )
}

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = VillageRed),
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) { Text(text, fontSize = 16.sp) }
}

@Composable
fun CardBox(content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp)
    ) { Column(Modifier.padding(14.dp), content = content) }
}

@Composable
fun Empty(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Muted, fontSize = 14.sp)
    }
}

@Composable
fun Tag(text: String, color: Color = VillageRed) {
    Box(
        Modifier.background(color.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) { Text(text, color = color, fontSize = 11.sp) }
}

@Composable
fun ListPad() = PaddingValues(bottom = 24.dp, top = 4.dp)

/** 底部栏统一避让系统导航条（手势条/三键），避免与功能栏重叠 */
@Composable
fun Modifier.safeBottom() = this.windowInsetsPadding(WindowInsets.navigationBars)

@Composable
fun RowSpacer() = Spacer(Modifier.height(8.dp))

@Composable
fun Body(text: String) = Text(text, fontSize = 14.sp, color = Ink, lineHeight = 20.sp)

@Composable
fun Caption(text: String) = Text(text, fontSize = 12.sp, color = Muted)

@Composable
fun Divider8() = Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFEDE7DF)))

@Composable
fun ArrangementSpace() = Spacer(Modifier.width(10.dp))
