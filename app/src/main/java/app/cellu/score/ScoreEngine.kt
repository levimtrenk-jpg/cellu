package app.cellu.score

import app.cellu.data.AppUsage
import app.cellu.data.FixKind
import app.cellu.data.Issue
import app.cellu.data.IssueId

data class Inputs(
    val tempC: Float,
    val healthOk: Boolean,
    val timeoutMs: Int,
    val brightnessPct: Int,
    val autoBrightness: Boolean,
    val nfc: Boolean,
    val bluetooth: Boolean,
    val location: Boolean,
    /** Apps with long foreground-service time; null when usage access is not granted. */
    val heavyApps: List<AppUsage>?,
    /** Battery under 30 %, not charging and battery saver off. */
    val lowNoSaver: Boolean = false,
)

/** Pure function: same inputs, same score. 100 minus capped penalties per group. */
object ScoreEngine {
    const val HEAVY_SERVICE_MS = 2 * 3600_000L

    fun issues(i: Inputs): List<Issue> {
        val apps = capped(
            (i.heavyApps ?: emptyList()).filter { it.serviceMs >= HEAVY_SERVICE_MS }.take(3).map {
                Issue(IssueId.BACKGROUND_APP, 10, FixKind.OPEN_APP, param = it.label, pkg = it.pkg, durationMs = it.serviceMs)
            }, 30)
        val screen = capped(buildList {
            if (i.timeoutMs > 60_000) add(Issue(IssueId.SCREEN_TIMEOUT, if (i.timeoutMs > 120_000) 15 else 10, FixKind.WRITE_TIMEOUT, durationMs = i.timeoutMs.toLong()))
            if (!i.autoBrightness && i.brightnessPct > 70) add(Issue(IssueId.BRIGHTNESS, 10, FixKind.WRITE_BRIGHTNESS, param = i.brightnessPct.toString()))
        }, 25)
        val heat = capped(buildList {
            val p = when { i.tempC >= 45f -> 20; i.tempC >= 40f -> 12; i.tempC >= 38f -> 5; else -> 0 }
            if (p > 0) add(Issue(IssueId.HEAT, p, FixKind.NONE, param = "%.1f".format(i.tempC)))
        }, 20)
        val connections = capped(buildList {
            if (i.nfc) add(Issue(IssueId.NFC, 3, FixKind.OPEN_NFC))
            if (i.bluetooth) add(Issue(IssueId.BLUETOOTH, 3, FixKind.OPEN_BLUETOOTH))
            if (i.location) add(Issue(IssueId.LOCATION, 4, FixKind.OPEN_LOCATION))
        }, 15)
        val saver = if (i.lowNoSaver) listOf(Issue(IssueId.BATTERY_SAVER, 4, FixKind.OPEN_SAVER)) else emptyList()
        val health = if (!i.healthOk) listOf(Issue(IssueId.HEALTH, 10, FixKind.NONE)) else emptyList()
        return (apps + screen + heat + connections + health + saver).sortedByDescending { it.penalty }
    }

    fun score(issues: List<Issue>): Int = (100 - issues.sumOf { it.penalty }).coerceIn(0, 100)

    private fun capped(list: List<Issue>, cap: Int): List<Issue> {
        var left = cap
        return list.map { val p = minOf(it.penalty, left); left -= p; it.copy(penalty = p) }.filter { it.penalty > 0 }
    }
}
