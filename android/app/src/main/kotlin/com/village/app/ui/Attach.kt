package com.village.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 按扩展名判定附件类型 */
fun kindOf(name: String): String {
    val n = name.lowercase()
    return when {
        n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp") ||
            n.endsWith(".gif") || n.endsWith(".bmp") || n.endsWith(".heic") -> "图片"
        n.endsWith(".mp4") || n.endsWith(".mov") || n.endsWith(".3gp") || n.endsWith(".mkv") -> "视频"
        n.endsWith(".mp3") || n.endsWith(".m4a") || n.endsWith(".aac") || n.endsWith(".wav") ||
            n.endsWith(".amr") -> "音频"
        n.endsWith(".xls") || n.endsWith(".xlsx") || n.endsWith(".csv") -> "表格"
        n.endsWith(".doc") || n.endsWith(".docx") -> "文档"
        n.endsWith(".pdf") -> "PDF"
        n.endsWith(".ppt") || n.endsWith(".pptx") -> "演示"
        n.endsWith(".zip") || n.endsWith(".rar") || n.endsWith(".7z") -> "压缩包"
        else -> "文件"
    }
}

fun formatSize(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format("%.1f MB", bytes / 1024.0 / 1024.0)
}

/** 读取 content:// 的文件名与大小 */
fun uriMeta(ctx: Context, uri: Uri): Pair<String, Long> {
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "未命名"
    var size = 0L
    try {
        ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val si = c.getColumnIndex(OpenableColumns.SIZE)
            if (c.moveToFirst()) {
                if (ni >= 0) name = c.getString(ni) ?: name
                if (si >= 0) size = c.getLong(si)
            }
        }
    } catch (_: Exception) { }
    return name to size
}

/** 拍照结果落盘，返回本地路径 */
fun saveBitmap(ctx: Context, bmp: Bitmap): String {
    val f = File(ctx.cacheDir, "photo_${System.currentTimeMillis()}.jpg")
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    return f.absolutePath
}

@Composable
private fun loadBitmap(path: String): Bitmap? {
    val bmp by produceState<Bitmap?>(null, path) {
        value = withContext(Dispatchers.IO) {
            try {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeFile(path, opts)
            } catch (e: Exception) { null }
        }
    }
    return bmp
}

/** 图片/视频/音频/文件 气泡 */
@Composable
fun AttachBubble(kind: String, path: String, name: String, size: Long, mine: Boolean) {
    val ink = if (mine) Color.White else Ink
    when (kind) {
        "图片" -> {
            val bmp = loadBitmap(path)
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(), contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.width(180.dp).height(140.dp)
                        .background(Color(0xFFEDE7DF), RoundedCornerShape(10.dp))
                )
            } else {
                FileRow("🖼", name.ifBlank { "图片" }, size, ink)
            }
        }
        "视频" -> FileRow("▶", name.ifBlank { "视频" } + "（点击播放）", size, ink)
        "音频" -> FileRow("♫", name.ifBlank { "音频" } + "（点击播放）", size, ink)
        "表格" -> FileRow("▦", name, size, ink)
        else -> FileRow("📄", name, size, ink)
    }
}

@Composable
private fun FileRow(icon: String, name: String, size: Long, ink: Color) {
    Row(
        Modifier.width(200.dp).heightIn(min = 44.dp)
            .background(Color(0xFFF2EEE7), RoundedCornerShape(10.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 16.sp, color = Ink)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.fillMaxWidth()) {
            Text(name, fontSize = 12.sp, color = Ink, maxLines = 2)
            if (size > 0) {
                Spacer(Modifier.height(2.dp))
                Text(formatSize(size), fontSize = 10.sp, color = Muted)
            }
        }
    }
}

/** 附件选择面板（加号展开） */
@Composable
fun AttachPanel(onPick: (String) -> Unit) {
    val items = listOf(
        "拍照" to "📷", "图片" to "🖼", "短视频" to "🎬", "文件" to "📄"
    )
    Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 8.dp, vertical = 8.dp)) {
        items.forEach { (label, icon) ->
            Box(
                Modifier.weight(1f).padding(horizontal = 3.dp)
                    .background(Color(0xFFF7F4EF), RoundedCornerShape(10.dp))
                    .clickable { onPick(label) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(icon, fontSize = 18.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(label, fontSize = 11.sp, color = Ink)
                }
            }
        }
    }
}
