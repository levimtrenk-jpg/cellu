package app.cellu.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.os.Build
import android.widget.RemoteViews
import app.cellu.MainActivity
import app.cellu.R
import app.cellu.coach.ScanStore
import app.cellu.data.BatteryReader
import app.cellu.data.Scan
import app.cellu.score.scoreLabelRes
import kotlin.concurrent.thread

class CelluWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        thread { try { update(context, manager, ids) } finally { pending.finish() } }
    }

    companion object {
        fun update(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
            val r = runCatching { Scan.run(ctx) }.getOrNull()
            val rv = RemoteViews(ctx.packageName, R.layout.widget_cellu)
            rv.setTextViewText(R.id.w_score, r?.score?.toString() ?: "–")
            rv.setTextViewText(R.id.w_label, if (r != null) app.cellu.data.Lang.wrap(ctx).getString(scoreLabelRes(r.score)) else app.cellu.data.Lang.wrap(ctx).getString(R.string.scanning))
            val b = BatteryReader.read(ctx)
            val left = left(ctx, b)
            rv.setTextViewText(R.id.w_battery, "${b.levelPercent}%" + (left?.let { " · $it" } ?: ""))
            val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            rv.setOnClickPendingIntent(R.id.w_root, open)
            ids.forEach { mgr.updateAppWidget(it, rv) }
        }

        /** "6:20" left, or "↑1:05" to full; null until enough data. */
        fun left(ctx: Context, b: app.cellu.data.BatteryState): String? {
            val log = app.cellu.data.Store.log(ctx)
            return if (b.charging) app.cellu.data.Estimate.msToFull(ctx, b.levelPercent, log)?.let { "↑" + app.cellu.data.Estimate.hm(it) }
            else app.cellu.data.Estimate.msLeft(b.levelPercent, app.cellu.data.Estimate.drainRate(log, System.currentTimeMillis()))?.let { app.cellu.data.Estimate.hm(it) }
        }

        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, CelluWidget::class.java))
            if (ids.isNotEmpty()) update(ctx, mgr, ids)
        }
    }
}

class CelluTile : TileService() {
    override fun onStartListening() {
        val t = qsTile ?: return
        t.label = "Cellu"
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = BatteryReader.read(this).let { b -> CelluWidget.left(this, b) ?: "${b.levelPercent}%" }
        t.state = Tile.STATE_ACTIVE
        t.updateTile()
    }

    @Suppress("DEPRECATION")
    override fun onClick() {
        val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE))
        else startActivityAndCollapse(i)
    }
}
