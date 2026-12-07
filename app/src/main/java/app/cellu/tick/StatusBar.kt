package app.cellu.tick

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import app.cellu.MainActivity
import app.cellu.R
import app.cellu.data.BatteryReader
import app.cellu.data.Estimate
import app.cellu.data.Lang
import app.cellu.data.Store
import app.cellu.guard.Guard

/**
 * Optional silent notification whose status-bar icon shows hours left (or time to full).
 * It is redrawn only by the existing 15-minute worker and when the app opens; the countdown
 * text inside the notification is drawn by the system clock, so it costs no wake-ups.
 */
object StatusBar {
    private const val CHANNEL = "status"
    const val ID = 10

    fun update(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!Store.statusBar(ctx) || !Guard.notificationsAllowed(ctx)) { nm.cancel(ID); return }
        val l = Lang.wrap(ctx)
        val b = BatteryReader.read(ctx)
        val samples = Store.log(ctx)
        val now = System.currentTimeMillis()
        val ms = if (b.charging) Estimate.msToFull(ctx, b.levelPercent, samples) else Estimate.left(ctx, b.levelPercent, samples, now)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, l.getString(R.string.status_channel), NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        val icon = if (ms == null) "${b.levelPercent}%" else if (ms < 3_600_000L) "${ms / 60_000}" + l.getString(R.string.unit_min) else "${(ms + 1_800_000L) / 3_600_000L}" + l.getString(R.string.unit_hour)
        val title = when {
            ms == null -> "${b.levelPercent}% · " + l.getString(R.string.est_learning)
            b.charging -> l.getString(R.string.est_full, Estimate.words(l, ms))
            else -> l.getString(R.string.est_left, Estimate.words(l, ms))
        }
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(IconCompat.createWithBitmap(draw(icon)))
            .setContentTitle(title)
            .setContentText(detail(l, b.levelPercent, b.charging, Estimate.ratePct(ctx, b.levelPercent, samples, now)))
            .setOngoing(true).setSilent(true).setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(open)
            .apply { if (ms != null) setWhen(now + ms).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true) }
            .build()
        nm.notify(ID, n)
    }

    private fun detail(l: Context, level: Int, charging: Boolean, rate: Double?): String =
        if (!charging && rate != null) l.getString(R.string.bar_rate, level, "%.1f".format(rate)) else "$level%"

    private fun draw(text: String): Bitmap {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        p.textSize = when (text.length) { 1, 2 -> 72f; 3 -> 54f; else -> 42f }
        val y = size / 2f - (p.descent() + p.ascent()) / 2f
        Canvas(bmp).drawText(text, size / 2f, y, p)
        return bmp
    }
}
