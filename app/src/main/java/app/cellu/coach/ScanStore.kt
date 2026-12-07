package app.cellu.coach

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.cellu.data.Issue
import app.cellu.data.ScanResult
import app.cellu.data.Store

/** Holds the latest scan and which issues were actually fixed (they disappeared on the next scan). */
object ScanStore {
    var result by mutableStateOf<ScanResult?>(null)
        private set
    val fixed = mutableStateListOf<Issue>()
    private var previous: List<Issue> = emptyList()

    fun update(ctx: Context, r: ScanResult) {
        val nowKeys = r.issues.map { it.key }.toSet()
        previous.filter { it.key !in nowKeys && fixed.none { f -> f.key == it.key } }.forEach { fixed.add(0, it) }
        fixed.removeAll { it.key in nowKeys }
        if (fixed.isNotEmpty()) Store.markFirstFix(ctx, System.currentTimeMillis())
        Store.appendLog(ctx, app.cellu.data.Sample(System.currentTimeMillis(), r.battery.levelPercent, r.battery.charging, app.cellu.data.BatteryReader.chargeUah(ctx) ?: 0L))
        previous = r.issues
        result = r
        Store.recordScan(ctx, Store.today(), r.score, r.capacityMah)
    }

    fun reset() { result = null; fixed.clear(); previous = emptyList() }
}
