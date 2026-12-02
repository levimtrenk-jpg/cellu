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
    private fun tips(ctx: Context): List<TipItem> = buildList {
        val hz = runCatching {
            val d = (ctx.getSystemService(Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager).getDisplay(android.view.Display.DEFAULT_DISPLAY)
            d.supportedModes.maxOf { it.refreshRate }.toInt()
        }.getOrDefault(0)
        if (hz >= 90 && !Store.tipHidden(ctx, "refresh")) add(TipItem(Tip.REFRESH_RATE, hz.toString()))
        val night = ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        if (night == android.content.res.Configuration.UI_MODE_NIGHT_NO && !Store.tipHidden(ctx, "dark")) add(TipItem(Tip.DARK_MODE))
    }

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
            lowNoSaver = battery.levelPercent < 30 && !battery.charging && !(runCatching { (ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isPowerSaveMode }.getOrDefault(true)),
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
            tips = tips(ctx),
        )
    }
}
