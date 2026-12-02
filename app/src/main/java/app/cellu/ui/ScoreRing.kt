package app.cellu.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/**
 * The brand mark opened up: 96-degree aperture on the right, fills clockwise.
 * At 100 the aperture closes into a full circle, the ring gives one small pulse and a ring of dots flies outward.
 */
@Composable
fun ScoreRing(fraction: Float, label: String, size: Dp = 160.dp, description: String? = null) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val calm = remember { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val full = fraction >= 1f
    val closed by animateFloatAsState(if (full) 1f else 0f, tween(if (calm) 0 else 650, delayMillis = if (calm) 0 else 900, easing = FastOutSlowInEasing), label = "closed")
    val burst = remember { Animatable(0f) }
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(full) {
        if (full) {
            if (!calm) {
                delay(1500)
                launch { pulse.animateTo(1.07f, tween(150)); pulse.animateTo(1f, spring(Spring.DampingRatioMediumBouncy)) }
                burst.snapTo(0f); burst.animateTo(1f, tween(750, easing = FastOutSlowInEasing))
            }
            Haptics.confirm(view)
        } else burst.snapTo(0f)
    }
    val k = 0.82f
    Box(
        Modifier.size(size).graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }
            .semantics(mergeDescendants = true) { if (description != null) contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(size * k * 0.9f).sunk(size))
        Canvas(Modifier.size(size)) {
            val d = this.size.minDimension * k
            val w = d * 0.083f
            val left = (this.size.width - d) / 2 + w / 2
            val top = (this.size.height - d) / 2 + w / 2
            val arc = Size(d - w, d - w)
            val total = 264f + 96f * closed
            drawArc(CelluColors.Track.copy(alpha = 0.5f), 48f, total, false, Offset(left, top), arc, style = Stroke(w, cap = StrokeCap.Round))
            drawArc(CelluColors.Green, 48f, total * fraction.coerceIn(0f, 1f), false, Offset(left, top), arc, style = Stroke(w, cap = StrokeCap.Round))
            val b = burst.value
            if (b > 0f && b < 1f) {
                val cx = this.size.width / 2; val cy = this.size.height / 2
                val r = d / 2 * (1f + 0.24f * b)
                for (i in 0 until 14) {
                    val a = Math.toRadians(i * (360.0 / 14) + 12)
                    drawCircle(CelluColors.Green.copy(alpha = (1f - b) * 0.9f), 3.2.dp.toPx() * (1f - 0.5f * b), Offset(cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat()))
                }
            }
        }
        Text(label, color = CelluColors.Ice, fontSize = 40.sp, fontFamily = Rubik, fontWeight = FontWeight.Bold)
    }
}
