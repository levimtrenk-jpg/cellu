package app.cellu.tick

import android.content.Context
import android.provider.Settings
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import app.cellu.R
import app.cellu.data.BatteryReader
import app.cellu.data.Store
import app.cellu.guard.Guard
import app.cellu.widget.CelluWidget
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object Tick {
    private const val WORK = "cellu-tick"
    const val NIGHT_TIMEOUT_MS = 15_000
    private const val K_NIGHT_PREV = "night_timeout"

    /** The 15-minute worker records the battery level for the drain report, so it always runs. It reads one number: no screen, no network. */
    fun sync(ctx: Context) {
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<TickWorker>(15, TimeUnit.MINUTES).build())
    }

    fun isNight(t: LocalTime = LocalTime.now()) = t.hour >= 23 || t.hour < 7

    /** Night saver: 23:00 to 07:00 a short screen timeout, restored in the morning. */
    fun nightTick(ctx: Context, night: Boolean = isNight()) {
        if (!Settings.System.canWrite(ctx)) return
        val cr = ctx.contentResolver
        val applied = Store.nightApplied(ctx)
        if (night && !applied) {
            Store.savePrev(ctx, K_NIGHT_PREV, Settings.System.getInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 30_000))
            Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, NIGHT_TIMEOUT_MS)
            Store.setNightApplied(ctx, true)
        } else if (!night && applied) {
            Store.prev(ctx, K_NIGHT_PREV)?.let { Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, it) }
            Store.setNightApplied(ctx, false)
        }
    }
}

class TickWorker(c: Context, p: WorkerParameters) : Worker(c, p) {
    override fun doWork(): Result {
        val ctx = applicationContext
        val b = BatteryReader.read(ctx)
        if (Store.chargeAlert(ctx)) {
            if (b.charging && b.levelPercent >= 80) {
                if (!Store.chargeNotified(ctx)) {
                    Guard.notify(ctx, 3, app.cellu.data.Lang.wrap(ctx).getString(R.string.notif_charge_title), app.cellu.data.Lang.wrap(ctx).getString(R.string.notif_charge_body))
                    Store.setChargeNotified(ctx, true)
                }
            } else if (!b.charging) Store.setChargeNotified(ctx, false)
        }
        Store.appendLog(ctx, app.cellu.data.Sample(System.currentTimeMillis(), b.levelPercent, b.charging))
        if (Store.heatAlert(ctx)) {
            if (b.temperatureC >= 42f && !Store.heatNotified(ctx)) {
                val l = app.cellu.data.Lang.wrap(ctx)
                Guard.notify(ctx, 1, l.getString(R.string.notif_heat_title), l.getString(R.string.notif_heat_body, "%.1f".format(b.temperatureC)))
                Store.setHeatNotified(ctx, true)
            } else if (b.temperatureC < 38f) Store.setHeatNotified(ctx, false)
        }
        if (Store.nightSaver(ctx)) Tick.nightTick(ctx)
        runCatching { CelluWidget.refresh(ctx) }
        return Result.success()
    }
}
