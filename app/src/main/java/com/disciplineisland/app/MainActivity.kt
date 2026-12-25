package com.disciplineisland.app

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.disciplineisland.app.overlay.OverlayService
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// Colours are derived from the user-chosen app background (see AppPalette.kt).
internal val PageBg: Color get() = IslandPalette.colors.pageBg
internal val CardBg: Color get() = IslandPalette.colors.cardBg
internal val FieldBg: Color get() = IslandPalette.colors.fieldBg
internal val Accent: Color get() = IslandPalette.colors.accent
internal val AccentDark: Color get() = IslandPalette.colors.accentContainer
internal val MutedText: Color get() = IslandPalette.colors.muted
internal val SubtleText: Color get() = IslandPalette.colors.subtle
internal val OnBg: Color get() = IslandPalette.colors.onBg
internal val OutlineHard: Color get() = IslandPalette.colors.outline
internal val OutlineSoft: Color get() = IslandPalette.colors.outlineSoft
internal val StageBg: Color get() = IslandPalette.colors.stageBg
internal val StageTile: Color get() = IslandPalette.colors.stageTile
internal val StageHint: Color get() = IslandPalette.colors.stageHint
internal val FutureCell: Color get() = IslandPalette.colors.futureCell
internal val UncheckedTrack: Color get() = IslandPalette.colors.uncheckedTrack
internal val Red = Color(0xFFD64545)
internal val RedSoft = Color(0xFFFBE6E6)

private val AppBgPresets = listOf(
    0xFFF2F5F2.toInt(), 0xFFFAF6EC.toInt(), 0xFFEEF3FA.toInt(), 0xFFFBEEF0.toInt(),
    0xFFEDF7EF.toInt(), 0xFFF3EFFA.toInt(), 0xFF12161A.toInt(), 0xFF141C28.toInt(),
    0xFF1D1830.toInt(), 0xFF1E2A25.toInt()
)

private val BackgroundPalette = listOf(
    0xFF101214.toInt(), 0xFF1A1E21.toInt(), 0xFF20272B.toInt(), 0xFF292238.toInt(),
    0xFF172A25.toInt(), 0xFF2F2A1E.toInt(), 0xFF0F3D3E.toInt(), 0xFF1E2A3A.toInt(),
    0xFF4A2C2A.toInt(), 0xFF3B4A6B.toInt(), 0xFF2E4A2E.toInt(), 0xFF5C4033.toInt(),
    0xFF2D6A4F.toInt(), 0xFFE07A5F.toInt(), 0xFF5B2A5E.toInt(), 0xFF222222.toInt(),
    0xFFF5F0E6.toInt(), 0xFFFFFFFF.toInt(), 0xFFE8EEF2.toInt(), 0xFFD8F5E3.toInt(),
    0xFFFFF3B0.toInt(), 0xFFFDE2E4.toInt(), 0xFFE0E7FF.toInt(), 0xFFA7F3D0.toInt()
)

private val TextPalette = listOf(
    0xFFFFFFFF.toInt(), 0xFFE5E7EB.toInt(), 0xFFA7F3D0.toInt(), 0xFF7FE7C4.toInt(),
    0xFFFFD180.toInt(), 0xFFFFB4A2.toInt(), 0xFFB3C7FF.toInt(), 0xFFF4A6D7.toInt(),
    0xFF9AE6B4.toInt(), 0xFFFF8A80.toInt(), 0xFFFFF3B0.toInt(), 0xFF1B1F22.toInt(),
    0xFF3A3A3A.toInt(), 0xFF7A2E4A.toInt(), 0xFF2D6A4F.toInt(), 0xFF1E3A8A.toInt()
)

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
                IslandApp(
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
    val c = IslandPalette.colors
    val scheme = if (c.isLight) {
        lightColorScheme(
            primary = c.accent,
            onPrimary = Color.White,
            primaryContainer = c.accentContainer,
            onPrimaryContainer = c.onBg,
            background = c.pageBg,
            onBackground = c.onBg,
            surface = c.cardBg,
            onSurface = c.onBg,
            surfaceVariant = c.fieldBg,
            onSurfaceVariant = c.muted,
            outline = c.outline
        )
    } else {
        darkColorScheme(
            primary = c.accent,
            onPrimary = c.pageBg,
            primaryContainer = c.accentContainer,
            onPrimaryContainer = c.onBg,
            background = c.pageBg,
            onBackground = c.onBg,
            surface = c.cardBg,
            onSurface = c.onBg,
            surfaceVariant = c.fieldBg,
            onSurfaceVariant = c.muted,
            outline = c.outline
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
private fun IslandApp(prefs: android.content.SharedPreferences, onToggleOverlay: (Boolean) -> Unit) {
    val state = remember { IslandUiState(prefs) }
    var tab by remember { mutableIntStateOf(0) }

    val palette = remember(state.appBg) { islandColorsFor(state.appBg) }
    if (IslandPalette.colors != palette) IslandPalette.colors = palette

    // Keep the system bars in step with the chosen app background.
    val view = LocalView.current
    val context = LocalContext.current
    LaunchedEffect(state.appBg) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        window.statusBarColor = state.appBg
        window.navigationBarColor = state.appBg
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = palette.isLight
            isAppearanceLightNavigationBars = palette.isLight
        }
    }

    Scaffold(
        containerColor = PageBg,
        bottomBar = {
            // 五个页签：选中的放大 1.16×，其余等比缩小到 0.86×（约 200ms 缓动）
            Surface(color = CardBg, tonalElevation = 0.dp) {
                Row(
                    Modifier.fillMaxWidth().height(70.dp).padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavTab("岛", Icons.Default.Layers, tab == 0, Modifier.weight(1f)) { tab = 0 }
                    NavTab("打卡", Icons.Default.CheckCircle, tab == 1, Modifier.weight(1f)) { tab = 1 }
                    NavTab("待办", Icons.Default.Checklist, tab == 2, Modifier.weight(1f)) { tab = 2 }
                    NavTab("时钟", Icons.Default.AccessTime, tab == 3, Modifier.weight(1f)) { tab = 3 }
                    NavTab("外观", Icons.Default.Palette, tab == 4, Modifier.weight(1f)) { tab = 4 }
                }
            }
        }
    ) { inner ->
        Box(Modifier.padding(inner).fillMaxSize()) {
            when (tab) {
                0 -> IslandTab(state, onToggleOverlay, onGoAppearance = { tab = 4 })
                1 -> CheckinTab(state)
                2 -> PlanTab(state)
                3 -> ClockTab(state)
                else -> AppearanceTab(state)
            }
        }
    }
}

@Composable
private fun NavTab(label: String, icon: ImageVector, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.16f else 0.86f,
        animationSpec = tween(durationMillis = 200),
        label = "navScale"
    )
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(18.dp))
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        ) {
            Box(
                Modifier
                    .size(width = 42.dp, height = 26.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) AccentDark else Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = label,
                    tint = if (selected) Accent else SubtleText,
                    modifier = Modifier.size(21.dp)
                )
            }
            Text(
                label,
                color = if (selected) Accent else SubtleText,
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun navColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = Accent,
    selectedTextColor = Accent,
    indicatorColor = AccentDark,
    unselectedIconColor = SubtleText,
    unselectedTextColor = SubtleText
)

@Composable
internal fun switchColors() = SwitchDefaults.colors(
    checkedThumbColor = PageBg,
    checkedTrackColor = Accent,
    uncheckedThumbColor = SubtleText,
    uncheckedTrackColor = UncheckedTrack,
    uncheckedBorderColor = OutlineHard
)

@Composable
internal fun chipColors() = FilterChipDefaults.filterChipColors(
    containerColor = FieldBg,
    labelColor = MutedText,
    selectedContainerColor = AccentDark,
    selectedLabelColor = Accent,
    selectedLeadingIconColor = Accent
)

// ---------------------------------------------------------------------------
// Tab 1: 岛（stage + module switches）
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IslandTab(state: IslandUiState, onToggleOverlay: (Boolean) -> Unit, onGoAppearance: () -> Unit) {
    val context = LocalContext.current
    val running = OverlayState.running
    val canDraw = remember(running) { Settings.canDrawOverlays(context) }
    var editDialog by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("岛", style = MaterialTheme.typography.headlineLarge, color = OnBg)
                Text(
                    if (running) "正在所有应用上方显示" else "悬浮窗已关闭",
                    color = MutedText, style = MaterialTheme.typography.bodySmall
                )
            }
            if (running) {
                Surface(color = AccentDark, shape = RoundedCornerShape(999.dp)) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Accent))
                        Text("运行中", color = Accent, fontSize = 12.sp)
                    }
                }
            }
        }

        // Stage: drag the island to set its real position, tap it to edit text.
        IslandStage(
            state = state,
            running = running,
            onEditText = { editDialog = true }
        )

        DailyQuoteCard(state)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("显示内容", color = OnBg, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Text("点一下开关", color = SubtleText, style = MaterialTheme.typography.bodySmall)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModuleChip("时钟", state.showClock) { state.updateShowClock(it) }
            ModuleChip("文字", state.showText) { state.updateShowText(it) }
            ModuleChip("倒计时", state.showCountdown) { state.updateShowCountdown(it) }
            ModuleChip("打卡进度", state.showCheckin) { state.updateShowCheckin(it) }
        }
        if (state.showCountdown) {
            OutlinedButton(
                onClick = {
                    pickTargetDateTime(context, state.countdownTarget) { picked -> state.updateCountdownTarget(picked) }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (state.countdownTarget > 0L) "倒计时目标：${DisplayFormat.targetDateText(state.countdownTarget)}"
                    else "设置倒计时目标时间"
                )
            }
        }

        // 悬浮窗小按钮开关：半透明把手，长按锁定 / 解锁位置
        Surface(color = CardBg, shape = RoundedCornerShape(16.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("悬浮窗小按钮", color = OnBg, fontSize = 14.sp)
                    Text(
                        "右上角半透明小圆点；长按锁定位置，再长按解锁，折叠成圆点时也保留",
                        color = SubtleText, fontSize = 11.sp, lineHeight = 15.sp
                    )
                }
                Switch(
                    checked = state.showHandle,
                    onCheckedChange = { state.updateShowHandle(it) },
                    colors = switchColors()
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.isPaused()) {
                Button(onClick = { state.resume() }, modifier = Modifier.weight(1f)) { Text("恢复显示") }
            } else {
                OutlinedButton(onClick = { state.pauseFor(60 * 60 * 1000L) }, modifier = Modifier.weight(1f)) {
                    Text("暂停 1 小时")
                }
            }
            OutlinedButton(onClick = onGoAppearance, modifier = Modifier.weight(1f)) { Text("换皮肤") }
        }

        // Master switch
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Layers, null, tint = Accent)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (running) "悬浮窗运行中" else "打开悬浮窗",
                        style = MaterialTheme.typography.titleLarge, color = OnBg
                    )
                    Text(
                        when {
                            !canDraw && !running -> "开启时会跳到系统设置，授予“显示在其他应用上层”后返回即可。"
                            running -> "拖动改位置，右下角拖动改大小，双击折叠；长按右上角小按钮锁定位置。"
                            else -> "打开后，上面勾选的内容会一直显示在其他应用上方。"
                        },
                        color = MutedText, style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(checked = running, onCheckedChange = onToggleOverlay, colors = switchColors())
            }
        }

        Text("自律岛 · 版本 0.7.0", color = SubtleText, style = MaterialTheme.typography.labelSmall)
    }

    if (editDialog) {
        var draft by remember { mutableStateOf(state.customText) }
        AlertDialog(
            onDismissRequest = { editDialog = false },
            containerColor = CardBg,
            title = { Text("悬浮窗文字", color = OnBg) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    placeholder = { Text("例如：此刻的专注，是未来的底气") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    state.updateCustomText(draft)
                    if (draft.isNotBlank()) state.updateShowText(true)
                    editDialog = false
                }) { Text("保存", color = Accent) }
            },
            dismissButton = { TextButton(onClick = { editDialog = false }) { Text("取消", color = MutedText) } }
        )
    }
    if (showAddSheet) {
        AddTaskSheet(
            onDismiss = { showAddSheet = false },
            onAdd = { name, weekly, target ->
                state.addTask(name, weekly, target)
                showAddSheet = false
            }
        )
    }
}

@Composable
private fun ModuleChip(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    FilterChip(
        selected = checked,
        onClick = { onChange(!checked) },
        label = { Text(label) },
        colors = chipColors(),
        leadingIcon = if (checked) {
            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp), tint = Accent) }
        } else null
    )
}

@Composable
private fun DailyQuoteCard(state: IslandUiState) {
    val quote = Quotes.all[state.quoteIndex.coerceIn(0, Quotes.all.lastIndex)]
    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.FormatQuote, contentDescription = null,
                    tint = Accent, modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("每日一句", color = MutedText, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text(
                    "换一句",
                    color = Accent,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { state.nextQuote() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                quote,
                color = OnBg,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                fontFamily = FontFamily.Serif
            )
        }
    }
}

@Composable
private fun IslandStage(state: IslandUiState, running: Boolean, onEditText: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    var stageW by remember { mutableIntStateOf(0) }
    var stageH by remember { mutableIntStateOf(0) }
    var islandH by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }

    val density = LocalDensity.current
    val form = state.form
    val photo = remember(state.photoPath) { PhotoStore.load(state.photoPath, 640) }
    val fx = if (dragging) dragX else state.fracX
    val fy = if (dragging) dragY else state.fracY
    val islandWPx = stageW * 0.62f
    val maxOffX = (stageW - islandWPx).coerceAtLeast(1f)
    val maxOffY = (stageH.toFloat() - (if (islandH > 0) islandH.toFloat() else stageH * 0.45f)).coerceAtLeast(1f)
    val shape = when (form) {
        IslandPrefs.FORM_CAPSULE -> RoundedCornerShape(50)
        IslandPrefs.FORM_DOT -> CircleShape
        else -> RoundedCornerShape(state.radius.dp)
    }

    Box(
        Modifier.fillMaxWidth().height(250.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(StageBg)
            .onSizeChanged { stageW = it.width; stageH = it.height }
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(4) { Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(StageTile)) }
        }
        Box(Modifier.padding(16.dp).align(Alignment.TopEnd)) {
            Text("其他应用", color = StageHint, fontSize = 12.sp)
        }

        Box(
            Modifier
                .offset {
                    IntOffset(
                        (fx * maxOffX).roundToInt().coerceAtLeast(0),
                        (fy * maxOffY).roundToInt().coerceAtLeast(0)
                    )
                }
                .then(
                    if (form == IslandPrefs.FORM_DOT) Modifier.size(60.dp)
                    else if (stageW > 0) Modifier.width(with(density) { islandWPx.toDp() })
                    else Modifier.width(200.dp)
                )
                .clip(shape)
                .border(0.5.dp, OutlineSoft, shape)
                .clickable { onEditText() }
                .pointerInput(stageW, stageH, islandH, form) {
                    detectDragGestures(
                        onDragStart = { dragging = true; dragX = state.fracX; dragY = state.fracY },
                        onDragEnd = {
                            state.setFrac(dragX, dragY)
                            dragging = false
                        },
                        onDragCancel = { dragging = false }
                    ) { change, dragAmount ->
                        change.consume()
                        dragX = (dragX + dragAmount.x / maxOffX).coerceIn(0f, 1f)
                        dragY = (dragY + dragAmount.y / maxOffY).coerceIn(0f, 1f)
                    }
                }
                .onSizeChanged { islandH = it.height }
        ) {
            AndroidView(
                factory = { ctx -> View(ctx) },
                update = { v -> v.background = previewBgDrawable(v.context, state, form, photo) },
                modifier = Modifier.matchParentSize()
            )
            when (form) {
                IslandPrefs.FORM_DOT -> Box(
                    Modifier.fillMaxSize().padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    IslandText(DisplayFormat.dotText(state.prefs, now), state, state.textSize.coerceAtMost(15f))
                }
                IslandPrefs.FORM_CAPSULE -> Box(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    IslandText(
                        DisplayFormat.capsuleText(state.prefs, now), state,
                        (state.textSize * 0.8f).coerceAtMost(22f), maxLines = 1
                    )
                }
                else -> Column(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (form == IslandPrefs.FORM_STICKER) {
                        StickerArt(state, photo, Modifier.size(width = 64.dp, height = 46.dp))
                        Spacer(Modifier.height(3.dp))
                    }
                    previewLines(state, now).forEach { line ->
                        IslandText(
                            line, state,
                            if (form == IslandPrefs.FORM_STICKER) state.textSize.coerceAtMost(28f) * 0.92f else state.textSize
                        )
                    }
                }
            }
        }

        Text(
            when (form) {
                IslandPrefs.FORM_DOT -> "圆点形态 · 拖动改位置"
                IslandPrefs.FORM_CAPSULE -> "胶囊形态 · 拖动改位置"
                IslandPrefs.FORM_STICKER -> "贴纸形态 · 拖动改位置"
                else -> "卡片形态 · 点岛内文字编辑 · 拖动改位置"
            },
            color = StageHint, fontSize = 12.sp,
            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)
        )
    }
}

@Composable
private fun IslandText(
    text: String,
    state: IslandUiState,
    size: Float,
    maxLines: Int = Int.MAX_VALUE,
    modifier: Modifier = Modifier
) {
    Text(
        text,
        modifier = modifier,
        color = Color(state.textColor),
        fontSize = size.sp,
        fontFamily = IslandFonts.composeFamily(state.font),
        fontWeight = fontWeightFor(state.font),
        textAlign = TextAlign.Center,
        maxLines = maxLines
    )
}

private fun withAlphaInt(color: Int, alpha: Float): Int =
    android.graphics.Color.argb(
        (alpha.coerceIn(0f, 1f) * 255f).toInt(),
        android.graphics.Color.red(color),
        android.graphics.Color.green(color),
        android.graphics.Color.blue(color)
    )

private fun previewBgDrawable(
    context: Context,
    state: IslandUiState,
    form: String,
    photo: android.graphics.Bitmap?
): android.graphics.drawable.Drawable {
    val density = context.resources.displayMetrics.density
    if (form == IslandPrefs.FORM_DOT) {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(withAlphaInt(state.backgroundColor, state.opacity))
        }
    }
    val stage = Growth.stageForDays(state.streakDays)
    val mode = if (form == IslandPrefs.FORM_STICKER) IslandPrefs.PICTURE_NONE else state.picture
    val corner = if (form == IslandPrefs.FORM_CAPSULE) 500f * density else state.radius * density
    return IslandBackgroundDrawable(
        bgColor = state.backgroundColor,
        bgAlpha = state.opacity,
        cornerPx = corner,
        mode = mode,
        pattern = state.pattern,
        stage = stage,
        photo = photo,
        scrim = state.scrim,
        ink = state.textColor,
        density = density
    )
}

@Composable
private fun StickerArt(state: IslandUiState, photo: android.graphics.Bitmap?, modifier: Modifier = Modifier) {
    val stage = Growth.stageForDays(state.streakDays)
    val mode = if (state.picture == IslandPrefs.PICTURE_NONE) IslandPrefs.PICTURE_GROWTH else state.picture
    AndroidView(
        factory = { ctx -> View(ctx) },
        update = { v ->
            v.background = IslandArtDrawable(
                bgColor = state.backgroundColor,
                bgAlpha = state.opacity,
                mode = mode,
                pattern = state.pattern,
                stage = stage,
                photo = photo,
                ink = state.textColor,
                density = v.resources.displayMetrics.density
            )
        },
        modifier = modifier
    )
}

private fun previewLines(state: IslandUiState, now: Long): List<String> {
    val lines = buildList {
        if (state.showClock) add(SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(now)))
        if (state.showText && state.customText.isNotBlank()) add(state.customText.trim())
        if (state.showCountdown) add(DisplayFormat.countdownText(state.countdownTarget, now))
        if (state.showCheckin) {
            val done = state.tasks.count { TaskStore.isTaskDone(it) }
            add("今日打卡 $done/${state.tasks.size}")
        }
        if (isEmpty()) add("点击输入文字")
    }
    return lines
}

private fun fontWeightFor(fontId: String): FontWeight = when (fontId) {
    "medium" -> FontWeight.Medium
    "light" -> FontWeight.Light
    "thin" -> FontWeight.Thin
    "black" -> FontWeight.Black
    else -> FontWeight.Normal
}

// ---------------------------------------------------------------------------
// Tab 2: 打卡
// ---------------------------------------------------------------------------

@Composable
private fun CheckinTab(state: IslandUiState) {
    var showAddSheet by remember { mutableStateOf(false) }
    var retroIndex by remember { mutableIntStateOf(-1) }
    var redIndex by remember { mutableIntStateOf(-1) }
    val tasks = state.tasks
    val done = tasks.count { TaskStore.isTaskDone(it) }
    val best = TaskStore.maxStreak(tasks)

    val nowCal = remember { Calendar.getInstance() }
    val curYear = nowCal.get(Calendar.YEAR)
    val curMonth = nowCal.get(Calendar.MONTH)
    var selYear by remember { mutableIntStateOf(curYear) }
    var selMonth by remember { mutableIntStateOf(curMonth) }
    val isCurrentMonth = selYear == curYear && selMonth == curMonth
    val canNext = selYear < curYear || (selYear == curYear && selMonth < curMonth)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text("打卡", style = MaterialTheme.typography.headlineLarge, color = OnBg)
            Text(
                "今日 $done/${tasks.size} 已完成 · 最长连续 $best 天",
                color = MutedText, style = MaterialTheme.typography.bodySmall
            )
        }

        // 今日进度
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$done", color = Accent, fontSize = 32.sp, fontWeight = FontWeight.Medium)
                    Text(" / ${tasks.size} 项已完成", color = MutedText, modifier = Modifier.padding(bottom = 5.dp, start = 4.dp))
                }
                LinearProgressIndicator(
                    progress = { if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = Accent,
                    trackColor = FieldBg,
                    drawStopIndicator = {}
                )
            }
        }

        // 统计与热力图：切换月份会同时改变统计卡、每个任务的热力图和底部全部任务汇总
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("统计与热力图", style = MaterialTheme.typography.titleMedium, color = OnBg)
            Spacer(Modifier.weight(1f))
            if (!isCurrentMonth) {
                Text(
                    "回到本月",
                    color = Accent,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(AccentDark)
                        .clickable { selYear = curYear; selMonth = curMonth }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
        MonthSwitcher(
            year = selYear,
            month0 = selMonth,
            canGoNext = canNext,
            onPrev = {
                if (selMonth == 0) { selYear -= 1; selMonth = 11 } else selMonth -= 1
            },
            onNext = {
                if (canNext) {
                    if (selMonth == 11) { selYear += 1; selMonth = 0 } else selMonth += 1
                }
            }
        )
        CheckinStatsCard(tasks, selYear, selMonth, isCurrentMonth)

        // 任务列表：每个任务自带所选月份的热力图 + 补签入口
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    Modifier.padding(start = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Checklist, null, tint = Accent)
                    Text("任务", style = MaterialTheme.typography.titleLarge, color = OnBg)
                }
                if (tasks.isEmpty()) {
                    Text(
                        "还没有任务。加一个每天想坚持的小事，比如“早起”或“背单词 30 分钟”。",
                        color = MutedText, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp)
                    )
                }
                tasks.forEachIndexed { index, task ->
                    if (index > 0) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(OutlineSoft))
                    }
                    TaskBlock(
                        task = task,
                        year = selYear,
                        month0 = selMonth,
                        onToggle = { state.toggleTask(index) },
                        onRetro = { retroIndex = index },
                        onRedMode = { redIndex = index },
                        onRedDate = { day -> state.toggleTaskRedDate(index, day) },
                        onDelete = { state.removeTask(index) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { showAddSheet = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("添加任务")
                }
            }
        }

        // 全部任务合并热力图（跟随所选月份，自身也带月份切换）
        OverallHeatmapCard(
            tasks = tasks,
            year = selYear,
            month0 = selMonth,
            canGoNext = canNext,
            isCurrentMonth = isCurrentMonth,
            onPrev = { if (selMonth == 0) { selYear -= 1; selMonth = 11 } else selMonth -= 1 },
            onNext = {
                if (canNext) {
                    if (selMonth == 11) { selYear += 1; selMonth = 0 } else selMonth += 1
                }
            },
            onCurrent = { selYear = curYear; selMonth = curMonth }
        )
    }

    if (showAddSheet) {
        AddTaskSheet(
            onDismiss = { showAddSheet = false },
            onAdd = { name, weekly, target ->
                state.addTask(name, weekly, target)
                showAddSheet = false
            }
        )
    }
    if (retroIndex in tasks.indices) {
        RetroCheckinDialog(
            task = tasks[retroIndex],
            onToggleDate = { day -> state.toggleTaskDate(retroIndex, day) },
            onDismiss = { retroIndex = -1 }
        )
    }
    if (redIndex in tasks.indices) {
        RedModeDialog(
            task = tasks[redIndex],
            onSelect = { mode ->
                state.setTaskRedMode(redIndex, mode)
                redIndex = -1
            },
            onDismiss = { redIndex = -1 }
        )
    }
}

/** Picks how missed check-ins are marked red for ONE task: off / manual / after natural day ends. */
@Composable
private fun RedModeDialog(task: TaskItem, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text("漏卡标红 · ${task.name}", color = OnBg) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "选择打卡失败后的标红方式。只影响这一个任务的热力图，不影响“全部任务热力图”。",
                    color = MutedText, style = MaterialTheme.typography.bodySmall
                )
                RedOptionRow(
                    "关闭标红", "不标红，漏卡日期保持浅灰",
                    task.redMode == TaskStore.RED_OFF
                ) { onSelect(TaskStore.RED_OFF) }
                RedOptionRow(
                    "自己标红", "手动点击热力图里已过去、未打卡的日期来标红或取消",
                    task.redMode == TaskStore.RED_MANUAL
                ) { onSelect(TaskStore.RED_MANUAL) }
                RedOptionRow(
                    "自然日结束自动标红", "自然日结束仍未打卡就自动标红；每周任务在自然周结束未达目标时标红",
                    task.redMode == TaskStore.RED_AUTO
                ) { onSelect(TaskStore.RED_AUTO) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消", color = MutedText) } }
    )
}

@Composable
private fun RedOptionRow(title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) RedSoft else FieldBg)
            .border(1.dp, if (selected) Red else Color.Transparent, shape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            title, color = if (selected) Red else OnBg,
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold
        )
        Text(desc, color = MutedText, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun CheckinStatsCard(tasks: List<TaskItem>, year: Int, month0: Int, isCurrentMonth: Boolean) {
    val weekCount = TaskStore.weekTotal(tasks)
    val monthCount = TaskStore.totalInMonth(tasks, year, month0)
    val monthDays = TaskStore.daysCheckedInMonth(tasks, year, month0)
    val prefix = if (isCurrentMonth) "本月" else "${month0 + 1}月"

    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCell("本周打卡", "$weekCount", "次", Modifier.weight(1f))
            StatCell("${prefix}打卡", "$monthCount", "次", Modifier.weight(1f))
            StatCell("${prefix}坚持", "$monthDays", "天", Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = Accent, fontSize = 24.sp, fontWeight = FontWeight.Medium)
            Text(unit, color = MutedText, fontSize = 11.sp, modifier = Modifier.padding(start = 2.dp, bottom = 4.dp))
        }
        Spacer(Modifier.height(2.dp))
        Text(label, color = SubtleText, fontSize = 12.sp)
    }
}

@Composable
private fun MonthSwitcher(year: Int, month0: Int, canGoNext: Boolean, onPrev: () -> Unit, onNext: () -> Unit) {
    Surface(color = CardBg, shape = RoundedCornerShape(999.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrev) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "上个月", tint = OnBg)
            }
            Text(
                "${year}年${month0 + 1}月",
                color = OnBg,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onNext, enabled = canGoNext) {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = "下个月",
                    tint = if (canGoNext) OnBg else SubtleText.copy(alpha = 0.35f)
                )
            }
        }
    }
}

@Composable
private fun TaskBlock(
    task: TaskItem,
    year: Int,
    month0: Int,
    onToggle: () -> Unit,
    onRetro: () -> Unit,
    onRedMode: () -> Unit,
    onRedDate: (String) -> Unit,
    onDelete: () -> Unit
) {
    val checkedToday = TaskStore.isCheckedToday(task)
    val done = TaskStore.isTaskDone(task)
    val subtitle = if (task.freq == "weekly") {
        "每周 ${task.weeklyTarget} 次 · 本周已打 ${TaskStore.weekCount(task)} 次"
    } else {
        val streak = TaskStore.streak(task)
        if (streak > 0) "连续 $streak 天" else "今日未打卡"
    }
    val monthDays = TaskStore.countInMonth(task, year, month0)

    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(task.name, color = OnBg, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, color = SubtleText, style = MaterialTheme.typography.bodySmall)
            }
            FilledTonalButton(
                onClick = onToggle,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (checkedToday || done) AccentDark else FieldBg,
                    contentColor = if (checkedToday || done) Accent else OnBg
                )
            ) {
                Text(if (checkedToday) "已打卡" else "打卡")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "删除任务", tint = SubtleText)
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${year}年${month0 + 1}月热力图 · 打卡 $monthDays 天",
                color = SubtleText,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val redOn = task.redMode != TaskStore.RED_OFF
            Text(
                when (task.redMode) {
                    TaskStore.RED_MANUAL -> "● 自己标红"
                    TaskStore.RED_AUTO -> "● 自动标红"
                    else -> "漏卡标红"
                },
                color = if (redOn) Color.White else MutedText,
                fontSize = 10.sp,
                fontWeight = if (redOn) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (redOn) Red else FieldBg)
                    .clickable { onRedMode() }
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                "补签",
                color = Accent,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(AccentDark)
                    .clickable { onRetro() }
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        TaskHeatmap(task, year, month0, onTapDate = onRedDate)
    }
}

/** Compact binary heatmap for a single task and a single month. Red = missed day (per-task red mode only). */
@Composable
private fun TaskHeatmap(task: TaskItem, year: Int, month0: Int, onTapDate: (String) -> Unit) {
    val todayKey = TaskStore.today()
    val (cells, _) = monthCells(year, month0)
    val redDays = TaskStore.redDays(task, year, month0, todayKey)
    val manual = task.redMode == TaskStore.RED_MANUAL
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth()) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { d ->
                Text(
                    d, color = SubtleText.copy(alpha = 0.8f), fontSize = 9.sp,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                week.forEach { day ->
                    val key = if (day == null) null else dateKeyOf(year, month0, day)
                    val checked = key != null && key in task.dates
                    val red = key != null && !checked && key in redDays
                    val cellColor = when {
                        key == null -> Color.Transparent
                        checked -> Accent
                        red -> Red
                        key > todayKey -> FutureCell
                        else -> FieldBg
                    }
                    val tappable = manual && key != null && !checked && key < todayKey
                    Box(
                        Modifier.weight(1f).height(11.dp).clip(RoundedCornerShape(3.dp))
                            .background(cellColor)
                            .then(
                                if (tappable) Modifier.clickable { onTapDate(key!!) } else Modifier
                            )
                    )
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (manual) {
            Text(
                "点已过去的未打卡日期可标红 / 取消标红（只影响这个任务）",
                color = SubtleText, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/** Merged heatmap: how many tasks were completed on each day of the selected month. */
@Composable
private fun OverallHeatmapCard(
    tasks: List<TaskItem>,
    year: Int,
    month0: Int,
    canGoNext: Boolean,
    isCurrentMonth: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onCurrent: () -> Unit
) {
    val todayKey = TaskStore.today()
    val (cells, _) = monthCells(year, month0)
    val total = TaskStore.totalInMonth(tasks, year, month0)
    val days = TaskStore.daysCheckedInMonth(tasks, year, month0)
    val maxCount = tasks.size.coerceAtLeast(1)

    Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("全部任务热力图", style = MaterialTheme.typography.titleMedium, color = OnBg)
                    Text(
                        "${year}年${month0 + 1}月汇总 · $total 次 · $days 天",
                        color = SubtleText, style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = onPrev) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "上个月", tint = OnBg)
                }
                IconButton(onClick = onNext, enabled = canGoNext) {
                    Icon(
                        Icons.Default.ChevronRight, contentDescription = "下个月",
                        tint = if (canGoNext) OnBg else SubtleText.copy(alpha = 0.35f)
                    )
                }
            }
            if (!isCurrentMonth) {
                Text(
                    "回到本月",
                    color = Accent,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(AccentDark)
                        .clickable { onCurrent() }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 1.dp)) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { d ->
                    Text(d, color = SubtleText, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                }
            }
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 1.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    week.forEach { day ->
                        if (day == null) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            val key = dateKeyOf(year, month0, day)
                            val count = tasks.count { key in it.dates }
                            val level = (count.toFloat() / maxCount).coerceIn(0f, 1f)
                            val cellColor = when {
                                key > todayKey -> FutureCell
                                count == 0 -> FieldBg
                                else -> Accent.copy(alpha = 0.25f + 0.75f * level)
                            }
                            Box(
                                Modifier.weight(1f).aspectRatio(1.2f).clip(RoundedCornerShape(4.dp)).background(cellColor)
                            )
                        }
                    }
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Text(
                "颜色越深，当天完成的任务越多；点右上角箭头切换月份，统计和每个任务的热力图会一起更新",
                color = SubtleText, style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/** Dialog for make-up check-ins: tap any day up to today to add or remove a check-in. */
@Composable
private fun RetroCheckinDialog(task: TaskItem, onToggleDate: (String) -> Unit, onDismiss: () -> Unit) {
    val today = TaskStore.today()
    val nowCal = remember { Calendar.getInstance() }
    val curYear = nowCal.get(Calendar.YEAR)
    val curMonth = nowCal.get(Calendar.MONTH)
    var year by remember { mutableIntStateOf(curYear) }
    var month0 by remember { mutableIntStateOf(curMonth) }
    val canNext = year < curYear || (year == curYear && month0 < curMonth)
    val (cells, _) = monthCells(year, month0)
    val monthDays = TaskStore.countInMonth(task, year, month0)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text("补签 · ${task.name}", color = OnBg) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("点日期即可补签或取消，只能补今天及以前的日子。", color = MutedText, style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        if (month0 == 0) { year -= 1; month0 = 11 } else month0 -= 1
                    }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "上个月", tint = OnBg)
                    }
                    Text(
                        "${year}年${month0 + 1}月",
                        color = OnBg,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (canNext) {
                            if (month0 == 11) { year += 1; month0 = 0 } else month0 += 1
                        }
                    }, enabled = canNext) {
                        Icon(
                            Icons.Default.ChevronRight, contentDescription = "下个月",
                            tint = if (canNext) OnBg else SubtleText.copy(alpha = 0.35f)
                        )
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEach { d ->
                        Text(d, color = SubtleText, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    cells.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            week.forEach { day ->
                                if (day == null) {
                                    Spacer(Modifier.weight(1f).height(36.dp))
                                } else {
                                    val key = dateKeyOf(year, month0, day)
                                    val checked = key in task.dates
                                    val future = key > today
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                when {
                                                    checked -> Accent
                                                    future -> FieldBg.copy(alpha = 0.45f)
                                                    else -> FieldBg
                                                }
                                            )
                                            .clickable(enabled = !future) { onToggleDate(key) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "$day",
                                            color = when {
                                                checked -> PageBg
                                                future -> SubtleText.copy(alpha = 0.4f)
                                                else -> OnBg
                                            },
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                            repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                Text("${year}年${month0 + 1}月已打卡 $monthDays 天", color = SubtleText, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完成", color = Accent) } }
    )
}

private fun monthCells(year: Int, month0: Int): Pair<List<Int?>, Int> {
    val first = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month0)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val firstDow = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Monday = 0
    val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)
    return (List(firstDow) { null } + (1..daysInMonth).toList()) to daysInMonth
}

private fun dateKeyOf(year: Int, month0: Int, day: Int): String =
    String.format(Locale.US, "%04d-%02d-%02d", year, month0 + 1, day)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTaskSheet(onDismiss: () -> Unit, onAdd: (String, Boolean, Int) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var weekly by remember { mutableStateOf(false) }
    var target by remember { mutableIntStateOf(3) }
    var hidden by remember { mutableStateOf(true) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = CardBg) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("添加任务", style = MaterialTheme.typography.titleLarge, color = OnBg)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("任务名称") },
                placeholder = { Text("例如：早起 / 背单词 30 分钟 / 运动") }
            )
            Text("频率", color = OnBg, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !weekly, onClick = { weekly = false }, label = { Text("每天") }, colors = chipColors())
                FilterChip(selected = weekly, onClick = { weekly = true }, label = { Text("每周") }, colors = chipColors())
            }
            if (weekly) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("每周目标次数", color = OnBg, modifier = Modifier.weight(1f))
                    TextButton(onClick = { if (target > 1) target-- }) { Text("−", color = Accent, fontSize = 20.sp) }
                    Text("$target 次", color = Accent, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { if (target < 7) target++ }) { Text("+", color = Accent, fontSize = 20.sp) }
                }
            }
            Button(
                onClick = {
                    val n = name.trim()
                    if (n.isNotEmpty()) onAdd(n, weekly, target)
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("添加") }
        }
    }
}

// ---------------------------------------------------------------------------
// Tab 3: 外观
// ---------------------------------------------------------------------------

@Composable
private fun AppearanceTab(state: IslandUiState) {
    var advanced by remember { mutableStateOf(false) }
    var pickerTarget by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val photo = remember(state.photoPath) { PhotoStore.load(state.photoPath, 640) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val path = PhotoStore.copyFromUri(context, uri, PhotoStore.PREFIX_OVERLAY)
            if (path != null) {
                state.updatePhotoPath(path)
                state.updatePicture(IslandPrefs.PICTURE_PHOTO)
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text("外观", style = MaterialTheme.typography.headlineLarge, color = OnBg)
            Text("浮窗长什么样，在这里定", color = MutedText, style = MaterialTheme.typography.bodySmall)
        }

        // App 背景色：原右上角小调色盘，收进外观页顶部（只改 App 界面，不改悬浮窗）
        Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("App 背景色", style = MaterialTheme.typography.titleMedium, color = OnBg)
                SwatchRow(
                    colors = AppBgPresets,
                    selected = state.appBg,
                    onSelect = { state.updateAppBg(it) },
                    onCustom = { pickerTarget = 3 }
                )
                Text(
                    "只改变 App 自己的页面底色，不影响悬浮窗，也不改文字颜色。",
                    color = SubtleText, fontSize = 11.sp, lineHeight = 16.sp
                )
            }
        }

        AppearancePreview(state)

        // 形态：卡片 / 胶囊 / 贴纸 / 圆点
        Text("悬浮窗形态", style = MaterialTheme.typography.titleMedium, color = OnBg)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OverlayOptions.forms.forEach { option ->
                FilterChip(
                    selected = state.form == option.id,
                    onClick = { state.updateForm(option.id) },
                    label = { Text(option.name) },
                    colors = chipColors()
                )
            }
        }
        Text(
            OverlayOptions.forms.firstOrNull { it.id == state.form }?.hint ?: "",
            color = SubtleText, style = MaterialTheme.typography.bodySmall
        )

        // 图画：无图画 / 内置纹样 / 相册图片 / 生长图画
        Text("图画", style = MaterialTheme.typography.titleMedium, color = OnBg)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OverlayOptions.pictures.forEach { (id, name) ->
                FilterChip(
                    selected = state.picture == id,
                    onClick = { state.updatePicture(id) },
                    label = { Text(name) },
                    colors = chipColors()
                )
            }
        }
        when (state.picture) {
            IslandPrefs.PICTURE_PATTERN -> {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OverlayOptions.patterns.forEachIndexed { index, name ->
                        FilterChip(
                            selected = state.pattern == index,
                            onClick = { state.updatePattern(index) },
                            label = { Text(name) },
                            colors = chipColors()
                        )
                    }
                }
            }
            IslandPrefs.PICTURE_PHOTO -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PhotoThumb(state.photoPath, Modifier.size(46.dp))
                    OutlinedButton(onClick = { pickPhoto.launch("image/*") }) {
                        Text(if (state.photoPath.isNotEmpty()) "更换相册图片" else "选择相册图片")
                    }
                }
                Text(
                    "图片会铺满悬浮窗背景；配深色文字或适当压暗，字更清楚。",
                    color = SubtleText, fontSize = 12.sp
                )
            }
            IslandPrefs.PICTURE_GROWTH -> {
                val stage = Growth.stageForDays(state.streakDays)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StickerArt(state, null, Modifier.size(width = 64.dp, height = 46.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "当前连续 ${state.streakDays} 天 · ${Growth.stageLabel(stage)}",
                            color = OnBg, fontSize = 13.sp
                        )
                        Text(
                            "1 天种子 · 7 天发芽 · 14 天小树 · 21 天成林",
                            color = SubtleText, fontSize = 11.sp
                        )
                    }
                }
            }
        }
        if (state.picture != IslandPrefs.PICTURE_NONE) {
            Text("图画压暗：${(state.scrim * 100).toInt()}%", color = OnBg)
            Slider(value = state.scrim, onValueChange = { state.updateScrim(it) }, valueRange = 0f..0.8f)
        }

        Text("皮肤预设", style = MaterialTheme.typography.titleMedium, color = OnBg)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Skins.all.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { skin ->
                        SkinCard(
                            skin = skin,
                            active = state.isSkinActive(skin),
                            onClick = { state.applySkin(skin) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Surface(
            onClick = { advanced = !advanced },
            color = CardBg,
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("高级自定义", color = OnBg, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                Text(if (advanced) "收起" else "展开", color = Accent, style = MaterialTheme.typography.bodySmall)
            }
        }

        if (advanced) {
            Card(colors = CardDefaults.cardColors(containerColor = CardBg), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("背景颜色", color = OnBg)
                    SwatchRow(BackgroundPalette, state.backgroundColor, onSelect = { state.updateBackground(it) }, onCustom = { pickerTarget = 1 })

                    Text("文字颜色", color = OnBg)
                    SwatchRow(TextPalette, state.textColor, onSelect = { state.updateTextColor(it) }, onCustom = { pickerTarget = 2 })

                    Text("圆角：${state.radius.toInt()} dp", color = OnBg)
                    Slider(value = state.radius, onValueChange = { state.updateRadius(it) }, valueRange = 0f..28f)

                    Text("背景透明度：${(state.opacity * 100).toInt()}%", color = OnBg)
                    Slider(value = state.opacity, onValueChange = { state.updateOpacity(it) }, valueRange = 0.05f..1f)

                    Text("字号：${state.textSize.toInt()} sp", color = OnBg)
                    Slider(value = state.textSize, onValueChange = { state.updateTextSize(it) }, valueRange = 10f..34f)

                    Text("字体", color = OnBg)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IslandFonts.options.forEach { opt ->
                            FilterChip(
                                selected = state.font == opt.id,
                                onClick = { state.updateFont(opt.id) },
                                label = { Text(opt.label, fontFamily = IslandFonts.composeFamily(opt.id)) },
                                colors = chipColors()
                            )
                        }
                    }
                }
            }
        }

        Text("自律岛 · 版本 0.7.0", color = SubtleText, style = MaterialTheme.typography.labelSmall)
    }

    if (pickerTarget != 0) {
        val initial = when (pickerTarget) {
            1 -> state.backgroundColor
            2 -> state.textColor
            else -> state.appBg
        }
        ColorPickerDialog(
            title = when (pickerTarget) {
                1 -> "自定义背景色"
                2 -> "自定义文字色"
                else -> "自定义 App 背景色"
            },
            initial = initial,
            presets = if (pickerTarget == 3) AppBgPresets else emptyList(),
            onDismiss = { pickerTarget = 0 },
            onConfirm = { color ->
                when (pickerTarget) {
                    1 -> state.updateBackground(color)
                    2 -> state.updateTextColor(color)
                    else -> state.updateAppBg(color)
                }
                pickerTarget = 0
            }
        )
    }
}

@Composable
internal fun PhotoThumb(path: String, modifier: Modifier = Modifier) {
    val bitmap = remember(path) { PhotoStore.load(path, 256) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "当前悬浮窗图片",
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            modifier.clip(RoundedCornerShape(10.dp)).background(FieldBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Palette, contentDescription = null, tint = SubtleText, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun AppearancePreview(state: IslandUiState) {
    val now = System.currentTimeMillis()
    val form = state.form
    val photo = remember(state.photoPath) { PhotoStore.load(state.photoPath, 640) }
    val shape = when (form) {
        IslandPrefs.FORM_CAPSULE -> RoundedCornerShape(50)
        IslandPrefs.FORM_DOT -> CircleShape
        else -> RoundedCornerShape(state.radius.dp)
    }
    Box(
        Modifier.fillMaxWidth().height(172.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(StageBg),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.then(
                when {
                    form == IslandPrefs.FORM_DOT -> Modifier.size(62.dp)
                    form == IslandPrefs.FORM_CAPSULE -> Modifier.width(288.dp)
                    else -> Modifier.width(250.dp)
                }
            )
                .clip(shape)
                .border(0.5.dp, OutlineSoft, shape)
        ) {
            AndroidView(
                factory = { ctx -> View(ctx) },
                update = { v -> v.background = previewBgDrawable(v.context, state, form, photo) },
                modifier = Modifier.matchParentSize()
            )
            when (form) {
                IslandPrefs.FORM_DOT -> Box(
                    Modifier.fillMaxSize().padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    IslandText(DisplayFormat.dotText(state.prefs, now), state, state.textSize.coerceAtMost(15f))
                }
                IslandPrefs.FORM_CAPSULE -> Box(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    IslandText(
                        DisplayFormat.capsuleText(state.prefs, now), state,
                        (state.textSize * 0.8f).coerceAtMost(22f), maxLines = 1
                    )
                }
                else -> Column(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (form == IslandPrefs.FORM_STICKER) {
                        StickerArt(state, photo, Modifier.size(width = 64.dp, height = 46.dp))
                        Spacer(Modifier.height(3.dp))
                    }
                    previewLines(state, now).forEach { line ->
                        IslandText(
                            line, state,
                            if (form == IslandPrefs.FORM_STICKER) state.textSize.coerceAtMost(28f) * 0.92f
                            else state.textSize.coerceAtMost(24f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkinCard(skin: Skin, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.height(66.dp),
        shape = shape,
        color = Color(skin.bg).copy(alpha = skin.alpha),
        border = BorderStroke(
            if (active) 2.dp else 0.5.dp,
            if (active) Accent else OutlineSoft
        )
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Aa 自律",
                color = Color(skin.text),
                fontFamily = IslandFonts.composeFamily(skin.font),
                fontWeight = fontWeightFor(skin.font),
                fontSize = 13.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(skin.name, color = Color(skin.text).copy(alpha = 0.8f), fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                if (active) Icon(Icons.Default.Check, contentDescription = "已选中", tint = Accent, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun SwatchRow(
    colors: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onCustom: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        colors.forEach { color ->
            val isSelected = (color and 0xFFFFFF) == (selected and 0xFFFFFF)
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(color))
                    .border(
                        if (isSelected) 2.dp else 0.5.dp,
                        if (isSelected) Accent else OutlineSoft,
                        CircleShape
                    )
                    .clickable { onSelect(color) }
            )
        }
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(FieldBg)
                .border(0.5.dp, Accent.copy(alpha = 0.6f), CircleShape)
                .clickable { onCustom() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Edit, contentDescription = "自定义颜色", tint = Accent, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun ColorPickerDialog(
    title: String,
    initial: Int,
    presets: List<Int> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial or 0xFF000000.toInt(), it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
    val hex = String.format(Locale.US, "#%06X", argb and 0xFFFFFF)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text(title, color = OnBg) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (presets.isNotEmpty()) {
                    Text("快捷预设（点一下直接用）", color = MutedText, style = MaterialTheme.typography.bodySmall)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        presets.forEach { preset ->
                            val selected = (preset and 0xFFFFFF) == (initial and 0xFFFFFF)
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset))
                                    .border(
                                        if (selected) 2.dp else 0.5.dp,
                                        if (selected) Accent else OutlineSoft,
                                        CircleShape
                                    )
                                    .clickable { onConfirm(preset) }
                            )
                        }
                    }
                }
                Box(
                    Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp))
                        .background(Color(argb))
                        .border(0.5.dp, OutlineSoft, RoundedCornerShape(12.dp))
                )
                Text("色相  ${hue.toInt()}°", color = MutedText, style = MaterialTheme.typography.bodySmall)
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
                Text("饱和度  ${(sat * 100).toInt()}%", color = MutedText, style = MaterialTheme.typography.bodySmall)
                Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)
                Text("明度  ${(value * 100).toInt()}%", color = MutedText, style = MaterialTheme.typography.bodySmall)
                Slider(value = value, onValueChange = { value = it }, valueRange = 0f..1f)
                Text(hex, color = OnBg, style = MaterialTheme.typography.titleMedium)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(argb or 0xFF000000.toInt()) }) { Text("使用这个颜色", color = Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = MutedText) } }
    )
}

internal fun pickTargetDateTime(context: Context, initial: Long, onPicked: (Long) -> Unit) {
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
