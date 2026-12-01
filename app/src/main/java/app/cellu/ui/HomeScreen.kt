package app.cellu.ui

import android.content.Context
import android.content.Intent
import android.content.BroadcastReceiver
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cellu.R
import app.cellu.data.BatteryReader
import app.cellu.data.BatteryState

@Composable
fun HomeScreen() {
    val ctx = LocalContext.current
    var state by remember { mutableStateOf(BatteryReader.read(ctx)) }
    DisposableEffect(ctx) {
        val rx = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) { state = BatteryReader.parse(i) }
        }
        ctx.registerReceiver(rx, BatteryReader.filter)
        onDispose { ctx.unregisterReceiver(rx) }
    }
    Column(
        Modifier.fillMaxSize().background(CelluColors.Blue).statusBarsPadding().navigationBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.home_title), color = CelluColors.Ice, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Box(Modifier.fillMaxWidth().background(CelluColors.Surface, RoundedCornerShape(20.dp)).padding(24.dp), contentAlignment = Alignment.Center) {
            ScoreRing(state.levelPercent / 100f, "${state.levelPercent}%")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(stringResource(R.string.level), "${state.levelPercent}%", Modifier.weight(1f))
            Tile(stringResource(R.string.temperature), "%.1f°".format(state.temperatureC), Modifier.weight(1f))
            Tile("", stringResource(if (state.charging) R.string.charging_yes else R.string.charging_no), Modifier.weight(1f))
        }
        Text(stringResource(R.string.scan_soon), color = CelluColors.Muted, fontSize = 14.sp)
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier) {
    Column(modifier.background(CelluColors.Surface, RoundedCornerShape(16.dp)).padding(12.dp)) {
        Text(value, color = CelluColors.Ice, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        if (label.isNotEmpty()) Text(label, color = CelluColors.Muted, fontSize = 12.sp)
    }
}
