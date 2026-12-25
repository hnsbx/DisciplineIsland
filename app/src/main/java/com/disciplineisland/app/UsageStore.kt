package com.disciplineisland.app

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import java.util.Calendar

/** One app's foreground time inside the chosen range. */
data class AppUsage(val pkg: String, val label: String, val ms: Long)

/**
 * Reads Android's usage stats (needs the system "使用情况访问权限").
 * All calls are cheap enough for a page refresh; the reminder service only polls once every 15 s.
 */
object UsageStore {
    fun granted(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
                )
            }
        } catch (e: Exception) {
            return false
        }
        if (mode == AppOpsManager.MODE_DEFAULT) {
            return context.checkCallingOrSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Start of the day [offsetDays] ago (0 = today), local time. */
    private fun dayStart(offsetDays: Int, now: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, -offsetDays)
        return cal.timeInMillis
    }

    /** Total foreground time of the last 7 days, oldest first; the last element is today. */
    fun dailyTotals(context: Context, now: Long = System.currentTimeMillis()): List<Long> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return List(7) { 0L }
        return (6 downTo 0).map { off ->
            val start = dayStart(off, now)
            val end = if (off == 0) now else dayStart(off - 1, now)
            try {
                usm.queryAndAggregateUsageStats(start, end).values
                    .sumOf { it.totalTimeInForeground.coerceAtLeast(0L) }
            } catch (e: Exception) {
                0L
            }
        }
    }

    fun todayTotal(context: Context, now: Long = System.currentTimeMillis()): Long =
        dailyTotals(context, now).lastOrNull() ?: 0L

    /** Per-app usage for today ([days] = 1) or the last 7 days, sorted by time descending. */
    fun appUsage(
        context: Context,
        days: Int,
        now: Long = System.currentTimeMillis(),
        limit: Int = 8
    ): List<AppUsage> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyList()
        val pm = context.packageManager
        val acc = HashMap<String, Long>()
        try {
            val stats: List<android.app.usage.UsageStats> =
                if (days <= 1) {
                    usm.queryAndAggregateUsageStats(dayStart(0, now), now).values.toList()
                } else {
                    (days - 1 downTo 0).flatMap { off ->
                        val s = dayStart(off, now)
                        val e = if (off == 0) now else dayStart(off - 1, now)
                        usm.queryAndAggregateUsageStats(s, e).values.toList()
                    }
                }
            for (st in stats) {
                val ms = st.totalTimeInForeground
                if (ms > 0L) acc[st.packageName] = (acc[st.packageName] ?: 0L) + ms
            }
        } catch (e: Exception) {
            return emptyList()
        }
        if (acc.isEmpty()) return emptyList()
        return acc.entries
            .map { (pkg, ms) ->
                val label = try {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString()
                } catch (e: Exception) {
                    pkg.substringAfterLast('.')
                }
                AppUsage(pkg, label.ifBlank { pkg.substringAfterLast('.') }, ms)
            }
            .filter { it.label.isNotBlank() }
            .sortedByDescending { it.ms }
            .take(limit)
    }
}
