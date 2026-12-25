package com.disciplineisland.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Shared preference keys and helpers used by both the UI and the overlay service. */
object IslandPrefs {
    const val PREFS = "island_settings"

    // Overlay form (silhouette) options
    const val FORM_CARD = "card"
    const val FORM_CAPSULE = "capsule"
    const val FORM_STICKER = "sticker"
    const val FORM_DOT = "dot"

    // Picture options
    const val PICTURE_NONE = "none"
    const val PICTURE_PATTERN = "pattern"
    const val PICTURE_PHOTO = "photo"
    const val PICTURE_GROWTH = "growth"

    // Appearance
    const val KEY_BG = "overlay_bg"
    const val KEY_TEXT = "overlay_text"
    const val KEY_ALPHA = "overlay_alpha"
    const val KEY_TEXT_SIZE = "overlay_text_size"
    const val KEY_FONT = "overlay_font"
    const val KEY_RADIUS = "overlay_radius"

    // Window position / size
    const val KEY_X = "overlay_x"
    const val KEY_Y = "overlay_y"
    const val KEY_W = "overlay_width"
    const val KEY_H = "overlay_height"
    const val KEY_POS_FRAC_X = "overlay_pos_frac_x"
    const val KEY_POS_FRAC_Y = "overlay_pos_frac_y"

    // Content modules (each one is a switch in the app)
    const val KEY_SHOW_CLOCK = "show_clock"
    const val KEY_SHOW_TEXT = "show_custom_text"
    const val KEY_CUSTOM_TEXT = "custom_text"
    const val KEY_SHOW_COUNTDOWN = "show_countdown"
    const val KEY_COUNTDOWN_TARGET = "countdown_target"
    const val KEY_SHOW_CHECKIN = "show_checkin"

    // Pause
    const val KEY_PAUSE_UNTIL = "pause_until"

    // Overlay form, small handle and picture
    const val KEY_FORM = "overlay_form"
    const val KEY_SHOW_HANDLE = "overlay_show_handle"
    const val KEY_LOCKED = "overlay_locked"
    const val KEY_PICTURE = "overlay_picture"
    const val KEY_PATTERN = "overlay_pattern"
    const val KEY_PHOTO_PATH = "overlay_photo_path"
    const val KEY_SCRIM = "overlay_scrim"

    // App UI
    const val KEY_APP_BG = "app_bg"
    const val KEY_QUOTE_INDEX = "quote_index"
    const val KEY_QUOTE_DAY = "quote_day"

    // Per-form overlay sizes (width / height in px, key suffix = form id)
    fun formWidthKey(form: String): String = "overlay_w_$form"
    fun formHeightKey(form: String): String = "overlay_h_$form"

    // Clock tab (big clock + todo countdown)
    const val KEY_CLOCK_BG = "clock_bg"
    const val KEY_CLOCK_PHOTO = "clock_photo_path"
    const val KEY_CLOCK_SHOW_SECONDS = "clock_show_seconds"
    const val KEY_CLOCK_SHOW_DATE = "clock_show_date"
    const val KEY_CLOCK_KEEP_ON = "clock_keep_on"
    const val KEY_TODOS = "clock_todos"
    const val KEY_CD_ID = "cd_todo_id"
    const val KEY_CD_NAME = "cd_todo_name"
    const val KEY_CD_TOTAL = "cd_total_ms"
    const val KEY_CD_END_AT = "cd_end_at"
    const val KEY_CD_LEFT = "cd_paused_left_ms"
    const val KEY_CD_RUNNING = "cd_running"
    const val DEFAULT_CLOCK_BG = 0xFF0D1613.toInt()

    // 待办页：待办清单（未完成 / 已完成）
    const val KEY_PLANS = "plan_items"

    // 时钟页：屏幕使用提醒（今日额度 / 倒计时两种模式）
    const val KEY_REMIND_ON = "usage_remind_on"
    const val KEY_REMIND_MODE = "usage_remind_mode"          // "quota" / "countdown"
    const val KEY_REMIND_MINUTES = "usage_remind_minutes"    // 额度时长 = 提醒时长（分钟）
    const val KEY_REMIND_VIBRATE = "usage_remind_vibrate"
    const val KEY_REMIND_CD_END = "usage_remind_cd_end"      // 倒计时模式的结束时刻（ms），0 = 未开始
    const val KEY_QUOTA_ALERT_DAY = "usage_quota_alert_day"  // 今日额度已提醒过的日期
    const val KEY_ALERT_ACTIVE = "usage_alert_active"        // 悬浮窗深红「时间到」状态

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Live service state exposed to Compose. */
object OverlayState {
    var running by mutableStateOf(false)
}

data class FormOption(val id: String, val name: String, val hint: String)

/** Options shown in the app for the four overlay forms, pictures and built-in patterns. */
object OverlayOptions {
    val forms = listOf(
        FormOption(IslandPrefs.FORM_CARD, "卡片", "多行文字，经典样式"),
        FormOption(IslandPrefs.FORM_CAPSULE, "胶囊", "单行显示，一行讲完"),
        FormOption(IslandPrefs.FORM_STICKER, "贴纸", "带图画的小徽章，图画在上、文字在下"),
        FormOption(IslandPrefs.FORM_DOT, "圆点", "只留一个关键数字，双击可临时折叠")
    )
    val patterns = listOf("斜纹", "波点", "格纹", "纸纹", "星空")
    val pictures = listOf(
        IslandPrefs.PICTURE_NONE to "无图画",
        IslandPrefs.PICTURE_PATTERN to "内置纹样",
        IslandPrefs.PICTURE_PHOTO to "相册图片",
        IslandPrefs.PICTURE_GROWTH to "生长图画"
    )
}

data class TaskItem(
    val id: String,
    val name: String,
    val dates: List<String>,
    /** "daily" or "weekly" */
    val freq: String = "daily",
    val weeklyTarget: Int = 3,
    /** Missed-day red marking: "off" / "manual" (自己标红) / "auto" (自然日结束自动标红) */
    val redMode: String = TaskStore.RED_OFF,
    /** Dates the user manually marked red in manual mode (only for this task's heatmap). */
    val redDates: List<String> = emptyList()
)

object TaskStore {
    private const val KEY_TASKS = "checkin_tasks"

    const val RED_OFF = "off"
    const val RED_MANUAL = "manual"
    const val RED_AUTO = "auto"

    private fun dayFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun today(): String = dayFormat().format(Date())

    fun newId(): String = UUID.randomUUID().toString()

    fun load(prefs: SharedPreferences): List<TaskItem> {
        val raw = prefs.getString(KEY_TASKS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val dates = mutableListOf<String>()
                obj.optJSONArray("dates")?.let { d ->
                    for (j in 0 until d.length()) dates.add(d.getString(j))
                }
                val redDates = mutableListOf<String>()
                obj.optJSONArray("redDates")?.let { d ->
                    for (j in 0 until d.length()) redDates.add(d.getString(j))
                }
                val mode = obj.optString("redMode", RED_OFF)
                TaskItem(
                    obj.optString("id"),
                    obj.optString("name"),
                    dates,
                    obj.optString("freq", "daily").ifEmpty { "daily" },
                    obj.optInt("weeklyTarget", 3).coerceIn(1, 7),
                    if (mode == RED_MANUAL || mode == RED_AUTO) mode else RED_OFF,
                    redDates.sorted()
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(prefs: SharedPreferences, tasks: List<TaskItem>) {
        val arr = JSONArray()
        tasks.forEach { t ->
            val o = JSONObject()
            o.put("id", t.id)
            o.put("name", t.name)
            o.put("dates", JSONArray(t.dates))
            o.put("freq", t.freq)
            o.put("weeklyTarget", t.weeklyTarget)
            o.put("redMode", t.redMode)
            o.put("redDates", JSONArray(t.redDates))
            arr.put(o)
        }
        prefs.edit().putString(KEY_TASKS, arr.toString()).apply()
    }

    fun setRedMode(t: TaskItem, mode: String): TaskItem =
        t.copy(redMode = if (mode == RED_MANUAL || mode == RED_AUTO) mode else RED_OFF)

    /** Manual mode: tap a past, unchecked day to toggle its red mark. Today / future days are ignored. */
    fun toggleRedDate(t: TaskItem, day: String): TaskItem {
        if (day >= today()) return t
        if (day in t.dates) return t
        val next = if (day in t.redDates) t.redDates - day else t.redDates + day
        return t.copy(redDates = next.sorted())
    }

    private fun daysOfMonth(year: Int, month0: Int): List<String> {
        val cal = Calendar.getInstance().apply { set(year, month0, 1) }
        val n = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val prefix = monthPrefix(year, month0)
        return (1..n).map { prefix + String.format(Locale.US, "%02d", it) }
    }

    /**
     * Days that should be painted red on THIS task's heatmap for the given month.
     * Manual: user-toggled missed days. Auto: past days without check-in (daily), or
     * un-checked days of natural weeks (Mon–Sun) that ended below the weekly target (weekly).
     * Never includes checked days, and never touches the all-tasks heatmap.
     */
    fun redDays(t: TaskItem, year: Int, month0: Int, todayKey: String = today()): Set<String> {
        val checked = t.dates.toSet()
        val days = daysOfMonth(year, month0)
        val prefix = monthPrefix(year, month0)
        return when (t.redMode) {
            RED_MANUAL -> t.redDates.filter { it.startsWith(prefix) && it < todayKey && it !in checked }.toSet()
            RED_AUTO -> {
                if (t.freq == "weekly") {
                    val out = mutableSetOf<String>()
                    val first = Calendar.getInstance().apply { set(year, month0, 1) }
                    val offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7
                    first.add(Calendar.DAY_OF_YEAR, -offset)
                    val lastKey = days.lastOrNull() ?: return emptySet()
                    val fmt = dayFormat()
                    val cal = first.clone() as Calendar
                    while (true) {
                        val mondayKey = fmt.format(cal.time)
                        if (mondayKey > lastKey) break
                        val endCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 6) }
                        val sundayKey = fmt.format(endCal.time)
                        // Natural week fully ended before today and target not met -> red its unchecked days.
                        if (sundayKey < todayKey &&
                            t.dates.count { it in mondayKey..sundayKey } < t.weeklyTarget
                        ) {
                            for (i in 0..6) {
                                val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, i) }
                                val k = fmt.format(c.time)
                                if (k.startsWith(prefix) && k < todayKey && k !in checked) out.add(k)
                            }
                        }
                        cal.add(Calendar.DAY_OF_YEAR, 7)
                    }
                    out
                } else {
                    days.filter { it < todayKey && it !in checked }.toSet()
                }
            }
            else -> emptySet()
        }
    }

    /** Consecutive checked days ending today (or yesterday when today is not checked yet). */
    fun streak(t: TaskItem, now: Date = Date()): Int {
        val set = t.dates.toSet()
        val cal = Calendar.getInstance().apply { time = now }
        val fmt = dayFormat()
        if (fmt.format(cal.time) !in set) cal.add(Calendar.DAY_OF_YEAR, -1)
        var count = 0
        while (fmt.format(cal.time) in set) {
            count++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return count
    }

    fun isCheckedToday(t: TaskItem): Boolean = today() in t.dates

    fun toggleToday(t: TaskItem): TaskItem {
        val day = today()
        val next = if (day in t.dates) t.dates - day else t.dates + day
        return t.copy(dates = next.sorted())
    }

    /** Toggle one specific day (make-up check-in / undo). Future days are ignored. */
    fun toggleDate(t: TaskItem, day: String): TaskItem {
        if (day > today()) return t
        val next = if (day in t.dates) t.dates - day else t.dates + day
        return t.copy(dates = next.sorted())
    }

    /** Key of the Monday of the current week (weeks run Monday to Sunday). */
    fun weekStartKey(now: Calendar = Calendar.getInstance()): String {
        // Calendar.DAY_OF_WEEK: Sunday=1 ... Saturday=7  ->  offset from Monday: Mon=0 ... Sun=6
        val offset = (now.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val cal = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -offset)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
        }
        return dayFormat().format(cal.time)
    }

    /** Monday-to-today count for weekly tasks. */
    fun weekCount(t: TaskItem): Int {
        val start = weekStartKey()
        val todayKey = today()
        return t.dates.count { it in start..todayKey }
    }

    /** Total check-in records across all tasks in the current week (Mon..today). */
    fun weekTotal(tasks: List<TaskItem>): Int {
        val start = weekStartKey()
        val todayKey = today()
        return tasks.sumOf { t -> t.dates.count { it in start..todayKey } }
    }

    fun monthPrefix(year: Int, month0: Int): String = String.format(Locale.US, "%04d-%02d-", year, month0 + 1)

    /** Check-in records for one task in the given month. */
    fun countInMonth(t: TaskItem, year: Int, month0: Int): Int {
        val prefix = monthPrefix(year, month0)
        return t.dates.count { it.startsWith(prefix) }
    }

    /** Check-in records for all tasks in the given month. */
    fun totalInMonth(tasks: List<TaskItem>, year: Int, month0: Int): Int =
        tasks.sumOf { countInMonth(it, year, month0) }

    /** Number of distinct days with at least one check-in in the given month. */
    fun daysCheckedInMonth(tasks: List<TaskItem>, year: Int, month0: Int): Int {
        val prefix = monthPrefix(year, month0)
        return tasks.flatMap { it.dates }.filter { it.startsWith(prefix) }.distinct().size
    }

    fun totalThisMonth(tasks: List<TaskItem>): Int {
        val cal = Calendar.getInstance()
        return totalInMonth(tasks, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
    }

    /** Single source of truth for "this task is done for its period". */
    fun isTaskDone(t: TaskItem): Boolean =
        if (t.freq == "weekly") weekCount(t) >= t.weeklyTarget else isCheckedToday(t)

    /** Highest active streak across all tasks (run ending today or yesterday). */
    fun bestCurrentStreak(tasks: List<TaskItem>): Int =
        tasks.maxOfOrNull { streak(it) } ?: 0

    /** Longest consecutive-day run across all tasks. */
    fun maxStreak(tasks: List<TaskItem>): Int {
        var best = 0
        val fmt = dayFormat()
        tasks.forEach { t ->
            val sorted = t.dates.distinct().sorted()
            var run = 0
            var prev: Date? = null
            sorted.forEach { day ->
                val date = try { fmt.parse(day) } catch (e: Exception) { null } ?: return@forEach
                if (prev != null) {
                    val cal = Calendar.getInstance().apply { time = prev }
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                    run = if (fmt.format(cal.time) == day) run + 1 else 1
                } else {
                    run = 1
                }
                prev = date
                if (run > best) best = run
            }
        }
        return best
    }
}

/** Text builders shared by the in-app preview and the real floating window. */
object DisplayFormat {
    private fun two(v: Long): String = if (v < 10) "0$v" else v.toString()

    fun countdownText(target: Long, now: Long = System.currentTimeMillis()): String {
        if (target <= 0L) return "未设置倒计时"
        val diff = target - now
        if (diff <= 0L) return "目标已到达"
        val days = diff / 86_400_000L
        val hours = (diff % 86_400_000L) / 3_600_000L
        val minutes = (diff % 3_600_000L) / 60_000L
        val seconds = (diff % 60_000L) / 1000L
        return if (days > 0) {
            "还有 $days 天 ${two(hours)}:${two(minutes)}:${two(seconds)}"
        } else {
            "还有 ${two(hours)}:${two(minutes)}:${two(seconds)}"
        }
    }

    fun checkinText(prefs: SharedPreferences): String {
        val tasks = TaskStore.load(prefs)
        if (tasks.isEmpty()) return "还没有打卡任务"
        val done = tasks.count { TaskStore.isTaskDone(it) }
        return "今日打卡 $done/${tasks.size}"
    }

    /** Single-line content for the capsule form. */
    fun capsuleText(prefs: SharedPreferences, now: Long = System.currentTimeMillis()): String {
        val parts = mutableListOf<String>()
        if (prefs.getBoolean(IslandPrefs.KEY_SHOW_CLOCK, true)) {
            parts.add(SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(now)))
        }
        if (prefs.getBoolean(IslandPrefs.KEY_SHOW_TEXT, false)) {
            val t = prefs.getString(IslandPrefs.KEY_CUSTOM_TEXT, "")?.trim().orEmpty().replace("\n", " ")
            if (t.isNotEmpty()) parts.add(t)
        }
        if (prefs.getBoolean(IslandPrefs.KEY_SHOW_COUNTDOWN, false)) {
            parts.add(countdownText(prefs.getLong(IslandPrefs.KEY_COUNTDOWN_TARGET, 0L), now))
        }
        if (prefs.getBoolean(IslandPrefs.KEY_SHOW_CHECKIN, false)) {
            parts.add(checkinText(prefs))
        }
        return if (parts.isEmpty()) "点击输入文字" else parts.joinToString(" · ")
    }

    /** One compact value for the dot form, picking the most informative module. */
    fun dotText(prefs: SharedPreferences, now: Long = System.currentTimeMillis()): String {
        val target = prefs.getLong(IslandPrefs.KEY_COUNTDOWN_TARGET, 0L)
        if (prefs.getBoolean(IslandPrefs.KEY_SHOW_COUNTDOWN, false) && target > now) {
            val diff = target - now
            val days = diff / 86_400_000L
            if (days >= 1) return "${days}天"
            val hours = (diff % 86_400_000L) / 3_600_000L
            val minutes = (diff % 3_600_000L) / 60_000L
            return "${two(hours)}:${two(minutes)}"
        }
        if (prefs.getBoolean(IslandPrefs.KEY_SHOW_CHECKIN, false)) {
            val tasks = TaskStore.load(prefs)
            if (tasks.isNotEmpty()) {
                return "${tasks.count { TaskStore.isTaskDone(it) }}/${tasks.size}"
            }
        }
        if (prefs.getBoolean(IslandPrefs.KEY_SHOW_CLOCK, true)) {
            return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
        }
        val custom = prefs.getString(IslandPrefs.KEY_CUSTOM_TEXT, "")?.trim().orEmpty()
        if (prefs.getBoolean(IslandPrefs.KEY_SHOW_TEXT, false) && custom.isNotEmpty()) {
            return custom.replace("\n", " ").take(3)
        }
        return "岛"
    }

    fun targetDateText(target: Long): String {
        if (target <= 0L) return "未设置目标时间"
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(target))
    }
}
