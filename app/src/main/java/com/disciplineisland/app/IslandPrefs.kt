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

    // Appearance
    const val KEY_BG = "overlay_bg"
    const val KEY_TEXT = "overlay_text"
    const val KEY_ALPHA = "overlay_alpha"
    const val KEY_TEXT_SIZE = "overlay_text_size"
    const val KEY_FONT = "overlay_font"

    // Window position / size
    const val KEY_X = "overlay_x"
    const val KEY_Y = "overlay_y"
    const val KEY_W = "overlay_width"
    const val KEY_H = "overlay_height"

    // Content modules (each one is a switch in the app)
    const val KEY_SHOW_CLOCK = "show_clock"
    const val KEY_SHOW_TEXT = "show_custom_text"
    const val KEY_CUSTOM_TEXT = "custom_text"
    const val KEY_SHOW_COUNTDOWN = "show_countdown"
    const val KEY_COUNTDOWN_TARGET = "countdown_target"
    const val KEY_SHOW_CHECKIN = "show_checkin"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Live service state exposed to Compose. */
object OverlayState {
    var running by mutableStateOf(false)
}

data class TaskItem(
    val id: String,
    val name: String,
    val dates: List<String>
)

object TaskStore {
    private const val KEY_TASKS = "checkin_tasks"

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
                TaskItem(obj.optString("id"), obj.optString("name"), dates)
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
            arr.put(o)
        }
        prefs.edit().putString(KEY_TASKS, arr.toString()).apply()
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
        val done = tasks.count { TaskStore.isCheckedToday(it) }
        return "今日打卡 $done/${tasks.size}"
    }

    fun targetDateText(target: Long): String {
        if (target <= 0L) return "未设置目标时间"
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(target))
    }
}
