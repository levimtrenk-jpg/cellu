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
import app.cellu.data.Estimate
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
        armChargeStart(ctx)
        runCatching { StatusBar.update(ctx) }
    }

    /** One-shot job the system runs the moment a charger is plugged in, so the status icon switches to time-to-full without polling. */
    fun armChargeStart(ctx: Context) {
        val req = androidx.work.OneTimeWorkRequestBuilder<ChargeStartWorker>().setConstraints(androidx.work.Constraints.Builder().setRequiresCharging(true).build()).build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("cellu-charge", androidx.work.ExistingWorkPolicy.KEEP, req)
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
        val l = app.cellu.data.Lang.wrap(ctx)
        val log = Store.log(ctx)
        if (Store.chargeAlert(ctx)) {
            if (b.charging && b.levelPercent >= 100) {
                if (!Store.fullNotified(ctx)) { Guard.notify(ctx, 4, l.getString(R.string.notif_full_title), l.getString(R.string.notif_full_body)); Store.setFullNotified(ctx, true) }
            } else if (!b.charging) Store.setFullNotified(ctx, false)
            if (b.charging && Estimate.slowCharge(log)) {
                if (!Store.slowNotified(ctx)) { Guard.notify(ctx, 5, l.getString(R.string.notif_slow_title), l.getString(R.string.notif_slow_body)); Store.setSlowNotified(ctx, true) }
            } else if (!b.charging) Store.setSlowNotified(ctx, false)
        }
        morning(ctx, b, log)
        if (!b.charging) Tick.armChargeStart(ctx)
        runCatching { StatusBar.update(ctx) }
        if (Store.nightSaver(ctx)) Tick.nightTick(ctx)
        runCatching { CelluWidget.refresh(ctx) }
        return Result.success()
    }

    /** Once a morning (07–11): warn only if the day will not last, or if last night drained far more than usual. */
    private fun morning(ctx: Context, b: app.cellu.data.BatteryState, log: List<app.cellu.data.Sample>) {
        if (!Store.guardEnabled(ctx)) return
        val now = java.time.LocalDateTime.now()
        val today = now.toLocalDate()
        if (now.hour !in 7..10 || Store.morningDay(ctx) == today.toEpochDay()) return
        Store.setMorningDay(ctx, today.toEpochDay())
        val l = app.cellu.data.Lang.wrap(ctx)
        if (Estimate.nightSpike(log, today)) Guard.notify(ctx, 7, l.getString(R.string.notif_night_title), l.getString(R.string.notif_night_body))
        if (b.charging) return
        val left = Estimate.msLeft(b.levelPercent, Estimate.drainRate(log, System.currentTimeMillis())) ?: return
        val untilNight = java.time.Duration.between(now, today.atTime(23, 0)).toMillis()
        if (left < untilNight) Guard.notify(ctx, 6, l.getString(R.string.notif_day_title), l.getString(R.string.notif_day_body, Estimate.hm(left)))
    }
}

class ChargeStartWorker(c: Context, p: WorkerParameters) : Worker(c, p) {
    override fun doWork(): Result {
        runCatching { StatusBar.update(applicationContext) }
        runCatching { CelluWidget.refresh(applicationContext) }
        return Result.success()
    }
}
