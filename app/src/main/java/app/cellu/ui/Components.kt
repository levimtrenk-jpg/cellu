package app.cellu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cellu.R

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().background(CelluColors.Surface, RoundedCornerShape(20.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val v = LocalView.current
    Box(
        modifier.fillMaxWidth().heightIn(min = 56.dp)
            .background(if (enabled) CelluColors.Green else CelluColors.Track, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled) { Haptics.click(v); onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (enabled) CelluColors.Blue else CelluColors.Muted, fontSize = 16.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val v = LocalView.current
    Box(
        modifier.heightIn(min = 48.dp).border(1.dp, CelluColors.Green, RoundedCornerShape(14.dp))
            .clickable { Haptics.click(v); onClick() }.padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = CelluColors.Green, fontSize = 14.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun Heading(text: String) = Text(text, color = CelluColors.Ice, fontSize = 24.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold)

@Composable
fun Body(text: String, muted: Boolean = true) = Text(text, color = if (muted) CelluColors.Muted else CelluColors.Ice, fontSize = 14.sp, lineHeight = 20.sp)

@Composable
fun fmtDuration(ms: Long): String {
    val m = (ms / 60_000).toInt()
    return if (m >= 60) stringResource(R.string.dur_h_m, m / 60, m % 60) else stringResource(R.string.dur_m, m)
}

@Composable
fun ToggleRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = CelluColors.Ice, fontSize = 16.sp, modifier = Modifier.weight(1f))
            androidx.compose.material3.Switch(checked = checked, onCheckedChange = onChange,
                colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = CelluColors.Green, checkedThumbColor = CelluColors.Blue))
        }
        Body(body)
    }
}
