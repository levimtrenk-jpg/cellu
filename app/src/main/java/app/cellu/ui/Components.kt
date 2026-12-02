package app.cellu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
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

/** Raised surface: top highlight, dark bottom edge, contact shadow and a wide ambient shadow. Light always comes from above. */
fun Modifier.raised(radius: Dp = 20.dp, high: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .shadow(if (high) 12.dp else 6.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
        .background(Brush.verticalGradient(listOf(CelluColors.RaisedTop, CelluColors.RaisedBottom)), shape)
        .border(1.dp, Brush.verticalGradient(listOf(Color(0x26FFFFFF), Color(0x08FFFFFF))), shape)
}

/** Sunk surface for anything that holds a value: dark fill, inner shadow from the top. */
fun Modifier.sunk(radius: Dp = 16.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.clip(shape).background(CelluColors.Well)
        .drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(listOf(Color(0xAA000000), Color.Transparent), endY = size.height * 0.4f))
        }
        .border(1.dp, Color(0x0DFFFFFF), shape)
}

@Composable
fun GainChip(text: String) {
    Text(text, color = CelluColors.OnGreen, fontSize = 13.sp, fontFamily = Rubik, fontWeight = FontWeight.Bold,
        modifier = Modifier.shadow(3.dp, RoundedCornerShape(11.dp), ambientColor = Color.Black, spotColor = Color.Black)
            .background(Brush.verticalGradient(listOf(CelluColors.GreenHi, CelluColors.GreenLo)), RoundedCornerShape(11.dp))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(11.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp))
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().raised(20.dp, high = true).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val v = LocalView.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val shape = RoundedCornerShape(17.dp)
    val fill = if (enabled) Brush.verticalGradient(listOf(CelluColors.GreenHi, CelluColors.GreenLo)) else Brush.verticalGradient(listOf(CelluColors.Track, CelluColors.Track))
    Box(
        modifier.fillMaxWidth().heightIn(min = 56.dp).offset(y = if (pressed) 1.dp else 0.dp)
            .shadow(if (pressed) 2.dp else 8.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .background(fill, shape)
            .border(1.dp, Brush.verticalGradient(listOf(Color(0x44FFFFFF), Color(0x00FFFFFF))), shape)
            .clickable(enabled = enabled, interactionSource = src, indication = null) { Haptics.click(v); onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (enabled) CelluColors.OnGreen else CelluColors.Muted, fontSize = 17.sp, fontFamily = Rubik, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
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
                colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = CelluColors.GreenLo, checkedThumbColor = CelluColors.Ice, uncheckedTrackColor = CelluColors.Well, uncheckedThumbColor = CelluColors.Muted, uncheckedBorderColor = CelluColors.Track))
        }
        Body(body)
    }
}
