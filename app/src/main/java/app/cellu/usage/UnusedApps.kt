package app.cellu.usage

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo

data class UnusedApp(val pkg: String, val label: String, val daysSince: Int?)

object UnusedApps {
    /** Apps the user installed and has not opened for [days] days. daysSince is null when never opened in the last 90 days. */
    fun find(ctx: Context, days: Int = 30, max: Int = 8): List<UnusedApp> {
        val now = System.currentTimeMillis()
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val last = HashMap<String, Long>()
        usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST, now - 90L * 86_400_000L, now).forEach {
            if (it.lastTimeUsed > (last[it.packageName] ?: 0L)) last[it.packageName] = it.lastTimeUsed
        }
        val pm = ctx.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(launcher, 0).mapNotNull { ri ->
            val pkg = ri.activityInfo.packageName
            val info = ri.activityInfo.applicationInfo
            if (pkg == ctx.packageName || info.flags and ApplicationInfo.FLAG_SYSTEM != 0) return@mapNotNull null
            val installedAgo = runCatching { (now - pm.getPackageInfo(pkg, 0).firstInstallTime) / 86_400_000L }.getOrDefault(0L)
            if (installedAgo < days) return@mapNotNull null
            val used = last[pkg] ?: 0L
            val since = if (used > 0L) ((now - used) / 86_400_000L).toInt() else null
            if (since != null && since < days) null else UnusedApp(pkg, ri.loadLabel(pm).toString(), since)
        }.distinctBy { it.pkg }.sortedByDescending { it.daysSince ?: Int.MAX_VALUE }.take(max)
    }

    /** Installed apps the user (or the app) exempted from Android's battery optimisation, so they may run in the background without limits. */
    fun unrestricted(ctx: Context, max: Int = 8): List<UnusedApp> {
        val pm = ctx.packageManager
        val power = ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(launcher, 0).mapNotNull { ri ->
            val pkg = ri.activityInfo.packageName
            if (pkg == ctx.packageName || ri.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0) return@mapNotNull null
            if (runCatching { power.isIgnoringBatteryOptimizations(pkg) }.getOrDefault(false)) UnusedApp(pkg, ri.loadLabel(pm).toString(), null) else null
        }.distinctBy { it.pkg }.sortedBy { it.label }.take(max)
    }
}
