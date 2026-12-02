package app.cellu.data

data class AppUsage(val pkg: String, val label: String, val foregroundMs: Long, val serviceMs: Long, val installedDaysAgo: Int? = null)

enum class IssueId { SCREEN_TIMEOUT, BRIGHTNESS, NFC, BLUETOOTH, LOCATION, HEAT, BACKGROUND_APP, HEALTH }
enum class FixKind { WRITE_TIMEOUT, WRITE_BRIGHTNESS, OPEN_NFC, OPEN_BLUETOOTH, OPEN_LOCATION, OPEN_APP, NONE }

data class Issue(
    val id: IssueId,
    val penalty: Int,
    val fix: FixKind,
    val param: String? = null,
    val pkg: String? = null,
    val durationMs: Long = 0,
) {
    val key: String get() = "$id:${pkg ?: ""}"
}

data class BatteryState(val levelPercent: Int, val temperatureC: Float, val charging: Boolean, val healthOk: Boolean = true, val plug: Int = 0, val voltageMv: Int = 0, val cycles: Int? = null)

data class ScanResult(
    val score: Int,
    val issues: List<Issue>,
    val battery: BatteryState,
    val topApps: List<AppUsage>,
    val usageAccess: Boolean,
    val canWriteSettings: Boolean,
    val capacityMah: Int?,
    val screenMs: Long = 0L,
)
