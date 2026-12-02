package app.cellu.data

/** Pure maths over measured battery samples. Only real samples are used; nothing is interpolated or invented. */
object Drain {
    const val HOUR = 3600_000L
    const val DAY = 24 * HOUR
    private const val MAX_GAP = 2 * HOUR

    data class Stat(val percent: Int, val hours: Double) {
        val perHour: Double get() = if (hours > 0) percent / hours else 0.0
    }

    /** Sum of drops between consecutive unplugged samples inside [from, to]. Gaps over 2 h and charging spans are skipped. */
    fun discharge(samples: List<Sample>, from: Long, to: Long): Stat {
        val s = samples.filter { it.time in from..to }.sortedBy { it.time }
        var pct = 0; var ms = 0L
        for (k in 1 until s.size) {
            val a = s[k - 1]; val b = s[k]
            if (a.charging || b.charging || b.time - a.time > MAX_GAP || b.level > a.level) continue
            pct += a.level - b.level; ms += b.time - a.time
        }
        return Stat(pct, ms / HOUR.toDouble())
    }

    /** Average %/hour while unplugged, before and after the first fix. Null until 3 days of each exist. */
    fun beforeAfter(samples: List<Sample>, fixAt: Long?, now: Long): Pair<Stat, Stat>? {
        if (fixAt == null || samples.isEmpty()) return null
        val first = samples.minOf { it.time }
        if (fixAt - first < 3 * DAY || now - fixAt < 3 * DAY) return null
        val before = discharge(samples, fixAt - 7 * DAY, fixAt)
        val after = discharge(samples, fixAt, now)
        if (before.hours < 6 || after.hours < 6) return null
        return before to after
    }

    fun encode(list: List<Sample>) = list.joinToString(";") { "${it.time},${it.level},${if (it.charging) 1 else 0}" }
    fun decode(raw: String?): List<Sample> = raw?.split(";")?.mapNotNull { e ->
        e.split(",").takeIf { it.size == 3 }?.let { runCatching { Sample(it[0].toLong(), it[1].toInt(), it[2] == "1") }.getOrNull() }
    } ?: emptyList()
}
