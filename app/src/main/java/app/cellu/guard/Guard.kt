package app.cellu.guard

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import app.cellu.R
import app.cellu.data.BatteryReader
import app.cellu.data.Sample
import app.cellu.data.Store
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

object Guard {
    private const val WORK = "cellu-guard"
    private const val CHANNEL = "guard"

    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<GuardWorker>(1, TimeUnit.HOURS).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun cancel(ctx: Context) { WorkManager.getInstance(ctx).cancelUniqueWork(WORK) }

    fun notificationsAllowed(ctx: Context) =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun notify(ctx: Context, id: Int, title: String, body: String) {
        if (!notificationsAllowed(ctx)) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, app.cellu.data.Lang.wrap(ctx).getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT))
        nm.notify(id, NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentText(body).setAutoCancel(true).build())
    }
}

class GuardWorker(c: Context, p: WorkerParameters) : Worker(c, p) {
    override fun doWork(): Result {
        val ctx = applicationContext
        if (!Store.guardEnabled(ctx)) return Result.success()
        val b = BatteryReader.read(ctx)
        val now = System.currentTimeMillis()
        if (b.temperatureC >= 42f && Store.cooldownOk(ctx, "heat", now)) {
            Guard.notify(ctx, 1, app.cellu.data.Lang.wrap(ctx).getString(R.string.notif_heat_title), app.cellu.data.Lang.wrap(ctx).getString(R.string.notif_heat_body, "%.1f".format(b.temperatureC)))
            Store.markCooldown(ctx, "heat", now)
        }
        val last = Store.lastSample(ctx)
        if (last != null && !b.charging && !last.charging) {
            val hours = (now - last.time) / 3_600_000f
            val drop = last.level - b.levelPercent
            if (hours in 0.75f..3f && drop / hours >= 12f && Store.cooldownOk(ctx, "drain", now)) {
                Guard.notify(ctx, 2, app.cellu.data.Lang.wrap(ctx).getString(R.string.notif_drain_title), app.cellu.data.Lang.wrap(ctx).getString(R.string.notif_drain_body, (drop / hours).roundToInt()))
                Store.markCooldown(ctx, "drain", now)
            }
        }
        Store.setLastSample(ctx, Sample(now, b.levelPercent, b.charging))
        return Result.success()
    }
}
