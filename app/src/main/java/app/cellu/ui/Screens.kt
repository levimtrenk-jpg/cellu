package app.cellu.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.cellu.BuildConfig
import app.cellu.R
import app.cellu.coach.ScanStore
import app.cellu.data.FixKind
import app.cellu.data.Issue
import app.cellu.data.IssueId
import app.cellu.data.Scan
import app.cellu.data.Store
import app.cellu.fixes.Fixes
import app.cellu.guard.Guard
import app.cellu.usage.UnusedApps
import app.cellu.tick.Tick
import android.net.Uri
import android.os.PowerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CelluApp() {
    val ctx = LocalContext.current
    val view = LocalView.current
    val startTab = (LocalContext.current as? android.app.Activity)?.intent?.getIntExtra("tab", 0) ?: 0
    var tab by remember { mutableIntStateOf(startTab) }
    var doc by remember { mutableIntStateOf(0) }
    var splash by rememberSaveable { mutableStateOf(true) }
    var tick by remember { mutableIntStateOf(-1) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) {
            Store.pendingPkg(ctx)?.let { pkg -> if (app.cellu.usage.Quiet.isQuiet(ctx, pkg)) Store.markHandled(ctx, pkg, System.currentTimeMillis()); Store.setPending(ctx, null) }
            tick++
        } }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    LaunchedEffect(tick) {
        if (tick < 0) return@LaunchedEffect
        val r = withContext(Dispatchers.Default) { Scan.run(ctx) }
        ScanStore.update(ctx, r)
    }
    LaunchedEffect(Unit) { Tick.sync(ctx) }
    LaunchedEffect(Unit) { if (Store.guardEnabled(ctx) && Guard.notificationsAllowed(ctx)) Guard.schedule(ctx) }
    BackHandler(enabled = doc != 0) { doc = 0 }
    BackHandler(enabled = doc == 0 && tab != 0) { tab = 0 }

    val rescan: () -> Unit = { tick++ }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(if (UiPrefs.oled) Brush.verticalGradient(listOf(Color.Black, Color.Black)) else Brush.verticalGradient(listOf(CelluColors.BgTop, CelluColors.BgBottom))).statusBarsPadding()) {
        Box(Modifier.weight(1f)) {
            if (doc != 0) DocScreen(doc) { doc = 0 }
            else when (tab) {
                0 -> HomeScreen(tick, onFix = { Haptics.tick(view); tab = 1 }, onRefresh = rescan)
                1 -> FixesScreen(onChanged = rescan)
                2 -> ProgressScreen()
                else -> SettingsScreen(tick = tick, onOpenDoc = { doc = it }, onDeleted = { ScanStore.reset(); rescan() })
            }
        }
        if (doc == 0) NavBar(tab) { Haptics.tick(view); tab = it }
    }
    if (splash) SplashOverlay { splash = false }
    }
}

@Composable
private fun NavBar(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf(R.string.nav_home, R.string.nav_fixes, R.string.nav_progress, R.string.settings)
    val icons = listOf(NavIcons.home, NavIcons.fixes, NavIcons.progress, NavIcons.settings)
    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp).navigationBarsPadding().fillMaxWidth().raised(22.dp, high = true).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        labels.forEachIndexed { i, l ->
            val on = i == selected
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp))
                    .then(if (on) Modifier.background(Brush.verticalGradient(listOf(CelluColors.GreenHi, CelluColors.GreenLo))) else Modifier)
                    .selectable(selected = on, role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                val tint = if (on) CelluColors.OnGreen else CelluColors.Muted
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 6.dp)) {
                    androidx.compose.material3.Icon(icons[i], contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                    Text(stringResource(l), color = tint, fontSize = 11.sp, maxLines = 1, fontFamily = Rubik, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun scoreLabel(score: Int) = stringResource(when { score >= 80 -> R.string.score_good; score >= 55 -> R.string.score_ok; else -> R.string.score_bad })

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
fun HomeScreen(tick: Int, onFix: () -> Unit, onRefresh: () -> Unit) {
    val ctx = LocalContext.current
    val r = ScanStore.result
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        Store.setGuard(ctx, ok); if (ok) Guard.schedule(ctx)
    }
    val notifOk = remember(tick) { Guard.notificationsAllowed(ctx) }
    var why by remember { mutableStateOf(false) }
    val view = LocalView.current
    var refreshing by remember { mutableStateOf(false) }
    LaunchedEffect(r) { refreshing = false }
    Column(Modifier.fillMaxSize()) {
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(isRefreshing = refreshing, onRefresh = { Haptics.tick(view); refreshing = true; onRefresh() }, modifier = Modifier.weight(1f)) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Cellu", color = CelluColors.Ice, fontSize = 24.sp, fontFamily = Rubik, fontWeight = FontWeight.Bold)
        if (r != null) {
            val health = remember(r) { app.cellu.data.Estimate.health(app.cellu.data.BatteryReader.designMah(ctx), Store.history(ctx)) }
            if (health != null) Panel {
                Text(stringResource(R.string.health_title), color = CelluColors.Muted, fontSize = 14.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("$health%", color = CelluColors.Ice, fontSize = 44.sp, fontFamily = Rubik, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.health_of), color = CelluColors.Muted, fontSize = 13.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(stringResource(if (health >= 90) R.string.health_great else if (health >= 80) R.string.health_ok else R.string.health_worn), color = CelluColors.Green, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        r.battery.cycles?.let { Text(stringResource(R.string.health_cycles, it), color = CelluColors.Muted, fontSize = 13.sp) }
                    }
                }
                Body(stringResource(R.string.health_note))
            }
            if (r.battery.charging && r.battery.levelPercent < 80) {
                val to80 = remember(r) { app.cellu.data.Estimate.msTo80(ctx, r.battery.levelPercent, Store.log(ctx)) }
                if (to80 != null) Panel {
                    Text(stringResource(R.string.c80_title, app.cellu.data.Estimate.hm(to80)), color = CelluColors.Ice, fontSize = 18.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
                    Body(stringResource(R.string.c80_body))
                    SecondaryButton(stringResource(R.string.c80_btn)) { Haptics.click(view); ctx.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
        }
        Panel(Modifier.padding(vertical = 4.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (r == null) {
                    val scanning = stringResource(R.string.scanning)
                    Skeleton(Modifier.size(150.dp).semantics { contentDescription = scanning }, 75.dp)
                    Skeleton(Modifier.width(120.dp).height(18.dp))
                    Skeleton(Modifier.width(170.dp).height(14.dp))
                } else {
                    val calm = remember { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
                    val shown by androidx.compose.animation.core.animateIntAsState(r.score, androidx.compose.animation.core.tween(if (calm) 0 else 900), label = "score")
                    ScoreRing(shown / 100f, shown.toString(), description = stringResource(R.string.score_desc, r.score))
                    Text(scoreLabel(r.score), color = CelluColors.Ice, fontSize = 18.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
                    val gain = r.issues.sumOf { it.penalty }
                    if (gain > 0) GainChip(stringResource(R.string.gain_points, gain)) else Body(stringResource(R.string.all_good))
                    if (r.issues.isNotEmpty()) {
                        SecondaryButton(stringResource(if (why) R.string.why_hide else R.string.why_show)) { Haptics.click(view); why = !why }
                        if (why) Column(Modifier.fillMaxWidth().sunk(14.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Body(stringResource(R.string.why_intro), muted = false)
                            r.issues.sortedByDescending { it.penalty }.forEach { i ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(issueTitle(i), color = CelluColors.Ice, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    Text("−${i.penalty}", color = CelluColors.Muted, fontSize = 14.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (r != null) {
            val est = remember(r) {
                val log = Store.log(ctx); val lv = r.battery.levelPercent
                if (r.battery.charging) app.cellu.data.Estimate.msToFull(ctx, lv, log)?.let { R.string.est_full to app.cellu.data.Estimate.words(ctx, it) }
                else app.cellu.data.Estimate.left(ctx, lv, log, System.currentTimeMillis())?.let { R.string.est_left to app.cellu.data.Estimate.words(ctx, it) }
            }
            Text(if (est != null) stringResource(est.first, est.second) else stringResource(R.string.est_learning), color = if (est != null) CelluColors.Ice else CelluColors.Muted,
                fontSize = if (est != null) 20.sp else 14.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            if (!r.battery.charging) {
                val nowMs by produceState<Long?>(null, r) { value = withContext(Dispatchers.Default) { runCatching { app.cellu.data.Estimate.nowMs(ctx, r.battery.levelPercent) }.getOrNull() } }
                val recent = remember(r) { app.cellu.data.Estimate.ratePct(ctx, r.battery.levelPercent, Store.log(ctx), System.currentTimeMillis()) }
                nowMs?.let { Body(stringResource(R.string.now_left, app.cellu.data.Estimate.words(ctx, it))) }
                recent?.let { Body(stringResource(R.string.rate_recent, "%.1f".format(it))) }
            }
            val suspects by produceState(emptyList<app.cellu.data.AppUsage>(), r) {
                value = if (r.usageAccess) withContext(Dispatchers.Default) {
                    val midnight = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    runCatching { app.cellu.usage.UsageScanner.scan(ctx, windowMs = System.currentTimeMillis() - midnight).filter { it.foregroundMs + it.serviceMs >= 10 * 60_000L }.take(3) }.getOrDefault(emptyList())
                } else emptyList()
            }
            if (suspects.isNotEmpty()) Panel {
                Text(stringResource(R.string.sus_title), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
                suspects.forEach { a ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.label, color = CelluColors.Ice, fontSize = 14.sp)
                            Text(stringResource(R.string.sus_time, app.cellu.data.Estimate.hm(a.foregroundMs + a.serviceMs)), color = CelluColors.Muted, fontSize = 12.sp)
                        }
                        SecondaryButton(stringResource(R.string.bg_limit)) { Haptics.click(view); ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                }
            }
            if (r.battery.levelPercent <= 15 && !r.battery.charging) Panel {
                Text(stringResource(R.string.sos_title), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
                Body(stringResource(R.string.sos_body))
                PrimaryButton(stringResource(R.string.sos_saver)) { Haptics.click(view); ctx.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                SecondaryButton(stringResource(R.string.sos_display)) { Haptics.click(view); Fixes.openDisplay(ctx) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(stringResource(R.string.level), "${r.battery.levelPercent}%", Modifier.weight(1f))
                Tile(stringResource(R.string.temperature), "%.1f°".format(r.battery.temperatureC), Modifier.weight(1f))
                Tile("", stringResource(if (r.battery.charging) R.string.charging_yes else R.string.charging_no), Modifier.weight(1f))
            }
            if (!r.usageAccess) {
                Panel {
                    Text(stringResource(R.string.usage_title), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
                    Body(stringResource(R.string.usage_body))
                    Body(stringResource(R.string.partial_note))
                    SecondaryButton(stringResource(R.string.allow)) { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
            if (!notifOk) {
                Panel {
                    Text(stringResource(R.string.guard_title), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
                    Body(stringResource(R.string.guard_body))
                    SecondaryButton(stringResource(R.string.enable)) { if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
                }
            }
            Panel {
                Text(stringResource(R.string.details_title), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
                if (r.usageAccess) DetailRow(stringResource(R.string.detail_screen), fmtDuration(r.screenMs))
                val plugName = when (r.battery.plug) { 1 -> R.string.plug_ac; 2 -> R.string.plug_usb; 4 -> R.string.plug_wireless; else -> 0 }
                if (r.battery.charging && plugName != 0) DetailRow(stringResource(R.string.detail_source), stringResource(plugName))
                if (r.battery.voltageMv > 0) DetailRow(stringResource(R.string.detail_voltage), "%.2f V".format(r.battery.voltageMv / 1000f))
                r.capacityMah?.let { DetailRow(stringResource(R.string.detail_capacity), "≈ $it mAh") }
                r.battery.cycles?.let { DetailRow(stringResource(R.string.detail_cycles), it.toString()) }
            }
            if (r.topApps.isNotEmpty()) {
                Panel {
                    Text(stringResource(R.string.top_apps), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
                    r.topApps.forEach {
                        Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(it.label, color = CelluColors.Ice, fontSize = 14.sp)
                                it.installedDaysAgo?.let { d -> Text(stringResource(R.string.installed_ago, d), color = CelluColors.Green, fontSize = 12.sp) }
                            }
                            Text(fmtDuration(it.foregroundMs + it.serviceMs), color = CelluColors.Muted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
    }
    if (r != null) {
        val n = r.issues.size
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            PrimaryButton(
                text = when { n == 0 -> stringResource(R.string.all_good); n == 1 -> stringResource(R.string.fix_one); else -> stringResource(R.string.fix_issues, n) },
                enabled = n > 0,
            ) { onFix() }
        }
    }
    }
}

@Composable
private fun Skeleton(modifier: Modifier, radius: androidx.compose.ui.unit.Dp = 10.dp) {
    val ctx = LocalContext.current
    val calm = remember { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val anim by androidx.compose.animation.core.rememberInfiniteTransition(label = "sk").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween<Float>(1400, easing = androidx.compose.animation.core.LinearEasing)), label = "skx")
    val x = if (calm) 0f else anim
    Box(modifier.clip(RoundedCornerShape(radius)).background(Brush.linearGradient(
        listOf(CelluColors.Surface, CelluColors.RaisedTop, CelluColors.Surface),
        start = androidx.compose.ui.geometry.Offset(-600f + 1200f * x, 0f), end = androidx.compose.ui.geometry.Offset(1200f * x, 0f))))
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = CelluColors.Muted, fontSize = 14.sp)
        Text(value, color = CelluColors.Ice, fontSize = 14.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier) {
    Column(modifier.sunk(16.dp).padding(12.dp)) {
        Text(value, color = CelluColors.Ice, fontSize = 18.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
        if (label.isNotEmpty()) Text(label, color = CelluColors.Muted, fontSize = 12.sp)
    }
}

@Composable private fun issueTitle(i: Issue) = when (i.id) {
    IssueId.SCREEN_TIMEOUT -> stringResource(R.string.issue_timeout_title)
    IssueId.BRIGHTNESS -> stringResource(R.string.issue_brightness_title)
    IssueId.NFC -> stringResource(R.string.issue_nfc_title)
    IssueId.BLUETOOTH -> stringResource(R.string.issue_bt_title)
    IssueId.LOCATION -> stringResource(R.string.issue_loc_title)
    IssueId.HEAT -> stringResource(R.string.issue_heat_title)
    IssueId.BACKGROUND_APP -> stringResource(R.string.issue_bg_title, i.param ?: "")
    IssueId.HEALTH -> stringResource(R.string.issue_health_title)
    IssueId.BATTERY_SAVER -> stringResource(R.string.issue_saver_title)
}

@Composable private fun issueDetail(i: Issue) = when (i.id) {
    IssueId.SCREEN_TIMEOUT -> stringResource(R.string.issue_timeout_detail, fmtSeconds(i.durationMs))
    IssueId.BRIGHTNESS -> stringResource(R.string.issue_brightness_detail)
    IssueId.NFC -> stringResource(R.string.issue_nfc_detail)
    IssueId.BLUETOOTH -> stringResource(R.string.issue_bt_detail)
    IssueId.LOCATION -> stringResource(R.string.issue_loc_detail)
    IssueId.HEAT -> stringResource(R.string.issue_heat_detail, i.param ?: "")
    IssueId.BACKGROUND_APP -> stringResource(R.string.issue_bg_detail, fmtDuration(i.durationMs))
    IssueId.HEALTH -> stringResource(R.string.issue_health_detail)
    IssueId.BATTERY_SAVER -> stringResource(R.string.issue_saver_detail)
}

@Composable private fun fmtSeconds(ms: Long): String {
    val s = (ms / 1000).toInt()
    return if (s >= 120) fmtDuration(ms) else stringResource(R.string.seconds, s)
}

@Composable private fun fixLabel(k: FixKind) = when (k) {
    FixKind.WRITE_TIMEOUT -> stringResource(R.string.fix_timeout)
    FixKind.WRITE_BRIGHTNESS -> stringResource(R.string.fix_brightness)
    FixKind.OPEN_APP -> stringResource(R.string.fix_app)
    else -> stringResource(R.string.open_settings)
}

@Composable
fun FixesScreen(onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val r = ScanStore.result
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading(stringResource(R.string.fixes_title))
        if (r != null) {
            val needsWrite = r.issues.any { Fixes.isDirect(it.fix) } && !r.canWriteSettings
            if (needsWrite) Panel {
                Text(stringResource(R.string.ws_title), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
                Body(stringResource(R.string.ws_body))
                SecondaryButton(stringResource(R.string.allow)) { Fixes.openWriteSettings(ctx) }
            }
            if (r.issues.isEmpty()) Body(stringResource(R.string.fixes_none))
            val direct = r.issues.filter { Fixes.isDirect(it.fix) }
            if (direct.isNotEmpty()) PrimaryButton(stringResource(R.string.fix_all, direct.size)) {
                if (!r.canWriteSettings) Fixes.openWriteSettings(ctx) else {
                    val ok = direct.map { Fixes.apply(ctx, it) }.all { it }
                    if (ok) Haptics.confirm(view) else Haptics.reject(view)
                    onChanged()
                }
            }
            r.issues.sortedByDescending { it.penalty }.forEach { i ->
                Panel {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(issueTitle(i), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (i.penalty > 0) GainChip("+${i.penalty}")
                    }
                    Body(issueDetail(i))
                    if (i.fix == FixKind.OPEN_APP) Column(Modifier.fillMaxWidth().sunk(14.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.bg_steps_title, i.param ?: ""), color = CelluColors.Ice, fontSize = 14.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
                        Body(stringResource(R.string.bg_step1), muted = false)
                        Body(stringResource(R.string.bg_step2), muted = false)
                        Body(stringResource(R.string.bg_step3))
                    }
                    if (i.fix != FixKind.NONE) PrimaryButton(fixLabel(i.fix)) {
                        val ok = Fixes.apply(ctx, i)
                        if (ok) Haptics.confirm(view) else Haptics.reject(view)
                        onChanged()
                    }
                }
            }
        }
        if (r != null && r.tips.isNotEmpty()) {
            Text(stringResource(R.string.tips_title), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            r.tips.forEach { t ->
                Panel {
                    Text(stringResource(if (t.tip == app.cellu.data.Tip.REFRESH_RATE) R.string.tip_refresh_title else R.string.tip_dark_title, t.param ?: ""), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
                    Body(stringResource(if (t.tip == app.cellu.data.Tip.REFRESH_RATE) R.string.tip_refresh_body else R.string.tip_dark_body))
                    PrimaryButton(stringResource(R.string.open_settings)) { Haptics.click(view); Fixes.openDisplay(ctx) }
                    SecondaryButton(stringResource(R.string.tip_hide)) { Haptics.click(view); Store.hideTip(ctx, if (t.tip == app.cellu.data.Tip.REFRESH_RATE) "refresh" else "dark"); onChanged() }
                }
            }
        }
        val unused by produceState(emptyList<app.cellu.usage.UnusedApp>(), r) {
            value = if (r?.usageAccess == true) withContext(Dispatchers.Default) { runCatching { UnusedApps.find(ctx) }.getOrDefault(emptyList()) } else emptyList()
        }
        if (unused.isNotEmpty()) {
            Text(stringResource(R.string.unused_title), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            unused.forEach { a ->
                Panel {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.label, color = CelluColors.Ice, fontSize = 14.sp)
                            Text(if (a.daysSince != null) stringResource(R.string.unused_days, a.daysSince) else stringResource(R.string.unused_never), color = CelluColors.Muted, fontSize = 12.sp)
                        }
                        SecondaryButton(stringResource(R.string.uninstall)) { ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${a.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                }
            }
        }
        val free by produceState(emptyList<app.cellu.usage.UnusedApp>(), r) {
            value = withContext(Dispatchers.Default) { runCatching { UnusedApps.unrestricted(ctx) }.getOrDefault(emptyList()) }
        }
        if (free.isNotEmpty()) {
            Text(stringResource(R.string.bg_free_title), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            Body(stringResource(R.string.bg_free_body))
            free.forEach { a ->
                Panel {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(a.label, color = CelluColors.Ice, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        SecondaryButton(stringResource(R.string.bg_limit)) { Haptics.click(view); ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                }
            }
        }
        if (ScanStore.fixed.isNotEmpty()) {
            Text(stringResource(R.string.fixed_title), color = CelluColors.Green, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            val undoable = ScanStore.fixed.filter { Fixes.isDirect(it.fix) }
            if (undoable.size > 1) SecondaryButton(stringResource(R.string.undo_all)) { undoable.forEach { Fixes.undo(ctx, it.fix) }; Haptics.undo(view); onChanged() }
            ScanStore.fixed.toList().forEach { i ->
                Panel {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(issueTitle(i), color = CelluColors.Muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        if (Fixes.isDirect(i.fix)) SecondaryButton(stringResource(R.string.undo)) { Fixes.undo(ctx, i.fix); Haptics.undo(view); onChanged() }
                        else Text(stringResource(R.string.fixed_done), color = CelluColors.Green, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ProgressScreen() {
    val ctx = LocalContext.current
    val r = ScanStore.result
    val history = remember(r) { Store.history(ctx) }
    val today = Store.today()
    val streak = Store.streak(history, today)
    val week = (6 downTo 0).map { d -> history.firstOrNull { it.day == today - d } }
    val scores = week.mapNotNull { it?.score }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading(stringResource(R.string.progress_title))
        DrainCards(r)
        Panel {
            Text(stringResource(R.string.streak_title), color = CelluColors.Muted, fontSize = 13.sp)
            Text(stringResource(R.string.streak_days, streak), color = CelluColors.Ice, fontSize = 32.sp, fontFamily = Rubik, fontWeight = FontWeight.Bold)
            if (scores.isNotEmpty()) Body(stringResource(R.string.week_avg, scores.average().toInt())) else Body(stringResource(R.string.no_data))
        }
        Panel {
            Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                week.forEach { d ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Box(Modifier.fillMaxWidth().height(((d?.score ?: 0) * 0.8f).dp.coerceAtLeast(4.dp)).background(if (d != null) CelluColors.Green else CelluColors.Track, RoundedCornerShape(6.dp)))
                    }
                }
            }
        }
        Panel {
            Text(stringResource(R.string.capacity_title), color = CelluColors.Muted, fontSize = 13.sp)
            val cap = r?.capacityMah ?: history.lastOrNull { it.capacityMah != null }?.capacityMah
            if (cap != null) Text(stringResource(R.string.capacity_value, cap), color = CelluColors.Ice, fontSize = 24.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
            else Body(stringResource(R.string.capacity_na))
            Body(stringResource(R.string.capacity_note))
        }
    }
}

@Composable
fun SettingsScreen(tick: Int, onOpenDoc: (Int) -> Unit, onDeleted: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    var guard by remember { mutableStateOf(Store.guardEnabled(ctx)) }
    var deleted by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading(stringResource(R.string.settings_title))
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.guard_toggle), color = CelluColors.Ice, fontSize = 16.sp)
                Switch(checked = guard, onCheckedChange = {
                    Haptics.tick(view); guard = it; Store.setGuard(ctx, it)
                    if (it && Guard.notificationsAllowed(ctx)) Guard.schedule(ctx) else if (!it) Guard.cancel(ctx)
                }, colors = SwitchDefaults.colors(checkedTrackColor = CelluColors.Green, checkedThumbColor = CelluColors.Blue))
            }
            Body(stringResource(R.string.guard_body))
        }
        Panel {
            Text(stringResource(R.string.lang_title), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("system" to R.string.lang_auto, "he" to R.string.lang_he, "en" to R.string.lang_en).forEach { (code, label) ->
                    val on = Store.lang(ctx) == code
                    Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (on) CelluColors.Green else CelluColors.Surface)
                        .selectable(selected = on, role = Role.RadioButton) {
                            if (!on) { Haptics.click(view); Store.setLang(ctx, code); (ctx as? android.app.Activity)?.recreate() }
                        }, contentAlignment = Alignment.Center) {
                        Text(stringResource(label), color = if (on) CelluColors.Blue else CelluColors.Ice, fontSize = 14.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        var oledOn by remember { mutableStateOf(Store.oled(ctx)) }
        ToggleRow(stringResource(R.string.oled_title), stringResource(R.string.oled_body), oledOn) { on -> Haptics.tick(view); oledOn = on; Store.setOled(ctx, on); UiPrefs.oled = on }
        UpdatePanel()
        var night by remember { mutableStateOf(Store.nightSaver(ctx)) }
        var charge by remember { mutableStateOf(Store.chargeAlert(ctx)) }
        Panel {
            Text(stringResource(R.string.privacy_title), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
            Body(stringResource(R.string.privacy_body))
            SecondaryButton(stringResource(R.string.delete_data)) {
                Tick.nightTick(ctx, night = false); Store.clearAll(ctx); Guard.cancel(ctx); Tick.sync(ctx); night = false; charge = false; Haptics.confirm(view); deleted = true; guard = true; onDeleted()
            }
            if (deleted) Body(stringResource(R.string.deleted), muted = false)
        }
        val notifAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { runCatching { app.cellu.tick.StatusBar.update(ctx) } }
        ToggleRow(stringResource(R.string.night_title), stringResource(R.string.night_body), night) { on ->
            Haptics.tick(view)
            if (on && !Fixes.canWrite(ctx)) Fixes.openWriteSettings(ctx)
            else { night = on; Store.setNight(ctx, on); Tick.sync(ctx); if (!on) Tick.nightTick(ctx, night = false) }
        }
        ToggleRow(stringResource(R.string.charge_title), stringResource(R.string.charge_body), charge) { on ->
            Haptics.tick(view); charge = on; Store.setChargeAlert(ctx, on); Tick.sync(ctx)
            if (on && Build.VERSION.SDK_INT >= 33 && !Guard.notificationsAllowed(ctx)) notifAsk.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        var heat by remember { mutableStateOf(Store.heatAlert(ctx)) }
        ToggleRow(stringResource(R.string.heat_title), stringResource(R.string.heat_body), heat) { on ->
            Haptics.tick(view); heat = on; Store.setHeatAlert(ctx, on)
            if (on && Build.VERSION.SDK_INT >= 33 && !Guard.notificationsAllowed(ctx)) notifAsk.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        var auto by remember { mutableStateOf(Store.autoSaver(ctx)) }
        ToggleRow(stringResource(R.string.auto_title), stringResource(R.string.auto_body), auto) { on ->
            Haptics.tick(view)
            if (on && !Fixes.canWrite(ctx)) Fixes.openWriteSettings(ctx)
            else { auto = on; Store.setAutoSaver(ctx, on); if (!on) Tick.restoreAuto(ctx) }
        }
        var bar by remember { mutableStateOf(Store.statusBar(ctx)) }
        ToggleRow(stringResource(R.string.bar_title), stringResource(R.string.bar_body), bar) { on ->
            Haptics.tick(view); bar = on; Store.setStatusBar(ctx, on); app.cellu.tick.StatusBar.update(ctx)
            if (on && Build.VERSION.SDK_INT >= 33 && !Guard.notificationsAllowed(ctx)) notifAsk.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        listOf(1 to R.string.privacy_policy_title, 2 to R.string.accessibility_title, 3 to R.string.licenses_title).forEach { (id, label) ->
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).background(CelluColors.Surface, RoundedCornerShape(16.dp)).clickable { Haptics.click(view); onOpenDoc(id) }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(label), color = CelluColors.Ice, fontSize = 16.sp)
            }
        }
        Body(stringResource(R.string.language_note))
        Body(stringResource(R.string.version, BuildConfig.VERSION_NAME))
    }
}


@Composable
fun DocScreen(id: Int, onBack: () -> Unit) {
    val view = LocalView.current
    val (title, body) = when (id) {
        1 -> R.string.privacy_policy_title to R.string.privacy_policy_body
        2 -> R.string.accessibility_title to R.string.accessibility_body
        else -> R.string.licenses_title to R.string.licenses_body
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.heightIn(min = 48.dp).clickable { Haptics.click(view); onBack() }.padding(end = 16.dp), contentAlignment = Alignment.CenterStart) {
                Text(stringResource(R.string.back), color = CelluColors.Green, fontSize = 14.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
            }
            Heading(stringResource(title))
        }
        Text(stringResource(body), color = CelluColors.Ice, fontSize = 15.sp, lineHeight = 23.sp)
    }
}

@Composable
private fun DrainCards(r: app.cellu.data.ScanResult?) {
    val ctx = LocalContext.current
    val samples = remember(r) { Store.log(ctx) }
    val now = System.currentTimeMillis()
    val dayStart = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    val today = samples.filter { it.time >= dayStart }
    Panel {
        Text(stringResource(R.string.drain_today), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
        if (today.size < 2) Body(stringResource(R.string.drain_empty))
        else {
            val d = app.cellu.data.Drain.discharge(today, dayStart, now)
            Body(stringResource(R.string.drain_today_sum, d.percent, "%.1f".format(d.hours)))
            val line = CelluColors.Green
            val grid = CelluColors.Track
            androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(110.dp).sunk(12.dp).padding(8.dp)
                .semantics { contentDescription = "" }) {
                val w = size.width; val h = size.height
                for (g in 1..3) drawLine(grid, androidx.compose.ui.geometry.Offset(0f, h * g / 4), androidx.compose.ui.geometry.Offset(w, h * g / 4), 1f)
                val pts = today.map { androidx.compose.ui.geometry.Offset(((it.time - dayStart).toFloat() / app.cellu.data.Drain.DAY) * w, h - it.level / 100f * h) }
                for (k in 1 until pts.size) {
                    if (today[k].time - today[k - 1].time > 2 * app.cellu.data.Drain.HOUR) continue
                    drawLine(line, pts[k - 1], pts[k], 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("00", "06", "12", "18", "24").forEach { Text(it, color = CelluColors.Muted, fontSize = 11.sp) }
            }
        }
        val nightEnd = dayStart + 7 * app.cellu.data.Drain.HOUR
        val night = app.cellu.data.Drain.discharge(samples, dayStart - app.cellu.data.Drain.HOUR, nightEnd)
        if (now > nightEnd && night.hours >= 3) Body(stringResource(R.string.drain_night, night.percent, "%.0f".format(night.hours)), muted = false)
    }
    Panel {
        Text(stringResource(R.string.ba_title), color = CelluColors.Ice, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)
        val fixAt = Store.firstFixAt(ctx)
        val ba = app.cellu.data.Drain.beforeAfter(samples, fixAt, now)
        if (ba == null) Body(stringResource(if (fixAt == null) R.string.ba_nofix else R.string.ba_wait))
        else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(stringResource(R.string.ba_before), "%.1f".format(ba.first.perHour), Modifier.weight(1f))
                Tile(stringResource(R.string.ba_after), "%.1f".format(ba.second.perHour), Modifier.weight(1f))
            }
            Body(stringResource(R.string.ba_unit))
            Body(stringResource(R.string.ba_note))
        }
    }
}
