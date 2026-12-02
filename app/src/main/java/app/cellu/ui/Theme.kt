package app.cellu.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.cellu.R

object CelluColors {
    val Blue = Color(0xFF0B132B)
    val Surface = Color(0xFF131C3A)
    val Green = Color(0xFF3DB77C)      // softened UI green; the bright brand green stays in icon and logo
    val GreenHi = Color(0xFF4FBF86)
    val GreenLo = Color(0xFF35A06A)
    val OnGreen = Color(0xFF04170C)
    val Well = Color(0xFF0B1330)
    val RaisedTop = Color(0xFF18255A)
    val RaisedBottom = Color(0xFF111B42)
    val BgTop = Color(0xFF0C1430)
    val BgBottom = Color(0xFF080E22)
    val Ice = Color(0xFFF2F5FF)
    val Muted = Color(0xFFA9B3D3)
    val Track = Color(0xFF27315A)
}

val Rubik = FontFamily(
    Font(R.font.rubik_regular, FontWeight.Normal), Font(R.font.rubik_medium, FontWeight.Medium),
    Font(R.font.rubik_semibold, FontWeight.SemiBold), Font(R.font.rubik_bold, FontWeight.Bold),
)
val Assistant = FontFamily(Font(R.font.assistant_regular, FontWeight.Normal), Font(R.font.assistant_semibold, FontWeight.SemiBold))

@Composable
fun CelluTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = CelluColors.Green, onPrimary = CelluColors.Blue,
            background = CelluColors.Blue, onBackground = CelluColors.Ice,
            surface = CelluColors.Surface, onSurface = CelluColors.Ice,
        ),
    ) { ProvideTextStyle(TextStyle(fontFamily = Assistant), content) }
}
