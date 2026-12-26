package com.village.app

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.village.app.data.Store
import com.village.app.data.VM
import com.village.app.ui.Ink
import com.village.app.ui.MainScreen
import com.village.app.ui.PendingScreen
import com.village.app.ui.RegisterScreen
import com.village.app.ui.ShellScreen
import com.village.app.ui.VillageTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(applicationContext)

        // 返回键：应用内已有页面时先内部回退；在首页按返回不退出，只把 App 切到后台
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                moveTaskToBack(true)
            }
        })

        setContent {
            VillageTheme {
                val vm: VM = viewModel()
                LaunchedEffect(Unit) { if (!com.village.app.BuildConfig.DEMO) vm.boot() }

                Box(Modifier.fillMaxSize().background(com.village.app.ui.Paper)) {
                    if (com.village.app.BuildConfig.DEMO) {
                        com.village.app.ui.DemoGate()
                        return@Box
                    }
                    when (vm.screen) {
                        "boot" -> Splash()
                        "register" -> RegisterScreen(vm)
                        "pending" -> PendingScreen(vm)
                        else -> MainScreen(vm)
                    }

                    vm.tip?.let { t ->
                        LaunchedEffect(t) {
                            delay(2600)
                            vm.tip = null
                        }
                        Box(
                            Modifier.fillMaxWidth().padding(16.dp).align(Alignment.BottomCenter)
                        ) {
                            Text(
                                t,
                                color = Color.White,
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xDD27221D), RoundedCornerShape(10.dp))
                                    .clickable { vm.tip = null }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Splash() {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(180.dp))
        Text("村民议事", fontSize = 26.sp, color = com.village.app.ui.VillageRed)
        Spacer(Modifier.height(24.dp))
        CircularProgressIndicator(color = com.village.app.ui.VillageRed)
        Spacer(Modifier.height(12.dp))
        Text("正在读取登录状态…", fontSize = 12.sp, color = com.village.app.ui.Muted)
    }
}
