package app.cellu.usage

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build

/** Real, readable signals that an app can no longer run in the background: restricted by the user, or force-stopped. */
object Quiet {
    private const val FLAG_STOPPED = 0x00200000
    private val OPS = listOf("android:run_any_in_background", "android:run_in_background")

    fun isStopped(ctx: Context, pkg: String): Boolean =
        runCatching { (ctx.packageManager.getApplicationInfo(pkg, 0).flags and FLAG_STOPPED) != 0 }.getOrDefault(false)

    fun isRestricted(ctx: Context, pkg: String): Boolean = runCatching {
        val uid = ctx.packageManager.getApplicationInfo(pkg, 0).uid
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        OPS.any { op ->
            val mode = if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(op, uid, pkg)
            else @Suppress("DEPRECATION") ops.checkOpNoThrow(op, uid, pkg)
            mode == AppOpsManager.MODE_IGNORED || mode == AppOpsManager.MODE_ERRORED
        }
    }.getOrDefault(false)

    fun isQuiet(ctx: Context, pkg: String) = isRestricted(ctx, pkg) || isStopped(ctx, pkg)
}
