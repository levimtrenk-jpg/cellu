package app.cellu.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class DayScore(val day: Long, val score: Int, val capacityMah: Int?)
/** uah = charge left in the battery in µAh as the chip reports it; 0 when unknown. */
data class Sample(val time: Long, val level: Int, val charging: Boolean, val uah: Long = 0L)

/** Everything stays on the device in one private preferences file. */
object Store {
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("cellu", Context.MODE_PRIVATE)

    fun today(): Long = LocalDate.now().toEpochDay()

    fun history(c: Context): List<DayScore> {
        val raw = p(c).getString("history", null) ?: return emptyList()
        return runCatching {
            val a = JSONArray(raw)
            (0 until a.length()).map {
                val o = a.getJSONObject(it)
                DayScore(o.getLong("d"), o.getInt("s"), if (o.has("c")) o.getInt("c") else null)
            }
        }.getOrDefault(emptyList())
    }

    fun recordScan(c: Context, day: Long, score: Int, capacityMah: Int?) {
        val list = history(c).filter { it.day != day } + DayScore(day, score, capacityMah)
        val a = JSONArray()
        list.sortedBy { it.day }.takeLast(120).forEach {
            a.put(JSONObject().put("d", it.day).put("s", it.score).also { o -> it.capacityMah?.let { v -> o.put("c", v) } })
        }
        p(c).edit().putString("history", a.toString()).apply()
    }

    /** Consecutive days with a check-in, still alive if today has none yet but yesterday does. */
    fun streak(history: List<DayScore>, today: Long): Int {
        val days = history.map { it.day }.toSet()
        var d = if (today in days) today else today - 1
        var n = 0
        while (d in days) { n++; d-- }
        return n
    }

    fun guardEnabled(c: Context) = p(c).getBoolean("guard", true)
    fun setGuard(c: Context, v: Boolean) = p(c).edit().putBoolean("guard", v).apply()

    fun lastSample(c: Context): Sample? = p(c).getString("sample", null)?.split(",")?.takeIf { it.size == 3 }?.let {
        runCatching { Sample(it[0].toLong(), it[1].toInt(), it[2] == "1") }.getOrNull()
    }
    fun setLastSample(c: Context, s: Sample) = p(c).edit().putString("sample", "${s.time},${s.level},${if (s.charging) 1 else 0}").apply()

    fun cooldownOk(c: Context, key: String, now: Long, ms: Long = 3 * 3600_000L) = now - p(c).getLong("cd_$key", 0L) >= ms
    fun markCooldown(c: Context, key: String, now: Long) = p(c).edit().putLong("cd_$key", now).apply()

    fun savePrev(c: Context, key: String, value: Int) = p(c).edit().putInt("prev_$key", value).apply()
    fun prev(c: Context, key: String): Int? = p(c).takeIf { it.contains("prev_$key") }?.getInt("prev_$key", 0)

    private fun b(c: Context, k: String, d: Boolean) = p(c).getBoolean(k, d)
    private fun setB(c: Context, k: String, v: Boolean) = p(c).edit().putBoolean(k, v).apply()
    fun nightSaver(c: Context) = b(c, "night", false); fun setNight(c: Context, v: Boolean) = setB(c, "night", v)
    fun nightApplied(c: Context) = b(c, "night_applied", false); fun setNightApplied(c: Context, v: Boolean) = setB(c, "night_applied", v)
    fun chargeAlert(c: Context) = b(c, "charge_alert", false); fun setChargeAlert(c: Context, v: Boolean) = setB(c, "charge_alert", v)
    fun chargeNotified(c: Context) = b(c, "charge_notified", false); fun setChargeNotified(c: Context, v: Boolean) = setB(c, "charge_notified", v)
    fun updateCheck(c: Context) = b(c, "update_check", true); fun setUpdateCheck(c: Context, v: Boolean) = setB(c, "update_check", v)
    fun crashReports(c: Context) = b(c, "crash_reports", false); fun setCrashReports(c: Context, v: Boolean) = setB(c, "crash_reports", v)
    fun lastUpdateCheck(c: Context) = p(c).getLong("last_update_check", 0L); fun setLastUpdateCheck(c: Context, t: Long) = p(c).edit().putLong("last_update_check", t).apply()

    fun oled(c: Context) = b(c, "oled", false); fun setOled(c: Context, v: Boolean) = setB(c, "oled", v)
    fun handledAt(c: Context, pkg: String) = p(c).getLong("handled_$pkg", 0L)
    fun tipHidden(c: Context, k: String) = p(c).getBoolean("tip_$k", false)
    fun hideTip(c: Context, k: String) = p(c).edit().putBoolean("tip_$k", true).apply()
    fun markHandled(c: Context, pkg: String, t: Long) = p(c).edit().putLong("handled_$pkg", t).apply()
    fun pendingPkg(c: Context): String? = p(c).getString("pending_pkg", null)
    fun setPending(c: Context, pkg: String?) = p(c).edit().apply { if (pkg == null) remove("pending_pkg") else putString("pending_pkg", pkg) }.apply()
    fun lang(c: Context) = p(c).getString("lang", "system") ?: "system"
    fun setLang(c: Context, v: String) = p(c).edit().putString("lang", v).apply()

    fun log(c: Context): List<Sample> = Drain.decode(p(c).getString("log", null))
    /** Keeps 14 days; ignores a sample less than 5 minutes after the previous one. */
    fun appendLog(c: Context, s: Sample) {
        val list = log(c)
        if (list.isNotEmpty() && s.time - list.last().time < 5 * 60_000L) return
        val kept = (list + s).filter { s.time - it.time <= 14 * Drain.DAY }
        p(c).edit().putString("log", Drain.encode(kept)).apply()
    }
    fun firstFixAt(c: Context): Long? = p(c).getLong("first_fix", 0L).takeIf { it > 0 }
    fun markFirstFix(c: Context, t: Long) { if (firstFixAt(c) == null) p(c).edit().putLong("first_fix", t).apply() }
    fun heatAlert(c: Context) = b(c, "heat_alert", true); fun setHeatAlert(c: Context, v: Boolean) = setB(c, "heat_alert", v)
    fun heatNotified(c: Context) = b(c, "heat_notified", false); fun setHeatNotified(c: Context, v: Boolean) = setB(c, "heat_notified", v)

    fun statusBar(c: Context) = b(c, "status_bar", false); fun setStatusBar(c: Context, v: Boolean) = setB(c, "status_bar", v)
    fun fullNotified(c: Context) = b(c, "full_notified", false); fun setFullNotified(c: Context, v: Boolean) = setB(c, "full_notified", v)
    fun slowNotified(c: Context) = b(c, "slow_notified", false); fun setSlowNotified(c: Context, v: Boolean) = setB(c, "slow_notified", v)
    fun morningDay(c: Context) = p(c).getLong("morning_day", 0L); fun setMorningDay(c: Context, d: Long) = p(c).edit().putLong("morning_day", d).apply()

    fun scoreNotified(c: Context) = b(c, "score_notified", false); fun setScoreNotified(c: Context, v: Boolean) = setB(c, "score_notified", v)
    fun autoSaver(c: Context) = b(c, "auto_saver", false); fun setAutoSaver(c: Context, v: Boolean) = setB(c, "auto_saver", v)
    fun autoApplied(c: Context) = b(c, "auto_applied", false); fun setAutoApplied(c: Context, v: Boolean) = setB(c, "auto_applied", v)
    fun bedDay(c: Context) = p(c).getLong("bed_day", 0L); fun setBedDay(c: Context, d: Long) = p(c).edit().putLong("bed_day", d).apply()

    fun clearAll(c: Context) = p(c).edit().clear().apply()
}
