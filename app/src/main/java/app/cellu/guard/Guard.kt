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
            .setContentTitle(title).setContentText(body).setAutoCancel(true)
            .setContentIntent(android.app.PendingIntent.getActivity(ctx, id, android.content.Intent(ctx, app.cellu.MainActivity::class.java).putExtra("tab", if (id == 8) 1 else 0), android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT))
            .build())
    }
}

class GuardWorker(c: Context, p: WorkerParameters) : Worker(c, p) {
    override fun doWork(): Result {
        val ctx = applicationContext
        if (!Store.guardEnabled(ctx)) return Result.success()
        val b = BatteryReader.read(ctx)
        val now = System.currentTimeMillis()
        // Heat is checked every 15 minutes by TickWorker (its own toggle), not here.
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
        // Score check rides on this existing hourly wake-up: no extra wake-ups, only a few reads of settings and usage stats.
        runCatching {
            val r = app.cellu.data.Scan.run(ctx)
            if (r.score < 80 && !Store.scoreNotified(ctx)) {
                val l = app.cellu.data.Lang.wrap(ctx)
                Guard.notify(ctx, 8, l.getString(R.string.notif_score_title, r.score), l.getString(R.string.notif_score_body, r.issues.size))
                Store.setScoreNotified(ctx, true)
            } else if (r.score >= 85) Store.setScoreNotified(ctx, false)
        }
        return Result.success()
    }
}
