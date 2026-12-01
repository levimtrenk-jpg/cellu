package app.cellu.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

object BatteryReader {
    val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

    fun read(context: Context): BatteryState = parse(context.registerReceiver(null, filter))

    fun parse(i: Intent?): BatteryState {
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val temp = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val health = i?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN) ?: 1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else 0
        return BatteryState(pct, temp, charging, healthOk = health !in 3..7)
    }

    /** Estimated full capacity in mAh from the charge counter. Null when the device does not report it. */
    fun capacityMah(context: Context, levelPercent: Int): Int? {
        if (levelPercent < 20) return null
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return null
        val microAh = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        if (microAh <= 0 || microAh == Int.MIN_VALUE) return null
        return (microAh / 1000f * 100f / levelPercent).toInt().takeIf { it in 500..20000 }
    }
}
