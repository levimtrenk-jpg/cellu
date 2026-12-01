package app.cellu.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object CelluColors {
    val Blue = Color(0xFF0B132B)
    val Surface = Color(0xFF131C3A)
    val Green = Color(0xFF39FF88)
    val Ice = Color(0xFFF2F5FF)
    val Muted = Color(0xFFA9B3D3)
    val Track = Color(0xFF27315A)
}

@Composable
fun CelluTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = CelluColors.Green, onPrimary = CelluColors.Blue,
            background = CelluColors.Blue, onBackground = CelluColors.Ice,
            surface = CelluColors.Surface, onSurface = CelluColors.Ice,
        ),
        content = content,
    )
}
