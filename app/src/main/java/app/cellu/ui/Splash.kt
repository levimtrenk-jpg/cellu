package app.cellu.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** The brand mark draws itself once (about 0.9 s), then hands over. Skipped when animations are turned off. */
@Composable
fun SplashOverlay(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val reduced = remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val p = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) p.animateTo(1f, tween(900, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)))
        onDone()
    }
    Box(Modifier.fillMaxSize().background(CelluColors.Blue), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(120.dp)) {
            val u = size.width / 108f
            val w = 11f * u
            val r = 24f * u
            val c = Offset(54f * u - 0.75f * u, 54f * u)
            drawArc(CelluColors.Green, 48f, 264f * p.value, false, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r), style = Stroke(w, cap = StrokeCap.Round))
            drawRoundRect(CelluColors.Ice.copy(alpha = p.value), Offset(75f * u - 0.75f * u, 46f * u), Size(7f * u, 16f * u), CornerRadius(3f * u))
        }
    }
}
