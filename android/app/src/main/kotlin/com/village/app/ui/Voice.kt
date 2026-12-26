package com.village.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.io.File

/**
 * 按住说话：按下开始录音，松开发送。录音文件存应用私有缓存目录。
 * 上滑取消：手指移出按钮区域即取消。
 */
@Composable
fun VoiceButton(
    enabled: Boolean = true,
    onRecorded: (path: String, seconds: Int) -> Unit,
    onTip: (String) -> Unit
) {
    val ctx = LocalContext.current
    var recording by remember { mutableStateOf(false) }
    var seconds by remember { mutableStateOf(0) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var file by remember { mutableStateOf<File?>(null) }
    var cancel by remember { mutableStateOf(false) }

    var hasPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPerm = granted
        if (!granted) onTip("没有麦克风权限，无法录音")
    }

    LaunchedEffect(recording) {
        if (recording) {
            seconds = 0
            while (recording) {
                delay(1000)
                seconds += 1
                if (seconds >= 60) break
            }
        }
    }

    fun start() {
        if (!enabled) return
        if (!hasPerm) { permLauncher.launch(Manifest.permission.RECORD_AUDIO); return }
        try {
            val f = File(ctx.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val r = if (android.os.Build.VERSION.SDK_INT >= 31)
                MediaRecorder(ctx) else @Suppress("DEPRECATION") MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(64 * 1024)
            r.setAudioSamplingRate(44100)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            file = f
            cancel = false
            recording = true
        } catch (e: Exception) {
            onTip("录音启动失败：${e.message}")
            recording = false
        }
    }

    fun stop(send: Boolean) {
        val r = recorder ?: return
        recording = false
        try { r.stop() } catch (_: Exception) { }
        try { r.release() } catch (_: Exception) { }
        recorder = null
        val f = file
        val secs = seconds.coerceAtLeast(1)
        if (send && !cancel && f != null && f.length() > 1024) {
            onRecorded(f.absolutePath, secs)
        } else {
            f?.delete()
            if (cancel) onTip("已取消")
        }
        file = null
    }

    Box {
        Box(
            Modifier
                .width(46.dp).height(46.dp)
                .background(
                    if (recording) VillageRed else Color(0xFFF2EEE7),
                    RoundedCornerShape(12.dp)
                )
                .pointerInput(enabled, hasPerm) {
                    detectTapGestures(
                        onPress = {
                            start()
                            tryAwaitRelease()
                            stop(send = true)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text(if (recording) "●" else "🎤", fontSize = 18.sp,
                color = if (recording) Color.White else Ink)
        }

        if (recording) {
            Box(
                Modifier.padding(bottom = 58.dp).width(180.dp)
                    .background(Color(0xEE27221D), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("● 录音中 ${seconds}s", color = Color.White, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text("松开发送", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
                }
            }
        }
    }
}

/** 语音气泡：点一下播放，再点停止 */
@Composable
fun VoiceBubble(seconds: Int, path: String, mine: Boolean) {
    val ctx = LocalContext.current
    var playing by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    val w = (60 + seconds.coerceAtMost(60) * 2.2f).dp

    Row(
        Modifier.width(w).height(38.dp)
            .background(if (mine) VillageRed else Color.White, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp)
            .pointerInput(path) {
                detectTapGestures {
                    if (playing) {
                        try { player?.stop() } catch (_: Exception) { }
                        try { player?.release() } catch (_: Exception) { }
                        player = null; playing = false
                    } else {
                        if (path.isBlank() || !File(path).exists()) return@detectTapGestures
                        try {
                            val mp = MediaPlayer()
                            mp.setDataSource(path)
                            mp.prepare()
                            mp.start()
                            mp.setOnCompletionListener { playing = false }
                            player = mp
                            playing = true
                        } catch (e: Exception) {
                            playing = false
                        }
                    }
                }
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (playing) "▮▮" else "▶", fontSize = 12.sp,
            color = if (mine) Color.White else Ink)
        Spacer(Modifier.width(8.dp))
        Text(if (path.isBlank()) "${seconds}″（示例）" else "${seconds}″",
            fontSize = 12.sp, color = if (mine) Color.White else Ink)
    }
}
