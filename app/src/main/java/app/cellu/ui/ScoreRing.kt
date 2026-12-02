package app.cellu.ui

import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The brand mark opened up: same 96-degree aperture on the right, fills clockwise. */
@Composable
fun ScoreRing(fraction: Float, label: String, size: Dp = 160.dp, description: String? = null) {
    Box(Modifier.size(size).semantics(mergeDescendants = true) { if (description != null) contentDescription = description }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(size * 0.9f).sunk(size))
        Canvas(Modifier.size(size)) {
            val w = this.size.minDimension * 0.083f
            val inset = w / 2
            val arc = Size(this.size.width - w, this.size.height - w)
            val sweep = 264f
            drawArc(CelluColors.Track.copy(alpha = 0.5f), 48f, sweep, false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
            drawArc(CelluColors.Green, 48f, sweep * fraction.coerceIn(0f, 1f), false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        Text(label, color = CelluColors.Ice, fontSize = 40.sp, fontFamily = Rubik, fontWeight = FontWeight.Bold)
    }
}
