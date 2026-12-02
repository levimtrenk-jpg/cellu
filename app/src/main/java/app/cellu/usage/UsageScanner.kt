package app.cellu.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import app.cellu.data.AppUsage

object UsageScanner {
    private const val FG_START = 1      // activity resumed
    private const val FG_STOP = 2       // activity paused
    private const val SVC_START = 19    // foreground service start
    private const val SVC_STOP = 20     // foreground service stop

    fun hasAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29)
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        else @Suppress("DEPRECATION") ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Foreground and foreground-service time per app over the last 24 hours. */
    fun scan(ctx: Context, windowMs: Long = 24 * 3600_000L, since: (String) -> Long = { 0L }): List<AppUsage> {
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val events = usm.queryEvents(end - windowMs, end)
        val e = UsageEvents.Event()
        val fgOpen = HashMap<String, Long>(); val svcOpen = HashMap<String, Long>()
        val fg = HashMap<String, Long>(); val svc = HashMap<String, Long>()
        fun close(open: HashMap<String, Long>, acc: HashMap<String, Long>, pkg: String, t: Long) {
            val s = open.remove(pkg) ?: return
            if (t > s) acc[pkg] = (acc[pkg] ?: 0L) + (t - s)
        }
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            val pkg = e.packageName ?: continue
            if (e.timeStamp < since(pkg)) continue
            when (e.eventType) {
                FG_START -> fgOpen.putIfAbsent(pkg, e.timeStamp)
                FG_STOP -> close(fgOpen, fg, pkg, e.timeStamp)
                SVC_START -> svcOpen.putIfAbsent(pkg, e.timeStamp)
                SVC_STOP -> close(svcOpen, svc, pkg, e.timeStamp)
            }
        }
        fgOpen.keys.toList().forEach { close(fgOpen, fg, it, end) }
        svcOpen.keys.toList().forEach { close(svcOpen, svc, it, end) }
        val pm = ctx.packageManager
        return (fg.keys + svc.keys).filter { it != ctx.packageName }.map { pkg ->
            val label = try { pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString() } catch (_: PackageManager.NameNotFoundException) { pkg }
            val ago = runCatching { ((end - pm.getPackageInfo(pkg, 0).firstInstallTime) / 86_400_000L).toInt() }.getOrNull()?.takeIf { it in 0..14 }
            AppUsage(pkg, label, fg[pkg] ?: 0L, svc[pkg] ?: 0L, ago)
        }.sortedByDescending { it.foregroundMs + it.serviceMs }
    }
}
