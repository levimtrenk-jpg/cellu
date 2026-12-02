package app.cellu.data

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import java.time.LocalDate
import java.time.ZoneId

/** Time estimates from the user's own measured samples. Returns null until there is enough real data. */
object Estimate {
    private const val HOUR = Drain.HOUR

    /** Average %/hour while unplugged over the last 14 days; needs 6 measured hours. */
    fun drainRate(samples: List<Sample>, now: Long): Double? {
        val s = Drain.discharge(samples, now - 14 * Drain.DAY, now)
        return if (s.hours >= 6 && s.percent > 0) s.perHour else null
    }

    fun msLeft(level: Int, rate: Double?): Long? = rate?.let { (level / it * HOUR).toLong() }

    /** Charging sessions as %/hour, oldest first. A session needs 30 minutes and a gain. */
    fun chargeSessions(samples: List<Sample>): List<Double> {
        val out = ArrayList<Double>(); var start: Sample? = null; var last: Sample? = null
        fun close() { val a = start; val b = last
            if (a != null && b != null && b.time - a.time >= 30 * 60_000L && b.level > a.level) out += (b.level - a.level) / ((b.time - a.time) / HOUR.toDouble()) }
        for (x in samples.sortedBy { it.time }) {
            val l = last; val on = x.charging && x.level < 80
            if (on && (l == null || x.time - l.time <= 2 * HOUR)) { if (start == null) start = x; last = x }
            else { close(); start = if (on) x else null; last = start }
        }
        close(); return out
    }

    /** True when the session running now charges at less than half the user's usual speed. Needs 3 earlier sessions. */
    fun slowCharge(samples: List<Sample>): Boolean {
        val all = chargeSessions(samples)
        if (all.size < 4 || samples.lastOrNull()?.charging != true) return false
        val now = all.last(); val past = all.dropLast(1).sorted()
        return now < past[past.size / 2] * 0.5
    }

    /** Time to full: the system's own figure on Android 9+, otherwise the user's measured charge speed. */
    fun msToFull(ctx: Context, level: Int, samples: List<Sample>): Long? {
        if (Build.VERSION.SDK_INT >= 28) {
            val v = (ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager).computeChargeTimeRemaining()
            if (v > 0) return v
        }
        val past = chargeSessions(samples).sorted(); if (past.isEmpty()) return null
        return ((100 - level) / past[past.size / 2] * HOUR).toLong()
    }

    /** %/hour lost during each night (23:00–07:00) with at least 4 measured hours, oldest first; the last one is last night. */
    fun nights(samples: List<Sample>, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<Double> =
        (13 downTo 1).mapNotNull { d ->
            val from = today.minusDays(d.toLong()).atTime(23, 0).atZone(zone).toInstant().toEpochMilli()
            val s = Drain.discharge(samples, from, from + 8 * HOUR)
            if (s.hours >= 4) s.perHour else null
        }

    /** Last night lost more than twice the usual rate (needs 3 earlier nights and at least 5%). */
    fun nightSpike(samples: List<Sample>, today: LocalDate): Boolean {
        val zone = ZoneId.systemDefault()
        val from = today.minusDays(1).atTime(23, 0).atZone(zone).toInstant().toEpochMilli()
        val last = Drain.discharge(samples, from, from + 8 * HOUR)
        if (last.hours < 4 || last.percent < 5) return false
        val past = nights(samples, today.minusDays(1), zone).sorted()
        return past.size >= 3 && last.perHour > past[past.size / 2] * 2
    }

    /** "6:20" style hours:minutes. */
    fun hm(ms: Long): String { val m = (ms / 60_000).coerceAtLeast(0); return "%d:%02d".format(m / 60, m % 60) }
}
