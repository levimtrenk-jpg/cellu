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

    /** %/hour over the last 3 unplugged hours (needs 1 measured hour and a 2% drop): reacts to how the phone is used now. */
    fun recentRate(samples: List<Sample>, now: Long): Double? {
        val s = Drain.discharge(samples, now - 3 * HOUR, now)
        return if (s.hours >= 1 && s.percent >= 2) s.perHour else null
    }

    /** Live reading from the battery chip: (current µA, charge now µAh, implied full capacity µAh). Null when the device reports nothing sane. */
    private fun chip(ctx: Context, level: Int): Triple<Long, Long, Long>? {
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        var cur = kotlin.math.abs(bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW))
        var cc = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        if (cur == 0L || cur == Long.MIN_VALUE || cc <= 0L || cc == Long.MIN_VALUE || level <= 0) return null
        if (cur < 5_000) cur *= 1000          // some phones report mA instead of µA
        if (cc < 100_000) cc *= 1000          // and mAh instead of µAh
        val cap = cc * 100 / level            // implied full capacity, µAh
        if (cap !in 1_000_000..15_000_000 || cur !in 10_000..6_000_000) return null
        return Triple(cur, cc, cap)
    }

    /** µAh/hour: last 3 hours (needs 30 min and 15 mAh) blended 60/40 with 14 days (needs 3 h and 100 mAh). Null until measured. */
    fun uahRate(samples: List<Sample>, now: Long): Double? {
        val a = Drain.dischargeUah(samples, now - 3 * HOUR, now).let { if (it.hours >= 0.5 && it.uah >= 15_000) it.uah / it.hours else null }
        val b = Drain.dischargeUah(samples, now - 14 * Drain.DAY, now).let { if (it.hours >= 3 && it.uah >= 100_000) it.uah / it.hours else null }
        return if (a != null && b != null) 0.6 * a + 0.4 * b else a ?: b
    }

    /** Time left in ms from remaining µAh (minus the last 1% the phone never reaches) and a µAh/hour rate. */
    fun uahLeftMs(remainingUah: Long, level: Int, uahPerHour: Double): Long? {
        if (level <= 0 || uahPerHour <= 0) return null
        val reserve = remainingUah / level
        return ((remainingUah - reserve).coerceAtLeast(0) / uahPerHour * HOUR).toLong()
    }

    /** %/hour for display, from the same source the time uses. */
    fun ratePct(ctx: Context, level: Int, samples: List<Sample>, now: Long): Double? {
        val ur = uahRate(samples, now); val cnt = BatteryReader.chargeUah(ctx)
        if (ur != null && cnt != null && level > 0) return ur / (cnt * 100.0 / level) * 100
        return rate(samples, now)
    }

    /** The %/hour used for the estimate: the last 3 hours blended with the 14-day average, whichever exist. */
    fun rate(samples: List<Sample>, now: Long): Double? {
        val r = recentRate(samples, now); val l = drainRate(samples, now)
        return if (r != null && l != null) (r + l) / 2 else r ?: l
    }

    /** "3 שעות ו-6 דק׳" style text. */
    fun words(ctx: Context, ms: Long): String {
        val m = (ms / 60_000).coerceAtLeast(0)
        return if (m < 60) ctx.getString(app.cellu.R.string.dur_m, m.toInt()) else ctx.getString(app.cellu.R.string.dur_h_m, (m / 60).toInt(), (m % 60).toInt())
    }

    /** Instant figure from the battery chip: remaining charge / current draw. Null when the device reports nothing sane. */
    fun instantMs(ctx: Context, level: Int): Long? = chip(ctx, level)?.let { (cur, cc, _) -> (cc.toDouble() / cur * HOUR).toLong() }

    /** Time to 100% when charging at [ratePctPerHour]: full speed up to 80%, then half speed for the last 20% (charging tapers off). */
    fun taperToFullMs(level: Int, ratePctPerHour: Double): Long {
        if (ratePctPerHour <= 0 || level >= 100) return 0
        val fast = (80 - level).coerceIn(0, 100 - level)
        val slow = 100 - maxOf(level, 80)
        return ((fast / ratePctPerHour + slow / (ratePctPerHour * 0.5)) * HOUR).toLong()
    }

    /** "If you keep going like right now": remaining charge over the average of 4 current readings taken over ~0.75 s. Blocking; call off the main thread. */
    fun nowMs(ctx: Context, level: Int): Long? {
        val reads = ArrayList<Triple<Long, Long, Long>>()
        repeat(4) { i -> if (i > 0) Thread.sleep(250); chip(ctx, level)?.let { reads += it } }
        if (reads.size < 3) return null
        val avg = reads.map { it.first }.average()
        return uahLeftMs(reads.last().second, level, avg)
    }

    private fun chipToFull(ctx: Context, level: Int): Long? = chip(ctx, level)?.let { (cur, _, cap) -> taperToFullMs(level, cur.toDouble() / cap * 100) }

    /**
     * Time left, available from the first second: blends the last 3 hours with the 14-day average when both exist,
     * otherwise uses whichever exists, otherwise the live current draw. The last 1% is not counted (phones shut down there).
     */
    fun left(ctx: Context, level: Int, samples: List<Sample>, now: Long): Long? {
        val usable = (level - 1).coerceAtLeast(0)
        val ur = uahRate(samples, now); val cnt = BatteryReader.chargeUah(ctx)
        if (ur != null && cnt != null) uahLeftMs(cnt, level, ur)?.let { return it }
        val rate = rate(samples, now)
        if (rate != null) return msLeft(usable, rate)
        return instantMs(ctx, level)?.let { it * usable / level.coerceAtLeast(1) }
    }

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

    /** Time to full: the system's own figure on Android 9+, else the live charge current with taper, else the user's past charge speed. */
    fun msToFull(ctx: Context, level: Int, samples: List<Sample>): Long? {
        if (Build.VERSION.SDK_INT >= 28) {
            val v = (ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager).computeChargeTimeRemaining()
            if (v > 0) return v
        }
        chipToFull(ctx, level)?.let { return it }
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

    /** Battery health %: median of up to 7 daily capacity readings over the factory capacity. Null unless 3 readings and a sane result. */
    fun health(design: Int?, history: List<DayScore>): Int? {
        if (design == null || design <= 0) return null
        val caps = history.mapNotNull { it.capacityMah }.takeLast(7).sorted()
        if (caps.size < 3) return null
        val pct = caps[caps.size / 2] * 100 / design
        return if (pct in 30..115) pct.coerceAtMost(100) else null
    }

    /** Time until 80%: the user's measured charge speed (sessions below 80%), else the system's time-to-full scaled down. */
    fun msTo80(ctx: Context, level: Int, samples: List<Sample>): Long? {
        if (level >= 80) return null
        chip(ctx, level)?.let { (cur, _, cap) -> return ((80 - level) / (cur.toDouble() / cap * 100) * HOUR).toLong() }
        val past = chargeSessions(samples).sorted()
        if (past.isNotEmpty()) return ((80 - level) / past[past.size / 2] * HOUR).toLong()
        return msToFull(ctx, level, samples)?.let { it * (80 - level) / (100 - level).coerceAtLeast(1) }
    }
}
