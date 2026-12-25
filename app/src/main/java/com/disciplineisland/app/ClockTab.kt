package com.disciplineisland.app

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Preset backgrounds for the big clock (dark ones look best on a desk, a couple of paper tones are included). */
internal val ClockBgPresets = listOf(
    0xFF0D1613.toInt(), 0xFF101214.toInt(), 0xFF1A2330.toInt(), 0xFF1E2A25.toInt(),
    0xFF2A1F2E.toInt(), 0xFF2C2418.toInt(), 0xFF0F2A2A.toInt(), 0xFF12161A.toInt(),
    0xFFF2F5F2.toInt(), 0xFFFAF6EC.toInt()
)

internal fun formatUsage(ms: Long): String {
    val v = ms.coerceAtLeast(0L)
    if (v < 60_000L) return if (v <= 0L) "0 分钟" else "不到 1 分钟"
    val totalMin = v / 60_000L
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h > 0 && m > 0 -> "$h 小时 $m 分"
        h > 0 -> "$h 小时"
        else -> "$m 分钟"
    }
}

internal fun formatMinutes(minutes: Int): String {
    val m = minutes.coerceAtLeast(1)
    val h = m / 60
    val r = m % 60
    return when {
        h > 0 && r > 0 -> "$h 小时 $r 分"
        h > 0 -> "$h 小时"
        else -> "$m 分钟"
    }
}

private fun appColor(pkg: String): Color {
    val palette = listOf(
        Color(0xFF2BAE67), Color(0xFF1F2024), Color(0xFFFB7299), Color(0xFF3B82F6),
        Color(0xFFE07A5F), Color(0xFF8B5CF6), Color(0xFF0EA5E9), Color(0xFFF59E0B)
    )
    return palette[(pkg.hashCode() and 0x7FFFFFFF) % palette.size]
}

// ---------------------------------------------------------------------------
// Tab 3: 时钟（上：屏幕使用；下：大屏时钟）
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClockTab(state: IslandUiState) {
    val context = LocalContext.current
    val prefs = state.prefs

    // ----- 大屏时钟状态 -----
    var clockBg by remember { mutableIntStateOf(prefs.getInt(IslandPrefs.KEY_CLOCK_BG, IslandPrefs.DEFAULT_CLOCK_BG)) }
    var clockPhoto by remember { mutableStateOf(prefs.getString(IslandPrefs.KEY_CLOCK_PHOTO, "") ?: "") }
    var showSeconds by remember { mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_CLOCK_SHOW_SECONDS, true)) }
    var showDate by remember { mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_CLOCK_SHOW_DATE, true)) }
    var keepOn by remember { mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_CLOCK_KEEP_ON, true)) }
    var customColor by remember { mutableStateOf(false) }

    val pickClockPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            // 时钟背景用单独前缀保存，不再删掉悬浮窗的相册图片
            val path = PhotoStore.copyFromUri(context, uri, PhotoStore.PREFIX_CLOCK)
            if (path != null) {
                clockPhoto = path
                prefs.edit().putString(IslandPrefs.KEY_CLOCK_PHOTO, path).apply()
            }
        }
    }

    // ----- 屏幕使用 / 提醒状态 -----
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var granted by remember { mutableStateOf(UsageStore.granted(context)) }
    var range by remember { mutableIntStateOf(0) } // 0 今日 / 1 近7日
    var expanded by remember { mutableStateOf(false) }
    var remindOn by remember { mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_REMIND_ON, false)) }
    var remindMode by remember { mutableStateOf(prefs.getString(IslandPrefs.KEY_REMIND_MODE, "quota") ?: "quota") }
    var remindMinutes by remember { mutableIntStateOf(prefs.getInt(IslandPrefs.KEY_REMIND_MINUTES, 60)) }
    var remindCdEnd by remember { mutableLongStateOf(prefs.getLong(IslandPrefs.KEY_REMIND_CD_END, 0L)) }
    var alertActive by remember { mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_ALERT_ACTIVE, false)) }
    var showRemindSheet by remember { mutableStateOf(false) }

    var daily by remember { mutableStateOf(List(7) { 0L }) }
    var apps by remember { mutableStateOf<List<AppUsage>>(emptyList()) }
    var usageTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            granted = UsageStore.granted(context)
            remindOn = prefs.getBoolean(IslandPrefs.KEY_REMIND_ON, false)
            remindMode = prefs.getString(IslandPrefs.KEY_REMIND_MODE, "quota") ?: "quota"
            remindMinutes = prefs.getInt(IslandPrefs.KEY_REMIND_MINUTES, 60)
            remindCdEnd = prefs.getLong(IslandPrefs.KEY_REMIND_CD_END, 0L)
            alertActive = prefs.getBoolean(IslandPrefs.KEY_ALERT_ACTIVE, false)
            delay(500)
        }
    }

    // 每 15 秒或切换范围 / 展开明细时重新统计
    val usageBucket = (now / 15_000L).toInt()
    LaunchedEffect(usageBucket, range, expanded, granted) {
        if (granted) {
            daily = UsageStore.dailyTotals(context, System.currentTimeMillis())
            apps = if (expanded) {
                UsageStore.appUsage(context, if (range == 0) 1 else 7, System.currentTimeMillis())
            } else emptyList()
            usageTick++
        } else {
            daily = List(7) { 0L }
            apps = emptyList()
        }
    }

    val todayTotal = daily.lastOrNull() ?: 0L
    val weekTotal = daily.sum()
    val shownTotal = if (range == 0) todayTotal else weekTotal
    val limitMs = remindMinutes * 60_000L

    val photo = remember(clockPhoto) {
        if (clockPhoto.isNotEmpty()) PhotoStore.load(clockPhoto, 960) else null
    }
    val bgColor = Color(clockBg)
    val lightBg = photo == null && bgColor.luminance() > 0.45f
    val clockInk = if (lightBg) Color(0xFF182124) else Color(0xFFF2F7F4)
    val timeText = SimpleDateFormat(if (showSeconds) "HH:mm:ss" else "HH:mm", Locale.getDefault()).format(Date(now))
    val dateText = SimpleDateFormat("M月d日 EEEE", Locale.CHINA).format(Date(now))

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text("时钟", style = MaterialTheme.typography.headlineLarge, color = OnBg)
            Text("屏幕使用 · 大屏时钟", color = MutedText, style = MaterialTheme.typography.bodySmall)
        }

        // 「时间到」提醒条（在 App 内也能解除）
        if (alertActive) {
            Surface(color = RedSoft, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "⏰ 时间到啦，放下手机歇一会儿吧",
                        color = Color(0xFF9B2F2F), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "知道了", color = Color(0xFF9B2F2F), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                            prefs.edit().putBoolean(IslandPrefs.KEY_ALERT_ACTIVE, false).apply()
                            alertActive = false
                        }.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // ---------------- 屏幕使用 ----------------
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("屏幕使用", style = MaterialTheme.typography.titleMedium, color = OnBg, modifier = Modifier.weight(1f))
                    SegToggle(
                        options = listOf("今日", "近7日"),
                        selected = range,
                        onSelect = { range = it }
                    )
                }

                if (!granted) {
                    Text(
                        "还没有「使用情况访问权限」，无法读取手机使用时间。开启后这里会显示今日与近7日的时长、各应用明细。",
                        color = MutedText, fontSize = 12.sp, lineHeight = 17.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "—",
                            color = OnBg, fontSize = 28.sp, fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(10.dp))
                        OutlinedButton(
                            onClick = {
                                try {
                                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                } catch (_: Exception) {
                                }
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("去开启权限", fontSize = 12.sp) }
                    }
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            formatUsage(shownTotal),
                            color = OnBg, fontSize = 26.sp, fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (range == 0) "今日已用" else "近7日累计",
                            color = SubtleText, fontSize = 10.5.sp,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                    if (range == 1) {
                        val avg = weekTotal / 7
                        Text("日均 ${formatUsage(avg)}", color = SubtleText, fontSize = 11.sp)
                        WeekBars(daily)
                    }
                }

                Box(Modifier.fillMaxWidth().height(1.dp).background(OutlineSoft))

                // 使用提醒一行
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(AccentDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Notifications, contentDescription = null,
                            tint = Accent, modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { showRemindSheet = true }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("使用提醒", color = OnBg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (remindMode == "countdown") "倒计时" else "今日额度",
                                color = Accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(AccentDark)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                        val desc = when {
                            remindMode == "countdown" -> {
                                if (remindCdEnd > now) "还剩 ${formatRemaining(remindCdEnd - now)}后提醒"
                                else "${formatMinutes(remindMinutes)}后提醒"
                            }
                            granted -> {
                                val left = (limitMs - todayTotal).coerceAtLeast(0L)
                                if (left <= 0L) "每日上限 ${formatMinutes(remindMinutes)} · 今日额度已用完"
                                else "每日上限 ${formatMinutes(remindMinutes)} · 今日还剩 ${formatUsage(left)}"
                            }
                            else -> "每日上限 ${formatMinutes(remindMinutes)}"
                        }
                        Text(desc, color = SubtleText, fontSize = 11.sp)
                    }
                    Switch(
                        checked = remindOn,
                        onCheckedChange = { on ->
                            remindOn = on
                            val e = prefs.edit().putBoolean(IslandPrefs.KEY_REMIND_ON, on)
                            if (on && remindMode == "countdown" && remindCdEnd <= System.currentTimeMillis()) {
                                val end = System.currentTimeMillis() + limitMs
                                e.putLong(IslandPrefs.KEY_REMIND_CD_END, end)
                                remindCdEnd = end
                            }
                            if (on) {
                                e.remove(IslandPrefs.KEY_QUOTA_ALERT_DAY)
                                e.putBoolean(IslandPrefs.KEY_ALERT_ACTIVE, false)
                                alertActive = false
                            }
                            e.apply()
                        },
                        colors = switchColors()
                    )
                }
                if (remindOn && granted) {
                    val frac = when {
                        remindMode == "countdown" -> {
                            val total = limitMs.coerceAtLeast(1L)
                            ((remindCdEnd - now).coerceAtLeast(0L).toFloat() / total).coerceIn(0f, 1f)
                        }
                        else -> (todayTotal.toFloat() / limitMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    }
                    Box(
                        Modifier
                            .padding(start = 39.dp)
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(FieldBg)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(frac)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (remindMode == "countdown") Accent else Accent)
                        )
                    }
                }

                Box(Modifier.fillMaxWidth().height(1.dp).background(OutlineSoft))

                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .clickable { expanded = !expanded }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (expanded) "收起各应用明细" else "查看各应用明细",
                        color = MutedText, fontSize = 12.sp, modifier = Modifier.weight(1f)
                    )
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null, tint = SubtleText, modifier = Modifier.size(18.dp)
                    )
                }

                if (expanded) {
                    if (!granted) {
                        Text("开启使用情况访问权限后可查看各应用使用时间。", color = SubtleText, fontSize = 11.5.sp)
                    } else if (apps.isEmpty()) {
                        Text("暂时读不到应用使用数据。", color = SubtleText, fontSize = 11.5.sp)
                    } else {
                        val maxMs = apps.maxOf { it.ms }.coerceAtLeast(1L)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            apps.forEach { app ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val icon = app.icon
                                    if (icon != null) {
                                        Image(
                                            bitmap = icon,
                                            contentDescription = app.label,
                                            modifier = Modifier.size(22.dp),
                                            contentScale = ContentScale.Fit
                                        )
                                    } else {
                                        Box(
                                            Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(appColor(app.pkg)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                app.label.take(1),
                                                color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        app.label, color = OnBg, fontSize = 12.sp,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(82.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(FieldBg)
                                    ) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth((app.ms.toFloat() / maxMs).coerceIn(0.03f, 1f))
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(Accent.copy(alpha = 0.82f))
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        formatUsage(app.ms), color = MutedText, fontSize = 10.5.sp,
                                        modifier = Modifier.width(62.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                        maxLines = 1
                                    )
                                }
                            }
                            Text(
                                if (range == 0) "以上为今日各应用使用时间" else "以上为近 7 日各应用使用时间",
                                color = SubtleText, fontSize = 10.5.sp
                            )
                        }
                    }
                }
            }
        }

        // ---------------- 大屏时钟 ----------------
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("大屏时钟", style = MaterialTheme.typography.titleMedium, color = OnBg)

                Box(
                    Modifier.fillMaxWidth().aspectRatio(16f / 9.4f).clip(RoundedCornerShape(16.dp))
                        .background(bgColor),
                    contentAlignment = Alignment.Center
                ) {
                    if (photo != null) {
                        androidx.compose.foundation.Image(
                            bitmap = photo.asImageBitmap(),
                            contentDescription = "大屏时钟背景预览",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            timeText, color = clockInk, fontSize = 36.sp,
                            fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp
                        )
                        if (showDate) {
                            Text(
                                dateText, color = clockInk.copy(alpha = 0.66f),
                                fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                Button(
                    onClick = { context.startActivity(Intent(context, ClockFullscreenActivity::class.java)) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("进入大屏时钟（横屏全屏）")
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = showSeconds,
                        onClick = {
                            showSeconds = !showSeconds
                            prefs.edit().putBoolean(IslandPrefs.KEY_CLOCK_SHOW_SECONDS, showSeconds).apply()
                        },
                        label = { Text("显示秒", fontSize = 12.sp) },
                        colors = chipColors()
                    )
                    FilterChip(
                        selected = showDate,
                        onClick = {
                            showDate = !showDate
                            prefs.edit().putBoolean(IslandPrefs.KEY_CLOCK_SHOW_DATE, showDate).apply()
                        },
                        label = { Text("显示日期", fontSize = 12.sp) },
                        colors = chipColors()
                    )
                    FilterChip(
                        selected = keepOn,
                        onClick = {
                            keepOn = !keepOn
                            prefs.edit().putBoolean(IslandPrefs.KEY_CLOCK_KEEP_ON, keepOn).apply()
                        },
                        label = { Text("屏幕常亮", fontSize = 12.sp) },
                        colors = chipColors()
                    )
                }

                Text("底色", color = OnBg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ClockBgPresets.forEach { c ->
                        val sel = clockPhoto.isEmpty() && (c and 0xFFFFFF) == (clockBg and 0xFFFFFF)
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                                .border(if (sel) 2.dp else 0.5.dp, if (sel) Accent else OutlineSoft, CircleShape)
                                .clickable {
                                    clockBg = c
                                    prefs.edit().putInt(IslandPrefs.KEY_CLOCK_BG, c).apply()
                                }
                        )
                    }
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(FieldBg)
                            .border(0.5.dp, Accent.copy(alpha = 0.6f), CircleShape)
                            .clickable { customColor = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "自定义底色", tint = Accent, modifier = Modifier.size(16.dp))
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { pickClockPhoto.launch("image/*") }) {
                        Text(if (clockPhoto.isEmpty()) "用相册图片做背景" else "更换相册图片")
                    }
                    if (clockPhoto.isNotEmpty()) {
                        Text(
                            "清除图片", color = Accent, fontSize = 12.sp,
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                                clockPhoto = ""
                                prefs.edit().putString(IslandPrefs.KEY_CLOCK_PHOTO, "").apply()
                            }.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Text(
                    "底色可从色板选或自定义颜色，也可以用自己的相册图片；用图片时文字自动变白并加一层压暗。",
                    color = SubtleText, fontSize = 11.sp, lineHeight = 16.sp
                )
            }
        }
    }

    if (showRemindSheet) {
        RemindSheet(
            granted = granted,
            totalToday = todayTotal,
            mode = remindMode,
            minutes = remindMinutes,
            vibrate = prefs.getBoolean(IslandPrefs.KEY_REMIND_VIBRATE, true),
            onDismiss = { showRemindSheet = false },
            onSave = { newMode, newMinutes, newVibrate, start ->
                val e = prefs.edit()
                    .putString(IslandPrefs.KEY_REMIND_MODE, newMode)
                    .putInt(IslandPrefs.KEY_REMIND_MINUTES, newMinutes)
                    .putBoolean(IslandPrefs.KEY_REMIND_VIBRATE, newVibrate)
                if (newMode == "countdown") {
                    if (start) {
                        e.putLong(IslandPrefs.KEY_REMIND_CD_END, System.currentTimeMillis() + newMinutes * 60_000L)
                        e.putBoolean(IslandPrefs.KEY_REMIND_ON, true)
                        e.putBoolean(IslandPrefs.KEY_ALERT_ACTIVE, false)
                    }
                } else {
                    e.remove(IslandPrefs.KEY_REMIND_CD_END)
                    if (start) {
                        e.putBoolean(IslandPrefs.KEY_REMIND_ON, true)
                        e.remove(IslandPrefs.KEY_QUOTA_ALERT_DAY)
                        e.putBoolean(IslandPrefs.KEY_ALERT_ACTIVE, false)
                    }
                }
                e.apply()
                remindMode = newMode
                remindMinutes = newMinutes
                remindCdEnd = prefs.getLong(IslandPrefs.KEY_REMIND_CD_END, 0L)
                remindOn = prefs.getBoolean(IslandPrefs.KEY_REMIND_ON, false)
                alertActive = prefs.getBoolean(IslandPrefs.KEY_ALERT_ACTIVE, false)
                showRemindSheet = false
            }
        )
    }

    if (customColor) {
        ColorPickerDialog(
            title = "大屏时钟底色",
            initial = clockBg,
            onDismiss = { customColor = false },
            onConfirm = { color ->
                clockBg = color or 0xFF000000.toInt()
                prefs.edit().putInt(IslandPrefs.KEY_CLOCK_BG, clockBg).apply()
                customColor = false
            }
        )
    }
}

/** 今日 / 近7日 segmented toggle (two text options). */
@Composable
private fun SegToggle(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(999.dp)).background(FieldBg).padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Text(
                label,
                color = if (on) Accent else MutedText,
                fontSize = 11.sp,
                fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (on) CardBg else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

/** Seven bars, oldest on the left and today on the right. */
@Composable
private fun WeekBars(daily: List<Long>) {
    val maxVal = (daily.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val weekLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    val todayCal = Calendar.getInstance()
    val todayIdx = (todayCal.get(Calendar.DAY_OF_WEEK) + 5) % 7
    Row(
        Modifier.fillMaxWidth().height(92.dp).padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        daily.forEachIndexed { i, ms ->
            val isToday = i == 6
            val hDp = ((ms.toFloat() / maxVal) * 52f).coerceAtLeast(if (ms > 0) 4f else 2f)
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                if (isToday) {
                    Text(
                        formatUsage(ms).replace(" 分钟", "分").replace(" 小时 ", "h").replace(" 小时", "h"),
                        color = Accent, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(hDp.dp)
                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                        .background(if (isToday) Accent else Color(0xFFB4DACB))
                )
                Text(
                    if (isToday) "今" else weekLabels[(todayIdx - (6 - i) + 7) % 7],
                    color = if (isToday) Accent else SubtleText,
                    fontSize = 9.5.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

/** Bottom sheet: switch between 今日额度 and 倒计时, pick minutes, toggle vibration, start. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RemindSheet(
    granted: Boolean,
    totalToday: Long,
    mode: String,
    minutes: Int,
    vibrate: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Int, Boolean, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selMode by remember { mutableStateOf(mode) }
    var custom by remember { mutableStateOf(minutes) }
    var customText by remember { mutableStateOf(minutes.toString()) }
    var vib by remember { mutableStateOf(vibrate) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = CardBg) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("使用提醒", style = MaterialTheme.typography.titleLarge, color = OnBg)
            Text(
                "到点后悬浮窗会变深红并显示「时间到」；轻点悬浮窗，或在这里点「知道了」即可解除。",
                color = MutedText, fontSize = 12.sp, lineHeight = 17.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selMode == "quota", onClick = { selMode = "quota" },
                    label = { Text("今日额度") }, colors = chipColors()
                )
                FilterChip(
                    selected = selMode == "countdown", onClick = { selMode = "countdown" },
                    label = { Text("倒计时") }, colors = chipColors()
                )
            }
            Text(
                if (selMode == "quota") "每天使用手机累计达到额度时提醒一次"
                else "从现在开始倒计时，时间到提醒一次",
                color = MutedText, fontSize = 12.sp
            )
            Text("时长：${formatMinutes(custom)}", color = OnBg, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 60, 90, 120).forEach { m ->
                    FilterChip(
                        selected = custom == m,
                        onClick = { custom = m; customText = m.toString() },
                        label = { Text("$m 分", fontSize = 12.sp) },
                        colors = chipColors()
                    )
                }
            }
            OutlinedTextField(
                value = customText,
                onValueChange = { s ->
                    customText = s.filter { it.isDigit() }.take(3)
                    val v = customText.toIntOrNull()
                    if (v != null && v in 1..600) custom = v
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("自定义分钟（1–600）") }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("震动提醒", color = OnBg, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Switch(checked = vib, onCheckedChange = { vib = it }, colors = switchColors())
            }
            if (selMode == "quota") {
                Text(
                    if (!granted) "需要先开启系统「使用情况访问权限」才能统计今日使用时长。"
                    else if (custom * 60_000L <= totalToday) "今日已用 ${formatUsage(totalToday)}，已超过该额度，开启后会立刻提醒。"
                    else "今日已用 ${formatUsage(totalToday)}，额度还剩 ${formatUsage(custom * 60_000L - totalToday)}。",
                    color = if (granted && custom * 60_000L <= totalToday) Color(0xFFB23A3A) else SubtleText,
                    fontSize = 11.5.sp, lineHeight = 16.sp
                )
            } else {
                Text("将在 ${formatMinutes(custom)}后提醒；同一时刻只跑一个倒计时提醒。", color = SubtleText, fontSize = 11.5.sp)
            }
            Button(
                onClick = { onSave(selMode, custom.coerceIn(1, 600), vib, true) },
                enabled = custom in 1..600,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text(if (selMode == "quota") "开启提醒" else "开始倒计时提醒") }
        }
    }
}
