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

    /** The 15-minute worker exists only while a feature that needs it is on. */
    fun sync(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        if (Store.nightSaver(ctx) || Store.chargeAlert(ctx))
            wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<TickWorker>(15, TimeUnit.MINUTES).build())
        else wm.cancelUniqueWork(WORK)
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
        if (Store.nightSaver(ctx)) Tick.nightTick(ctx)
        runCatching { CelluWidget.refresh(ctx) }
        return Result.success()
    }
}
