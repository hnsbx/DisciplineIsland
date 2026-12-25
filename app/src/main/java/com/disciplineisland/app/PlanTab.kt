package com.disciplineisland.app

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.Canvas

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

// ---------------------------------------------------------------------------
// Tab 2: 待办（待办清单 + 待办番茄钟）
// ---------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlanTab(state: IslandUiState) {
    val context = LocalContext.current
    val prefs = state.prefs

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }

    var input by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var finishedName by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var selectMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }
    var confirmDelete by remember { mutableStateOf(false) }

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

    val undone = state.plans.filter { !it.done }
    val done = state.plans.filter { it.done }
    val allIds = state.plans.map { it.id }

    fun startTodo(todo: TodoItem) {
        if (ClockCountdown.start(context, todo)) {
            finishedName = null
            reload++
            showPicker = false
        } else {
            val msg = if (todo.mode == "deadline" && todo.deadlineAt <= System.currentTimeMillis()) {
                "这个待办的截止时刻已经过了"
            } else "已有一个倒计时在跑，先结束它再开始新的"
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun exitSelect() {
        selectMode = false
        selected.clear()
    }

    fun toggleSelect(id: String) {
        if (id in selected) selected.remove(id) else selected.add(id)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text("待办", style = MaterialTheme.typography.headlineLarge, color = OnBg)
            Text("把想做的事写下来，一件件划掉", color = MutedText, style = MaterialTheme.typography.bodySmall)
        }

        // 添加一条待办
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("添加一条待办…", color = SubtleText, fontSize = 14.sp) },
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (input.isNotBlank()) {
                        state.addPlan(input)
                        input = ""
                    }
                })
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    if (input.isNotBlank()) {
                        state.addPlan(input)
                        input = ""
                    }
                },
                modifier = Modifier.size(width = 54.dp, height = 54.dp),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "添加待办", tint = Color.White)
            }
        }

        // 待办番茄钟（顶部，未运行时一行；运行时深色大卡）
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

        if (active != null) {
            TomatoActiveCard(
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
            // 未运行：收成一行，点「开始」才新建 / 选择番茄钟
            Card(
                colors = CardDefaults.cardColors(containerColor = CardBg),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(AccentDark),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.HourglassBottom, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("待办番茄钟", color = OnBg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("未开始 · 同一时刻只跑一个", color = SubtleText, fontSize = 10.5.sp)
                    }
                    Button(
                        onClick = { if (todos.isEmpty()) showAdd = true else showPicker = true },
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)
                    ) {
                        Text("开始", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // 多选模式提示栏
        if (selectMode) {
            Surface(color = AccentDark, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("已选 ${selected.size} 条", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    SelectPill("全选") {
                        selected.clear()
                        selected.addAll(allIds)
                    }
                    Spacer(Modifier.width(6.dp))
                    SelectPill("取消") { exitSelect() }
                }
            }
        }

        // 未完成
        SectionHeader(
            title = "未完成",
            count = undone.size,
            active = undone.isNotEmpty(),
            hint = if (selectMode) "" else "长按可多选删除"
        )
        if (undone.isEmpty()) {
            EmptyPlanCard("还没有待办，写一条吧")
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(18.dp)) {
                Column {
                    undone.forEachIndexed { i, p ->
                        if (i > 0) Box(Modifier.fillMaxWidth().height(0.5.dp).background(OutlineSoft))
                        PlanRow(
                            text = p.text,
                            done = false,
                            selectMode = selectMode,
                            picked = p.id in selected,
                            onClick = { if (selectMode) toggleSelect(p.id) else state.togglePlan(p.id) },
                            onLongClick = {
                                if (!selectMode) {
                                    selectMode = true
                                    selected.clear()
                                    selected.add(p.id)
                                } else toggleSelect(p.id)
                            }
                        )
                    }
                }
            }
        }

        // 已完成
        SectionHeader(
            title = "已完成",
            count = done.size,
            active = false,
            hint = if (selectMode) "" else if (done.isEmpty()) "" else "点方框可恢复"
        )
        if (done.isEmpty()) {
            EmptyPlanCard("划掉的待办会出现在这里")
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(18.dp)) {
                Column {
                    done.forEachIndexed { i, p ->
                        if (i > 0) Box(Modifier.fillMaxWidth().height(0.5.dp).background(OutlineSoft))
                        PlanRow(
                            text = p.text,
                            done = true,
                            selectMode = selectMode,
                            picked = p.id in selected,
                            onClick = { if (selectMode) toggleSelect(p.id) else state.togglePlan(p.id) },
                            onLongClick = {
                                if (!selectMode) {
                                    selectMode = true
                                    selected.clear()
                                    selected.add(p.id)
                                } else toggleSelect(p.id)
                            }
                        )
                    }
                }
            }
        }

        if (selectMode) {
            Surface(
                color = CardBg,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF0C2C2)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "已选 ${selected.size} 条",
                        color = Color(0xFF9B2F2F), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { confirmDelete = true },
                        enabled = selected.isNotEmpty(),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFD64545), contentColor = Color.White
                        )
                    ) {
                        Text("删除（${selected.size}）", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Text(
                "点右侧方框划掉 · 长按一条进入多选删除",
                color = SubtleText, fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }

    if (showAdd) {
        AddTomatoSheet(
            onDismiss = { showAdd = false },
            onAdd = { todo ->
                TodoStore.save(prefs, TodoStore.load(prefs) + todo)
                showAdd = false
                reload++
                // 添加完直接开始这个番茄钟
                startTodo(todo)
            }
        )
    }

    if (showPicker) {
        TomatoPickerSheet(
            todos = todos,
            onDismiss = { showPicker = false },
            onStart = { startTodo(it) },
            onNew = {
                showPicker = false
                showAdd = true
            },
            onDelete = { todo ->
                TodoStore.save(prefs, todos.filter { it.id != todo.id })
                reload++
            }
        )
    }

    if (confirmDelete) {
        val names = state.plans.filter { it.id in selected }.map { it.text }
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = CardBg,
            title = { Text("删除选中的 ${names.size} 条待办？", color = OnBg) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        names.joinToString("、") { "「$it」" },
                        color = OnBg, fontSize = 13.sp, lineHeight = 19.sp
                    )
                    Text("删除后无法恢复。", color = MutedText, fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        state.deletePlans(selected.toSet())
                        confirmDelete = false
                        exitSelect()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD64545), contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("删除 ${names.size} 条") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消", color = MutedText) }
            }
        )
    }
}

@Composable
private fun SelectPill(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = Accent,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.62f))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

@Composable
private fun SectionHeader(title: String, count: Int, active: Boolean, hint: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = OnBg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(7.dp))
        Text(
            "$count",
            color = if (active) Accent else MutedText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (active) AccentDark else FieldBg)
                .padding(horizontal = 8.dp, vertical = 1.dp)
        )
        Spacer(Modifier.weight(1f))
        if (hint.isNotEmpty()) {
            Text(hint, color = SubtleText, fontSize = 10.5.sp)
        }
    }
}

@Composable
private fun EmptyPlanCard(text: String) {
    Surface(color = CardBg, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            text,
            color = SubtleText, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlanRow(
    text: String,
    done: Boolean,
    selectMode: Boolean,
    picked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selectMode && picked) AccentDark.copy(alpha = 0.55f) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectMode) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (picked) Accent else Color.Transparent)
                    .border(1.8.dp, if (picked) Accent else Color(0xFFB9C6C1), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (picked) {
                    Icon(
                        Icons.Default.Check, contentDescription = "已选中",
                        tint = Color.White, modifier = Modifier.size(13.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text,
            color = if (done) SubtleText else OnBg,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            textDecoration = if (done) TextDecoration.LineThrough else null,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!selectMode) {
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (done) Accent else Color.Transparent)
                    .border(1.8.dp, if (done) Accent else Color(0xFFB9C6C1), RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (done) {
                    Icon(
                        Icons.Default.Check, contentDescription = "已完成",
                        tint = Color.White, modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

/** Running (or paused) tomato timer: dark card with a progress ring, remaining time and pause / stop. */
@Composable
private fun TomatoActiveCard(
    a: ClockCountdown.Active,
    remaining: Long,
    onPauseResume: () -> Unit,
    onStop: () -> Unit
) {
    val total = a.totalMs.coerceAtLeast(1L)
    val frac = (remaining.toFloat() / total).coerceIn(0f, 1f)
    val ink = Color(0xFFEAF3EF)
    val mint = Color(0xFF9BE3C9)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1D2A26), Color(0xFF243A33))))
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSize()) {
                    val sw = 6.dp.toPx()
                    val inset = sw / 2f
                    val arcSize = Size(size.width - sw, size.height - sw)
                    val tl = Offset(inset, inset)
                    drawArc(
                        color = Color.White.copy(alpha = 0.16f), startAngle = -90f, sweepAngle = 360f,
                        useCenter = false, topLeft = tl, size = arcSize,
                        style = Stroke(sw, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color(0xFF6FD3B0), startAngle = -90f, sweepAngle = 360f * frac,
                        useCenter = false, topLeft = tl, size = arcSize,
                        style = Stroke(sw, cap = StrokeCap.Round)
                    )
                }
                Text(
                    "${(frac * 100).toInt()}%",
                    color = mint, fontSize = 11.sp, fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (a.running) "待办番茄钟 · 倒计时中" else "待办番茄钟 · 已暂停",
                    color = mint, fontSize = 9.5.sp, letterSpacing = 1.sp, maxLines = 1
                )
                Text(
                    formatRemaining(remaining),
                    color = ink, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    "${a.name} · 共 ${formatRemaining(total)}",
                    color = ink.copy(alpha = 0.62f), fontSize = 10.5.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (a.running) "暂停" else "继续",
                    color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable { onPauseResume() }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
                Text(
                    "结束",
                    color = ink.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .clickable { onStop() }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TomatoPickerSheet(
    todos: List<TodoItem>,
    onDismiss: () -> Unit,
    onStart: (TodoItem) -> Unit,
    onNew: () -> Unit,
    onDelete: (TodoItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val now = System.currentTimeMillis()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = CardBg) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("开始一个番茄钟", style = MaterialTheme.typography.titleLarge, color = OnBg)
            Text("同一时刻只跑一个倒计时；选一个已保存的，或新建一个。", color = MutedText, fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            todos.forEach { todo ->
                val expired = todo.mode == "deadline" && todo.deadlineAt <= now
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            todo.name, color = OnBg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (expired) "${todoDetail(todo)} · 已过期" else todoDetail(todo),
                            color = SubtleText, fontSize = 11.sp
                        )
                    }
                    if (expired) {
                        Text("已过期", color = SubtleText, fontSize = 11.sp)
                    } else {
                        Button(
                            onClick = { onStart(todo) },
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 5.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)
                        ) { Text("开始", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    }
                    IconButton(onClick = { onDelete(todo) }) {
                        Icon(Icons.Default.Delete, contentDescription = "删除这个计时", tint = SubtleText, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            OutlinedButton(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text("＋ 新建番茄钟") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTomatoSheet(onDismiss: () -> Unit, onAdd: (TodoItem) -> Unit) {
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
            Text("新建番茄钟", style = MaterialTheme.typography.titleLarge, color = OnBg)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("名称") },
                placeholder = { Text("例如：背单词 / 冥想 / 跑步") }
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
                    if (totalSec > 0) "开始后倒计时 ${formatDurationSec(totalSec)}" else "请填写大于 0 的时长",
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
                    "开始后按“现在 → 截止时刻”的剩余时间倒计时；到点归零。过期后不能再开始。",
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
            ) { Text("开始计时") }
        }
    }
}
