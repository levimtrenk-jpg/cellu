package app.cellu.data

import android.bluetooth.BluetoothManager
import android.content.Context
import android.location.LocationManager
import android.nfc.NfcAdapter
import android.provider.Settings
import app.cellu.fixes.Fixes
import app.cellu.score.Inputs
import app.cellu.score.ScoreEngine
import app.cellu.usage.UsageScanner

object Scan {
    fun run(ctx: Context): ScanResult {
        val battery = BatteryReader.read(ctx)
        val access = UsageScanner.hasAccess(ctx)
        val usage = if (access) runCatching { UsageScanner.scan(ctx, since = { Store.handledAt(ctx, it) }) }.getOrNull() else null
        val cr = ctx.contentResolver
        val inputs = Inputs(
            tempC = battery.temperatureC,
            healthOk = battery.healthOk,
            timeoutMs = Settings.System.getInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 30_000),
            brightnessPct = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128) * 100 / 255,
            autoBrightness = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
            nfc = runCatching { NfcAdapter.getDefaultAdapter(ctx)?.isEnabled == true }.getOrDefault(false),
            bluetooth = runCatching { (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter?.isEnabled == true }.getOrDefault(false),
            location = runCatching { (ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager)?.isLocationEnabled == true }.getOrDefault(false),
            heavyApps = usage?.filterNot { app.cellu.usage.Quiet.isQuiet(ctx, it.pkg) },
        )
        val issues = ScoreEngine.issues(inputs)
        return ScanResult(
            score = ScoreEngine.score(issues),
            issues = issues,
            battery = battery,
            topApps = usage?.take(5) ?: emptyList(),
            usageAccess = access,
            canWriteSettings = Fixes.canWrite(ctx),
            capacityMah = BatteryReader.capacityMah(ctx, battery.levelPercent),
            screenMs = usage?.sumOf { it.foregroundMs } ?: 0L,
        )
    }
}
