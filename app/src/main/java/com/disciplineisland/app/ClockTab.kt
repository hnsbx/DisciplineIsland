package com.disciplineisland.app

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Preset backgrounds for the big clock (dark ones look best on a desk, a couple of paper tones are included). */
internal val ClockBgPresets = listOf(
    0xFF0D1613.toInt(), 0xFF101214.toInt(), 0xFF1A2330.toInt(), 0xFF1E2A25.toInt(),
    0xFF2A1F2E.toInt(), 0xFF2C2418.toInt(), 0xFF0F2A2A.toInt(), 0xFF12161A.toInt(),
    0xFFF2F5F2.toInt(), 0xFFFAF6EC.toInt()
)

internal fun formatRemaining(ms: Long): String {
    val total = ((ms.coerceAtLeast(0L) + 999L) / 1000L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

internal fun formatDurationSec(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val r = s % 60
    return when {
        h > 0 && r == 0 && m == 0 -> "$h 小时"
        h > 0 -> "$h 小时 $m 分"
        m > 0 && r > 0 -> "$m 分 $r 秒"
        m > 0 -> "$m 分钟"
        else -> "$r 秒"
    }
}

internal fun todoDetail(t: TodoItem): String = if (t.mode == "deadline") {
    if (t.deadlineAt <= 0L) "未设置截止时刻"
    else "截至 " + SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(t.deadlineAt))
} else {
    "时长 ${formatDurationSec(t.durationSec)}"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClockTab(state: IslandUiState) {
    val context = LocalContext.current
    val prefs = state.prefs

    var clockBg by remember { mutableIntStateOf(prefs.getInt(IslandPrefs.KEY_CLOCK_BG, IslandPrefs.DEFAULT_CLOCK_BG)) }
    var clockPhoto by remember { mutableStateOf(prefs.getString(IslandPrefs.KEY_CLOCK_PHOTO, "") ?: "") }
    var showSeconds by remember { mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_CLOCK_SHOW_SECONDS, true)) }
    var showDate by remember { mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_CLOCK_SHOW_DATE, true)) }
    var keepOn by remember { mutableStateOf(prefs.getBoolean(IslandPrefs.KEY_CLOCK_KEEP_ON, true)) }
    var customColor by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var finishedName by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }

    val pickClockPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val path = PhotoStore.copyFromUri(context, uri)
            if (path != null) {
                clockPhoto = path
                prefs.edit().putString(IslandPrefs.KEY_CLOCK_PHOTO, path).apply()
            }
        }
    }

    val active = ClockCountdown.active(prefs)
    val activeRemaining = if (active != null) ClockCountdown.remainingMs(active, now) else 0L
    LaunchedEffect(active?.id, active?.running, activeRemaining <= 0L) {
        if (active != null && activeRemaining <= 0L) {
            // The alarm receiver posts the notification; here we only reset the page state.
            ClockCountdown.clearState(prefs)
            finishedName = active.name
            reload++
        }
    }
    val todos = remember(reload) { TodoStore.load(prefs) }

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
            Text("横屏大屏时钟 + 待办倒计时", color = MutedText, style = MaterialTheme.typography.bodySmall)
        }

        finishedName?.let { n ->
            Surface(color = AccentDark, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "⏰「$n」倒计时结束",
                        color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "知道了", color = Accent, fontSize = 12.sp,
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { finishedName = null }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // ---------------- 板块 1：大屏时钟 ----------------
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("大屏时钟", style = MaterialTheme.typography.titleMedium, color = OnBg, modifier = Modifier.weight(1f))
                    Text(
                        "板块 1", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(AccentDark)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Box(
                    Modifier.fillMaxWidth().aspectRatio(16f / 9.4f).clip(RoundedCornerShape(16.dp))
                        .background(bgColor),
                    contentAlignment = Alignment.Center
                ) {
                    if (photo != null) {
                        Image(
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
                    onClick = { context.startActivity(android.content.Intent(context, ClockFullscreenActivity::class.java)) },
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

        // ---------------- 板块 2：待办倒计时 ----------------
        if (active != null) {
            ActiveCountdownCard(
                a = active,
                remaining = activeRemaining,
                onPauseResume = {
                    if (active.running) ClockCountdown.pause(context) else ClockCountdown.resume(context)
                    reload++
                },
                onStop = {
                    ClockCountdown.stop(context)
                    reload++
                }
            )
        } else {
            TodoListCard(
                todos = todos,
                now = now,
                onAddClick = { showAdd = true },
                onStart = { todo ->
                    if (ClockCountdown.start(context, todo)) {
                        finishedName = null
                        reload++
                    } else {
                        val msg = if (todo.mode == "deadline" && todo.deadlineAt <= System.currentTimeMillis()) {
                            "这个待办的截止时刻已经过了"
                        } else "已有一个倒计时在跑，先结束它再开始新的"
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                onDelete = { todo ->
                    TodoStore.save(prefs, todos.filter { it.id != todo.id })
                    reload++
                }
            )
        }
    }

    if (showAdd) {
        AddTodoSheet(
            onDismiss = { showAdd = false },
            onAdd = { todo ->
                TodoStore.save(prefs, TodoStore.load(prefs) + todo)
                showAdd = false
                reload++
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

@Composable
private fun ActiveCountdownCard(
    a: ClockCountdown.Active,
    remaining: Long,
    onPauseResume: () -> Unit,
    onStop: () -> Unit
) {
    val total = a.totalMs.coerceAtLeast(1L)
    val frac = (remaining.toFloat() / total).coerceIn(0f, 1f)
    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("待办倒计时", style = MaterialTheme.typography.titleMedium, color = OnBg, modifier = Modifier.weight(1f))
                Text(
                    if (a.running) "进行中" else "已暂停",
                    color = if (a.running) Accent else MutedText,
                    fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(999.dp))
                        .background(if (a.running) AccentDark else FieldBg)
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
            Box(
                Modifier.padding(top = 10.dp, bottom = 6.dp).size(212.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val sw = 14.dp.toPx()
                    val inset = sw / 2f
                    val arcSize = Size(size.width - sw, size.height - sw)
                    val tl = Offset(inset, inset)
                    drawArc(
                        color = FieldBg, startAngle = -90f, sweepAngle = 360f, useCenter = false,
                        topLeft = tl, size = arcSize, style = Stroke(sw, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Accent, startAngle = -90f, sweepAngle = 360f * frac, useCenter = false,
                        topLeft = tl, size = arcSize, style = Stroke(sw, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        formatRemaining(remaining),
                        fontSize = 42.sp, fontWeight = FontWeight.Bold, color = OnBg
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${a.name} · 共 ${formatRemaining(total)}",
                        fontSize = 11.sp, color = SubtleText
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onPauseResume,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentDark, contentColor = Accent)
                ) { Text(if (a.running) "暂停" else "继续", fontWeight = FontWeight.SemiBold) }
                OutlinedButton(
                    onClick = onStop,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(15.dp)
                ) { Text("结束", fontWeight = FontWeight.SemiBold) }
            }
            Text(
                "切到后台照常计时，到点会通知 + 震动",
                color = SubtleText, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

@Composable
private fun TodoListCard(
    todos: List<TodoItem>,
    now: Long,
    onAddClick: () -> Unit,
    onStart: (TodoItem) -> Unit,
    onDelete: (TodoItem) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("待办倒计时", style = MaterialTheme.typography.titleMedium, color = OnBg, modifier = Modifier.weight(1f))
                Text(
                    "＋ 新建待办", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(AccentDark)
                        .clickable { onAddClick() }.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            if (todos.isEmpty()) {
                Text(
                    "还没有待办。点「＋ 新建待办」加一个，设置时长或截至时刻，点开始就会倒计时。",
                    color = MutedText, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                )
            }
            todos.forEach { todo ->
                val expired = todo.mode == "deadline" && todo.deadlineAt <= now
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(AccentDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(todo.name.take(1), color = Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            todo.name, color = OnBg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(todoDetail(todo), color = SubtleText, fontSize = 11.sp)
                    }
                    if (expired) {
                        Text("已过期", color = SubtleText, fontSize = 11.sp)
                    } else {
                        FilledTonalButton(
                            onClick = { onStart(todo) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Accent, contentColor = Color.White
                            )
                        ) { Text("开始", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    }
                    IconButton(onClick = { onDelete(todo) }) {
                        Icon(
                            Icons.Default.Delete, contentDescription = "删除待办",
                            tint = SubtleText, modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTodoSheet(onDismiss: () -> Unit, onAdd: (TodoItem) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("duration") }
    var minStr by remember { mutableStateOf("25") }
    var secStr by remember { mutableStateOf("0") }
    var deadline by remember { mutableLongStateOf(System.currentTimeMillis() + 3600_000L) }

    val totalSec = (minStr.toIntOrNull() ?: 0) * 60 + (secStr.toIntOrNull() ?: 0)
    val canAdd = name.isNotBlank() && if (mode == "duration") totalSec > 0 else deadline > System.currentTimeMillis()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = CardBg) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("新建待办", style = MaterialTheme.typography.titleLarge, color = OnBg)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("待办名称") },
                placeholder = { Text("例如：背单词 / 拉伸 / 跑步") }
            )
            Text("计时方式", color = OnBg, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == "duration", onClick = { mode = "duration" }, label = { Text("时长") }, colors = chipColors())
                FilterChip(selected = mode == "deadline", onClick = { mode = "deadline" }, label = { Text("截至时刻") }, colors = chipColors())
            }
            if (mode == "duration") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 25, 45, 60).forEach { m ->
                        FilterChip(
                            selected = (minStr.toIntOrNull() == m) && (secStr.toIntOrNull() ?: 0) == 0,
                            onClick = { minStr = m.toString(); secStr = "0" },
                            label = { Text("$m 分钟", fontSize = 12.sp) },
                            colors = chipColors()
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = minStr,
                        onValueChange = { s -> minStr = s.filter { it.isDigit() }.take(3) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("分") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = secStr,
                        onValueChange = { s -> secStr = s.filter { it.isDigit() }.take(2) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("秒") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Text(
                    if (totalSec > 0) "点开始后倒计时 ${formatDurationSec(totalSec)}" else "请填写大于 0 的时长",
                    color = SubtleText, fontSize = 12.sp
                )
            } else {
                Surface(
                    onClick = { pickTargetDateTime(context, deadline) { deadline = it } },
                    shape = RoundedCornerShape(14.dp),
                    color = FieldBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Text("截至时刻", color = MutedText, fontSize = 11.sp)
                        Text(
                            SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA).format(Date(deadline)),
                            color = OnBg, style = MaterialTheme.typography.titleMedium
                        )
                        Text("点击修改", color = Accent, fontSize = 11.sp)
                    }
                }
                Text(
                    "点开始后按“现在 → 截止时刻”的剩余时间倒计时；到点归零。过期后不能再开始。",
                    color = SubtleText, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
            Button(
                onClick = {
                    onAdd(
                        TodoItem(
                            id = TodoStore.newId(),
                            name = name.trim(),
                            mode = mode,
                            durationSec = totalSec.coerceAtLeast(1),
                            deadlineAt = deadline
                        )
                    )
                },
                enabled = canAdd,
                modifier = Modifier.fillMaxWidth()
            ) { Text("添加") }
        }
    }
}
