package com.disciplineisland.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.disciplineisland.app.overlay.OverlayService

private const val PREFS = "island_settings"
private const val KEY_BG = "overlay_bg"
private const val KEY_TEXT = "overlay_text"
private const val KEY_ALPHA = "overlay_alpha"
private const val KEY_TEXT_SIZE = "overlay_text_size"
private const val KEY_FONT = "overlay_font"

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* The foreground service can still run if notification permission is denied. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermissionIfNeeded()
        setContent {
            val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
            var backgroundColor by remember { mutableIntStateOf(prefs.getInt(KEY_BG, 0xE620272B.toInt())) }
            var textColor by remember { mutableIntStateOf(prefs.getInt(KEY_TEXT, 0xFFFFFFFF.toInt())) }
            var opacity by remember { mutableFloatStateOf(prefs.getFloat(KEY_ALPHA, 0.90f)) }
            var textSize by remember { mutableFloatStateOf(prefs.getFloat(KEY_TEXT_SIZE, 18f)) }
            var font by remember { mutableStateOf(prefs.getString(KEY_FONT, "sans") ?: "sans") }

            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFFA7F3D0),
                background = Color(0xFF101214),
                surface = Color(0xFF1A1E21)
            )) {
                IslandHome(
                    backgroundColor = backgroundColor,
                    textColor = textColor,
                    opacity = opacity,
                    textSize = textSize,
                    font = font,
                    onBackgroundColor = { backgroundColor = it; saveAndUpdate(backgroundColor, textColor, opacity, textSize, font) },
                    onTextColor = { textColor = it; saveAndUpdate(backgroundColor, textColor, opacity, textSize, font) },
                    onOpacity = { opacity = it; saveAndUpdate(backgroundColor, textColor, opacity, textSize, font) },
                    onTextSize = { textSize = it; saveAndUpdate(backgroundColor, textColor, opacity, textSize, font) },
                    onFont = { font = it; saveAndUpdate(backgroundColor, textColor, opacity, textSize, font) },
                    onEnableOverlay = { enableOverlay() },
                    onDisableOverlay = { stopService(Intent(this, OverlayService::class.java)) }
                )
            }
        }
    }

    private fun saveAndUpdate(bg: Int, text: Int, alpha: Float, size: Float, font: String) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putInt(KEY_BG, bg).putInt(KEY_TEXT, text)
            .putFloat(KEY_ALPHA, alpha).putFloat(KEY_TEXT_SIZE, size)
            .putString(KEY_FONT, font).apply()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun enableOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        ContextCompat.startForegroundService(this, Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_START))
    }
}

@Composable
private fun IslandHome(
    backgroundColor: Int,
    textColor: Int,
    opacity: Float,
    textSize: Float,
    font: String,
    onBackgroundColor: (Int) -> Unit,
    onTextColor: (Int) -> Unit,
    onOpacity: (Float) -> Unit,
    onTextSize: (Float) -> Unit,
    onFont: (String) -> Unit,
    onEnableOverlay: () -> Unit,
    onDisableOverlay: () -> Unit
) {
    val backgrounds = listOf(0xE620272B.toInt(), 0xE6172A25.toInt(), 0xE6292238.toInt(), 0xE6252525.toInt())
    val textColors = listOf(0xFFFFFFFF.toInt(), 0xFFA7F3D0.toInt(), 0xFFFFD180.toInt(), 0xFFB3C7FF.toInt())
    Column(
        Modifier.fillMaxSize().background(Color(0xFF101214)).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("自律岛", style = MaterialTheme.typography.headlineLarge, color = Color.White)
            Text("让时间可见，让目标保持在眼前。", color = Color(0xFF9AA4A9))
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1E21)), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Layers, null, tint = Color(0xFFA7F3D0))
                    Text("悬浮窗", style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
                Text("开启后，时钟会显示在其他应用上方。首次使用需要授予悬浮窗权限。", color = Color(0xFFADB7BC))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onEnableOverlay, modifier = Modifier.weight(1f)) { Text("开启悬浮窗") }
                    OutlinedButton(onClick = onDisableOverlay, modifier = Modifier.weight(1f)) { Text("关闭") }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1E21)), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Palette, null, tint = Color(0xFFA7F3D0))
                    Text("悬浮窗外观", style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
                Text("背景颜色", color = Color.White)
                ColorChoices(backgrounds, backgroundColor, onBackgroundColor)
                Text("文字颜色", color = Color.White)
                ColorChoices(textColors, textColor, onTextColor)
                Text("背景透明度：${(opacity * 100).toInt()}%", color = Color.White)
                Slider(value = opacity, onValueChange = onOpacity, valueRange = 0.35f..1f)
                Text("字体大小：${textSize.toInt()} sp", color = Color.White)
                Slider(value = textSize, onValueChange = onTextSize, valueRange = 12f..30f)
                Text("字体", color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("sans" to "默认", "serif" to "衬线", "mono" to "等宽").forEach { (value, label) ->
                        FilterChip(selected = font == value, onClick = { onFont(value) }, label = { Text(label) })
                    }
                }
                Surface(color = Color(backgroundColor).copy(alpha = opacity), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))) {
                    Text("22:35:08  自律岛", Modifier.fillMaxWidth().padding(16.dp), color = Color(textColor), fontSize = textSize.sp)
                }
                Text("设置会自动保存，并在悬浮服务运行时同步。", color = Color(0xFF89959B), style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1E21)), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Timer, null, tint = Color(0xFFA7F3D0))
                Text("后续模块", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("任务打卡、专注计时、目标倒计时、使用时长统计和日历热力图将在后续阶段接入。", color = Color(0xFFADB7BC))
            }
        }
        Text("自律岛 · 版本 0.1.1 · 本地运行", color = Color(0xFF69757B), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ColorChoices(colors: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        colors.forEach { color ->
            Surface(
                onClick = { onSelect(color) }, modifier = Modifier.size(38.dp), shape = CircleShape,
                color = Color(color),
                border = if (selected == color) BorderStroke(2.dp, Color(0xFFA7F3D0)) else BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
            ) {}
        }
    }
}
