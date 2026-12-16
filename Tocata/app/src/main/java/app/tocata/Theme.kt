package app.tocata

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Amber = Color(0xFFF2A900)
val OnAmber = Color(0xFF1A1300)
val LcdBg = Color(0xFF0F211C)
val LcdText = Color(0xFFA9DCC3)
val LcdDim = Color(0xFF5E8A7B)

private val LightScheme = lightColorScheme(
    primary = Amber, onPrimary = OnAmber,
    background = Color(0xFFD9DEE2), onBackground = Color(0xFF15191C),
    surface = Color(0xFFE8ECEE), onSurface = Color(0xFF15191C),
    surfaceVariant = Color(0xFFCCD3D8), onSurfaceVariant = Color(0xFF55616A),
    outline = Color(0xFFB4BDC4)
)

private val DarkScheme = darkColorScheme(
    primary = Amber, onPrimary = OnAmber,
    background = Color(0xFF1A1F24), onBackground = Color(0xFFE3E8EB),
    surface = Color(0xFF232A30), onSurface = Color(0xFFE3E8EB),
    surfaceVariant = Color(0xFF2C343B), onSurfaceVariant = Color(0xFF8F9BA3),
    outline = Color(0xFF38424A)
)

/** Escala tipográfica: sans del sistema para la interfaz, monoespaciada solo para el "LCD". */
object Ty {
    private val mono = FontFamily.Monospace
    val h1 = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp)
    val h2 = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp)
    val tab = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium)
    val row = TextStyle(fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
    val body = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal)
    val sub = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal)
    val btn = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium)
    val lcdBig = TextStyle(fontFamily = mono, fontSize = 36.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
    val lcd = TextStyle(fontFamily = mono, fontSize = 14.sp)
    val lcdSmall = TextStyle(fontFamily = mono, fontSize = 12.sp)
}

@Composable
fun TocataTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkScheme else LightScheme,
        content = content
    )
}
