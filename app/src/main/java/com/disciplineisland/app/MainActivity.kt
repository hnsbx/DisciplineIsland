package com.disciplineisland.app

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.disciplineisland.app.overlay.OverlayService
import java.util.Calendar

private val PageBg = Color(0xFF101214)
private val CardBg = Color(0xFF1A1E21)
private val Accent = Color(0xFFA7F3D0)
private val MutedText = Color(0xFFADB7BC)
private val SubtleText = Color(0xFF8F9B9F)

class MainActivity : ComponentActivity() {
    private var pendingEnable = false
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* The foreground service can still run if notification permission is denied. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermissionIfNeeded()
        setContent {
            IslandTheme {
                IslandHome(
                    prefs = IslandPrefs.prefs(this),
                    onToggleOverlay = { enabled -> setOverlayEnabled(enabled) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (pendingEnable) {
            pendingEnable = false
            if (Settings.canDrawOverlays(this)) startOverlayService()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun setOverlayEnabled(enabled: Boolean) {
        if (!enabled) {
            pendingEnable = false
            stopService(Intent(this, OverlayService::class.java))
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            pendingEnable = true
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
            return
        }
        startOverlayService()
    }

    private fun startOverlayService() {
        ContextCompat.startForegroundService(
            this,
            Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_START)
        )
    }
}

@Composable
private fun IslandTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = PageBg,
            background = PageBg,
            surface = CardBg,
            onSurface = Color.White,
            surfaceVariant = Color(0xFF232A2E),
            onSurfaceVariant = MutedText,
            outline = Color(0xFF3A4448)
        ),
        content = content
    )
}

@Composable
private fun IslandHome(
    prefs: SharedPreferences,
    onToggleOverlay: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val running = OverlayState.running
    val canDrawOverlays = remember(running) { Settings.canDrawOverlays(context) }

    // Appearance
    var backgroundColor by remember { mutableIntStateOf(prefs.getInt(IslandPrefs.KEY_BG, 0xE620272B.toInt())) }
    var textColor by remember { mutableIntStateOf(prefs.getInt(IslandPrefs.KEY_TEXT, 0xFFFFFFFF.toInt())) }
    var opacity by remember { mutableFloatStateOf(prefs.getFloat(IslandPrefs.KEY_ALPHA, 0.90f)) }
    var textSize by remember { mutableFloatStateOf(prefs.getFloat(IslandPrefs.KEY_TEXT_SIZE, 18f)) }
    var font by remember { mutableStateOf(prefs.getString(IslandPrefs.KEY_FONT, "sans") ?: "sans") }

    // Content module switches
    var showClock by remember { mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_SHOW_CLOCK, true)) }
    var showText by remember { mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_SHOW_TEXT, false)) }
    var customText by remember { mutableStateOf(prefs.getString(IslandPrefs.KEY_CUSTOM_TEXT, "") ?: "") }
    var showCountdown by remember { mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_SHOW_COUNTDOWN, false)) }
    var countdownTarget by remember { mutableLongStateOf(prefs.getLong(IslandPrefs.KEY_COUNTDOWN_TARGET, 0L)) }
    var showCheckin by remember { mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_SHOW_CHECKIN, false)) }

    // Check-in tasks
    val tasks = remember { mutableStateListOf<TaskItem>().apply { addAll(TaskStore.load(prefs)) } }
    var newTaskName by remember { mutableStateOf("") }

    fun editPrefs(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
    }

    val backgrounds = listOf(0xE620272B.toInt(), 0xE6172A25.toInt(), 0xE6292238.toInt(), 0xE6252525.toInt())
    val textColors = listOf(0xFFFFFFFF.toInt(), 0xFFA7F3D0.toInt(), 0xFFFFD180.toInt(), 0xFFB3C7FF.toInt())

    Column(
        Modifier.fillMaxSize().background(PageBg).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("自律岛", style = MaterialTheme.typography.headlineLarge, color = Color.White)
            Text("让时间可见，让目标保持在眼前。", color = MutedText)
        }

        // 1. Overlay master switch
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Layers, null, tint = Accent)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (running) "悬浮窗运行中" else "悬浮窗已关闭",
                        style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(
                        if (!canDrawOverlays && !running) "开启时会跳到系统设置，授予“显示在其他应用上层”后返回即可。"
                        else if (running) "拖动移动，右下角拖动改大小，双击折叠成圆点。"
                        else "打开后，下方勾选的内容会一直显示在其他应用上方。",
                        color = MutedText, style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = running,
                    onCheckedChange = onToggleOverlay,
                    colors = switchColors()
                )
            }
        }

        // 2. Overlay content modules
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Palette, null, tint = Accent)
                    Text("悬浮窗显示内容", style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
                Text("每个功能都是独立开关，打开后立即同步到悬浮窗。", color = MutedText, style = MaterialTheme.typography.bodySmall)

                ToggleRow(
                    icon = Icons.Default.Edit,
                    title = "自定义文字",
                    subtitle = "一直显示你想写的那句话",
                    checked = showText,
                    onCheckedChange = { showText = it; editPrefs { putBoolean(IslandPrefs.KEY_SHOW_TEXT, it) } }
                )
                if (showText) {
                    OutlinedTextField(
                        value = customText,
                        onValueChange = { customText = it; editPrefs { putString(IslandPrefs.KEY_CUSTOM_TEXT, it) } },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        placeholder = { Text("例如：此刻的专注，是未来的底气") },
                        label = { Text("文字内容") }
                    )
                }

                ToggleRow(
                    icon = Icons.Default.AccessTime,
                    title = "时钟",
                    subtitle = "显示当前时间（时:分:秒）",
                    checked = showClock,
                    onCheckedChange = { showClock = it; editPrefs { putBoolean(IslandPrefs.KEY_SHOW_CLOCK, it) } }
                )

                ToggleRow(
                    icon = Icons.Default.HourglassBottom,
                    title = "倒计时",
                    subtitle = if (countdownTarget > 0L) "目标：${DisplayFormat.targetDateText(countdownTarget)}" else "还没有设置目标时间",
                    checked = showCountdown,
                    onCheckedChange = { showCountdown = it; editPrefs { putBoolean(IslandPrefs.KEY_SHOW_COUNTDOWN, it) } }
                )
                if (showCountdown) {
                    OutlinedButton(
                        onClick = {
                            pickTargetDateTime(context, countdownTarget) { picked ->
                                countdownTarget = picked
                                editPrefs { putLong(IslandPrefs.KEY_COUNTDOWN_TARGET, picked) }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (countdownTarget > 0L) "修改目标时间" else "设置目标时间")
                    }
                    if (countdownTarget > 0L) {
                        Text(
                            "当前显示：${DisplayFormat.countdownText(countdownTarget)}",
                            color = MutedText, style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                ToggleRow(
                    icon = Icons.Default.Checklist,
                    title = "打卡进度",
                    subtitle = "在悬浮窗显示今日打卡完成数",
                    checked = showCheckin,
                    onCheckedChange = { showCheckin = it; editPrefs { putBoolean(IslandPrefs.KEY_SHOW_CHECKIN, it) } }
                )
            }
        }

        // 3. Check-in tasks
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.CheckCircle, null, tint = Accent)
                    Text("打卡签到", style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
                Text(
                    if (tasks.isEmpty()) "添加你的任务，每天点一次“打卡”，连续天数会自动累计。"
                    else "今日已完成 ${tasks.count { TaskStore.isCheckedToday(it) }}/${tasks.size}，再点一次即可撤销今日打卡。",
                    color = MutedText, style = MaterialTheme.typography.bodySmall
                )

                tasks.forEachIndexed { index, task ->
                    val checkedToday = TaskStore.isCheckedToday(task)
                    val streak = TaskStore.streak(task)
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(task.name, color = Color.White, style = MaterialTheme.typography.titleMedium)
                            Text(
                                when {
                                    checkedToday && streak > 0 -> "今日已打卡 · 连续 $streak 天"
                                    checkedToday -> "今日已打卡"
                                    streak > 0 -> "今日未打卡 · 连续 $streak 天"
                                    else -> "今日未打卡"
                                },
                                color = SubtleText, style = MaterialTheme.typography.bodySmall
                            )
                        }
                        FilledTonalButton(onClick = {
                            tasks[index] = TaskStore.toggleToday(task)
                            TaskStore.save(prefs, tasks)
                        }) {
                            Text(if (checkedToday) "已打卡" else "打卡")
                        }
                        IconButton(onClick = {
                            tasks.removeAt(index)
                            TaskStore.save(prefs, tasks)
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "删除任务", tint = SubtleText)
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                OutlinedTextField(
                    value = newTaskName,
                    onValueChange = { newTaskName = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("新任务") },
                    placeholder = { Text("例如：早起 / 背单词 30 分钟 / 运动") }
                )
                Button(
                    onClick = {
                        val name = newTaskName.trim()
                        if (name.isNotEmpty()) {
                            tasks.add(TaskItem(TaskStore.newId(), name, emptyList()))
                            TaskStore.save(prefs, tasks)
                            newTaskName = ""
                        }
                    },
                    enabled = newTaskName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("添加任务") }
            }
        }

        // 4. Appearance
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Palette, null, tint = Accent)
                    Text("悬浮窗外观", style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
                Text("背景颜色", color = Color.White)
                ColorChoices(backgrounds, backgroundColor) {
                    backgroundColor = it
                    editPrefs { putInt(IslandPrefs.KEY_BG, it) }
                }
                Text("文字颜色", color = Color.White)
                ColorChoices(textColors, textColor) {
                    textColor = it
                    editPrefs { putInt(IslandPrefs.KEY_TEXT, it) }
                }
                Text("背景透明度：${(opacity * 100).toInt()}%", color = Color.White)
                Slider(
                    value = opacity,
                    onValueChange = { opacity = it; editPrefs { putFloat(IslandPrefs.KEY_ALPHA, it) } },
                    valueRange = 0.35f..1f
                )
                Text("字体大小：${textSize.toInt()} sp", color = Color.White)
                Slider(
                    value = textSize,
                    onValueChange = { textSize = it; editPrefs { putFloat(IslandPrefs.KEY_TEXT_SIZE, it) } },
                    valueRange = 12f..30f
                )
                Text("字体", color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("sans" to "默认", "serif" to "衬线", "mono" to "等宽").forEach { (value, label) ->
                        FilterChip(
                            selected = font == value,
                            onClick = { font = value; editPrefs { putString(IslandPrefs.KEY_FONT, value) } },
                            label = { Text(label) }
                        )
                    }
                }

                // Live preview of what the floating window will look like.
                val previewLines = buildList {
                    if (showClock) add("22:35:08")
                    if (showText && customText.isNotBlank()) add(customText.trim())
                    if (showCountdown) add(DisplayFormat.countdownText(countdownTarget))
                    if (showCheckin) {
                        add("今日打卡 ${tasks.count { TaskStore.isCheckedToday(it) }}/${tasks.size}")
                    }
                    if (isEmpty()) add("自律岛")
                }
                val previewFont = when (font) {
                    "serif" -> FontFamily.Serif
                    "mono" -> FontFamily.Monospace
                    else -> FontFamily.Default
                }
                Surface(
                    color = Color(backgroundColor).copy(alpha = opacity),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        previewLines.forEach { line ->
                            Text(
                                line,
                                color = Color(textColor),
                                fontSize = textSize.coerceAtMost(22f).sp,
                                fontFamily = previewFont,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Text("外观与开关设置会自动保存，并在悬浮服务运行时同步。", color = SubtleText, style = MaterialTheme.typography.bodySmall)
            }
        }

        Text("自律岛 · 版本 0.2.0 · 本地运行", color = Color(0xFF69757B), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun switchColors() = SwitchDefaults.colors(
    checkedThumbColor = PageBg,
    checkedTrackColor = Accent,
    uncheckedThumbColor = SubtleText,
    uncheckedTrackColor = Color(0xFF2A3236),
    uncheckedBorderColor = Color(0xFF3A4448)
)

@Composable
private fun ToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, color = SubtleText, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = switchColors())
    }
}

@Composable
private fun ColorChoices(colors: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        colors.forEach { color ->
            Surface(
                onClick = { onSelect(color) },
                modifier = Modifier.size(38.dp),
                shape = CircleShape,
                color = Color(color),
                border = if (selected == color) BorderStroke(2.dp, Accent)
                else BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
            ) {}
        }
    }
}

private fun pickTargetDateTime(context: Context, initial: Long, onPicked: (Long) -> Unit) {
    val cal = Calendar.getInstance().apply {
        timeInMillis = if (initial > 0L) initial else System.currentTimeMillis() + 24L * 3600_000L
    }
    DatePickerDialog(
        context,
        { _, year, month, day ->
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    val picked = Calendar.getInstance().apply {
                        set(year, month, day, hour, minute, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onPicked(picked.timeInMillis)
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                true
            ).show()
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH)
    ).show()
}
