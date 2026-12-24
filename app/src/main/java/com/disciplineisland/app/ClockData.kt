package com.disciplineisland.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** One todo for the clock tab's countdown block. */
data class TodoItem(
    val id: String,
    val name: String,
    /** "duration" (倒计时时长) or "deadline" (截至时刻) */
    val mode: String,
    val durationSec: Int,
    /** Absolute deadline in epoch millis, used when mode == "deadline". */
    val deadlineAt: Long
)

object TodoStore {
    fun newId(): String = UUID.randomUUID().toString()

    fun load(prefs: SharedPreferences): List<TodoItem> {
        val raw = prefs.getString(IslandPrefs.KEY_TODOS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                TodoItem(
                    id = o.optString("id").ifEmpty { newId() },
                    name = o.optString("name", "待办"),
                    mode = o.optString("mode", "duration").let { if (it == "deadline") "deadline" else "duration" },
                    durationSec = o.optInt("durationSec", 1500).coerceIn(1, 24 * 3600),
                    deadlineAt = o.optLong("deadlineAt", 0L)
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(prefs: SharedPreferences, todos: List<TodoItem>) {
        val arr = JSONArray()
        todos.forEach { t ->
            val o = JSONObject()
            o.put("id", t.id)
            o.put("name", t.name)
            o.put("mode", t.mode)
            o.put("durationSec", t.durationSec)
            o.put("deadlineAt", t.deadlineAt)
            arr.put(o)
        }
        prefs.edit().putString(IslandPrefs.KEY_TODOS, arr.toString()).apply()
    }
}

/** The single running (or paused) countdown. Only one todo can run at a time. */
object ClockCountdown {
    data class Active(
        val id: String,
        val name: String,
        val totalMs: Long,
        val endAt: Long,
        val pausedLeftMs: Long,
        val running: Boolean
    )

    fun active(prefs: SharedPreferences): Active? {
        val id = prefs.getString(IslandPrefs.KEY_CD_ID, "") ?: ""
        if (id.isEmpty()) return null
        val total = prefs.getLong(IslandPrefs.KEY_CD_TOTAL, 0L)
        if (total <= 0L) return null
        val running = prefs.getBoolean(IslandPrefs.KEY_CD_RUNNING, false)
        val endAt = prefs.getLong(IslandPrefs.KEY_CD_END_AT, 0L)
        val left = prefs.getLong(IslandPrefs.KEY_CD_LEFT, 0L)
        if (!running && left <= 0L) return null
        return Active(
            id = id,
            name = prefs.getString(IslandPrefs.KEY_CD_NAME, "") ?: "",
            totalMs = total,
            endAt = endAt,
            pausedLeftMs = left,
            running = running
        )
    }

    fun remainingMs(a: Active, now: Long = System.currentTimeMillis()): Long =
        if (a.running) (a.endAt - now).coerceAtLeast(0L) else a.pausedLeftMs.coerceAtLeast(0L)

    /** Returns false when another countdown is already active, or the deadline / duration is not in the future. */
    fun start(context: Context, todo: TodoItem): Boolean {
        val prefs = IslandPrefs.prefs(context)
        if (active(prefs) != null) return false
        val now = System.currentTimeMillis()
        val total = when (todo.mode) {
            "deadline" -> todo.deadlineAt - now
            else -> todo.durationSec * 1000L
        }
        if (total <= 0L) return false
        prefs.edit()
            .putString(IslandPrefs.KEY_CD_ID, todo.id)
            .putString(IslandPrefs.KEY_CD_NAME, todo.name)
            .putLong(IslandPrefs.KEY_CD_TOTAL, total)
            .putLong(IslandPrefs.KEY_CD_END_AT, now + total)
            .putLong(IslandPrefs.KEY_CD_LEFT, total)
            .putBoolean(IslandPrefs.KEY_CD_RUNNING, true)
            .apply()
        scheduleAlarm(context, now + total, todo.name)
        return true
    }

    fun pause(context: Context) {
        val prefs = IslandPrefs.prefs(context)
        val a = active(prefs) ?: return
        if (!a.running) return
        val left = (a.endAt - System.currentTimeMillis()).coerceAtLeast(0L)
        prefs.edit()
            .putBoolean(IslandPrefs.KEY_CD_RUNNING, false)
            .putLong(IslandPrefs.KEY_CD_LEFT, left)
            .apply()
        cancelAlarm(context)
    }

    fun resume(context: Context) {
        val prefs = IslandPrefs.prefs(context)
        val a = active(prefs) ?: return
        if (a.running) return
        val left = a.pausedLeftMs.coerceAtLeast(0L)
        if (left <= 0L) {
            clearState(prefs)
            return
        }
        val endAt = System.currentTimeMillis() + left
        prefs.edit()
            .putBoolean(IslandPrefs.KEY_CD_RUNNING, true)
            .putLong(IslandPrefs.KEY_CD_END_AT, endAt)
            .apply()
        scheduleAlarm(context, endAt, a.name)
    }

    /** User pressed 结束: drop the countdown and the pending alarm. */
    fun stop(context: Context) {
        cancelAlarm(context)
        clearState(IslandPrefs.prefs(context))
    }

    /** Clear persisted countdown fields only (the alarm receiver still owns the notification). */
    fun clearState(prefs: SharedPreferences) {
        prefs.edit()
            .remove(IslandPrefs.KEY_CD_ID)
            .remove(IslandPrefs.KEY_CD_NAME)
            .remove(IslandPrefs.KEY_CD_TOTAL)
            .remove(IslandPrefs.KEY_CD_END_AT)
            .remove(IslandPrefs.KEY_CD_LEFT)
            .remove(IslandPrefs.KEY_CD_RUNNING)
            .apply()
    }

    private fun alarmIntent(context: Context, name: String): PendingIntent {
        val i = Intent(context, TodoAlarmReceiver::class.java)
            .setAction(ACTION_TODO_ALARM)
            .putExtra(EXTRA_NAME, name)
        return PendingIntent.getBroadcast(
            context, REQ_CODE, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleAlarm(context: Context, at: Long, name: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(context, name))
        } catch (_: Exception) {
            am.set(AlarmManager.RTC_WAKEUP, at, alarmIntent(context, name))
        }
    }

    private fun cancelAlarm(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(alarmIntent(context, ""))
    }

    const val ACTION_TODO_ALARM = "com.disciplineisland.action.TODO_ALARM"
    const val EXTRA_NAME = "todo_name"
    private const val REQ_CODE = 2002
}

/** Fires at the countdown's end time: clears the stored countdown, posts a notification and vibrates. */
class TodoAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ClockCountdown.ACTION_TODO_ALARM) return
        val name = intent.getStringExtra(ClockCountdown.EXTRA_NAME).orEmpty().ifEmpty { "待办" }
        ClockCountdown.clearState(IslandPrefs.prefs(context))
        notifyDone(context, name)
        vibrate(context)
    }

    private fun ensureChannel(context: Context): String {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "待办倒计时", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "待办倒计时结束时提醒"
                }
            )
        }
        return CHANNEL_ID
    }

    private fun notifyDone(context: Context, name: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, ensureChannel(context))
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("待办倒计时结束")
            .setContentText("「$name」时间到了")
            .setAutoCancel(true)
            .setContentIntent(open)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        try {
            nm.notify(NOTIFY_ID, n)
        } catch (_: Exception) {
            // Android 13+ without POST_NOTIFICATIONS: silently skip the notification, vibration still runs.
        }
    }

    private fun vibrate(context: Context) {
        try {
            val pattern = longArrayOf(0L, 600L, 200L, 600L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(pattern, -1)
                }
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val CHANNEL_ID = "discipline_island_todo"
        private const val NOTIFY_ID = 2002
    }
}
