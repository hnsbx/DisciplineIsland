package com.disciplineisland.app

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.util.Calendar

/** One app's foreground time inside the chosen range. */
data class AppUsage(val pkg: String, val label: String, val ms: Long, val icon: ImageBitmap? = null)

/** Friendly names for packages that may be hidden by the launcher or share a generic label. */
private val APP_ALIASES = mapOf(
    "com.android.launcher" to "系统桌面",
    "com.android.launcher3" to "系统桌面",
    "com.oplus.launcher" to "系统桌面",
    "com.bbk.launcher2" to "系统桌面",
    "com.huawei.android.launcher" to "系统桌面",
    "com.miui.home" to "系统桌面",
    "com.android.systemui" to "系统界面",
    "com.android.settings" to "设置",
    "com.android.chrome" to "Chrome",
    "com.android.webview" to "WebView",
    "com.google.android.webview" to "WebView",
    "com.ss.android.ugc.aweme" to "抖音",
    "com.ss.android.ugc.aweme.lite" to "抖音极速版",
    "com.smile.gifmaker" to "快手",
    "com.tencent.mm" to "微信",
    "com.tencent.mobileqq" to "QQ",
    "com.tencent.tmgp.sgame" to "王者荣耀",
    "com.tencent.tmgp.pubgmhd" to "和平精英",
    "com.tencent.tmgp.pubgm" to "和平精英",
    "com.miHoYo.Yuanshen" to "原神",
    "com.miHoYo.hkrpg" to "崩坏：星穹铁道",
    "com.miHoYo.hkrpg.bilibili" to "崩坏：星穹铁道",
    "tv.danmaku.bili" to "哔哩哔哩",
    "com.ss.android.article.news" to "今日头条",
    "com.sina.weibo" to "微博",
    "com.taobao.taobao" to "淘宝",
    "com.eg.android.AlipayGphone" to "支付宝",
    "com.netease.cloudmusic" to "网易云音乐",
    "com.xingin.xhs" to "小红书",
    "com.xunmeng.pinduoduo" to "拼多多",
    "com.jingdong.app.mall" to "京东",
    "com.zhihu.android" to "知乎",
    "com.google.android.youtube" to "YouTube",
    "com.android.vending" to "Google Play"
)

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
        // System / vendor components (providers, shell helpers, webview) have no launcher entry and
        // are not real "apps" people recognize; drop the ones that have no label and no icon.
        return acc.entries
            .mapNotNull { (pkg, ms) ->
                val info = try {
                    pm.getApplicationInfo(pkg, 0)
                } catch (e: Exception) {
                    null
                }
                val resolved = try {
                    if (info != null) pm.getApplicationLabel(info).toString().trim() else ""
                } catch (e: Exception) {
                    ""
                }
                val alias = APP_ALIASES[pkg]
                val label = when {
                    alias != null && (resolved.isBlank() || resolved == alias || looksLikePkg(resolved, pkg)) -> alias
                    resolved.isNotBlank() && !looksLikePkg(resolved, pkg) -> resolved
                    alias != null -> alias
                    else -> friendlyFromPkg(pkg)
                }
                val icon = try {
                    if (info != null) loadIcon(pm.getApplicationIcon(info)) else null
                } catch (e: Exception) {
                    null
                }
                // Only keep real launchable apps (plus aliased system surfaces such as the
                // launcher). Internal components (webview, providers, shell helpers) have no
                // launcher entry and would only add noise like "web".
                if (alias == null && !isLaunchable(pm, pkg)) return@mapNotNull null
                AppUsage(pkg, label, ms, icon)
            }
            .filter { it.label.isNotBlank() && it.ms > 0L }
            .sortedByDescending { it.ms }
            .take(limit)
    }

    private fun isLaunchable(pm: PackageManager, pkg: String): Boolean = try {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg)
        pm.queryIntentActivities(intent, 0).isNotEmpty()
    } catch (e: Exception) {
        false
    }

    private fun looksLikePkg(label: String, pkg: String): Boolean {
        val l = label.trim()
        if (l.isBlank()) return true
        if (l == pkg) return true
        if (l.equals(pkg.substringAfterLast('.'), ignoreCase = true)) return true
        return l.contains('.') && !l.contains(' ') && l == l.lowercase()
    }

    private fun friendlyFromPkg(pkg: String): String {
        APP_ALIASES[pkg]?.let { return it }
        val tail = pkg.substringAfterLast('.')
        return tail.replaceFirstChar { it.uppercase() }
    }

    private fun loadIcon(d: Drawable): ImageBitmap? = try {
        // toBitmap handles AdaptiveIconDrawable / VectorDrawable / BitmapDrawable uniformly.
        d.toBitmap(96, 96).asImageBitmap()
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }
}
