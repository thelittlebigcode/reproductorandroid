package app.tocata

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Colores de una paleta en un modo (claro u oscuro). El acento solo se usa como relleno, nunca como texto. */
class Pal(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    val label: Color,
    val labelInk: Color
)

class PaletteDef(
    val name: String,
    val note: String,
    val swatchA: Color,
    val swatchB: Color,
    val light: Pal,
    val dark: Pal
)

private fun c(hex: Long) = Color(0xFF000000 or hex)

val Palettes: List<PaletteDef> = listOf(
    PaletteDef(
        "Arena y salvia", "Beige cálido y verde suave", c(0xE8DCC4), c(0xA7B89A),
        light = Pal(
            false, bg = c(0xE8DCC4), surface = c(0xF2EAD7), ink = c(0x2B2A22), muted = c(0x6F6A58),
            line = c(0xCFC2A4), accent = c(0xA7B89A), onAccent = c(0x1F2B1B),
            label = c(0xF4EEDD), labelInk = c(0x2B2A22)
        ),
        dark = Pal(
            true, bg = c(0x25221C), surface = c(0x2F2B23), ink = c(0xE8DCC4), muted = c(0xA39B84),
            line = c(0x413C30), accent = c(0xA7B89A), onAccent = c(0x1F2B1B),
            label = c(0xF4EEDD), labelInk = c(0x2B2A22)
        )
    ),
    PaletteDef(
        "Azul noche", "Azul marino y gris claro", c(0x0D1B2A), c(0xD1D5DB),
        light = Pal(
            false, bg = c(0xD1D5DB), surface = c(0xE2E5EA), ink = c(0x0D1B2A), muted = c(0x4F5B69),
            line = c(0xB6BCC6), accent = c(0x0D1B2A), onAccent = c(0xD1D5DB),
            label = c(0xE9ECF0), labelInk = c(0x0D1B2A)
        ),
        dark = Pal(
            true, bg = c(0x0D1B2A), surface = c(0x15283B), ink = c(0xD1D5DB), muted = c(0x8794A3),
            line = c(0x243649), accent = c(0xD1D5DB), onAccent = c(0x0D1B2A),
            label = c(0xE9ECF0), labelInk = c(0x0D1B2A)
        )
    ),
    PaletteDef(
        "Terracota y marfil", "Arcilla cálida y blanco marfil", c(0xE07A5F), c(0xF5F1E8),
        light = Pal(
            false, bg = c(0xF5F1E8), surface = c(0xFBF8F1), ink = c(0x3A2A24), muted = c(0x8A7566),
            line = c(0xDDD3C2), accent = c(0xE07A5F), onAccent = c(0x2A140E),
            label = c(0xFBF8F1), labelInk = c(0x3A2A24)
        ),
        dark = Pal(
            true, bg = c(0x2A1F1B), surface = c(0x352823), ink = c(0xF5F1E8), muted = c(0xB3A292),
            line = c(0x4A3A33), accent = c(0xE07A5F), onAccent = c(0x2A140E),
            label = c(0xF5F1E8), labelInk = c(0x3A2A24)
        )
    )
)

val LocalPal = staticCompositionLocalOf { Palettes[0].light }

/** Serif para títulos (toque vintage), sans para texto, monoespaciada para contadores. */
object Ty {
    private val serif = FontFamily.Serif
    private val mono = FontFamily.Monospace
    val h1 = TextStyle(fontFamily = serif, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp)
    val h2 = TextStyle(fontFamily = serif, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
    val label = TextStyle(fontFamily = serif, fontSize = 16.sp, fontStyle = FontStyle.Italic)
    val row = TextStyle(fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
    val body = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal)
    val sub = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal)
    val btn = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium)
    val counter = TextStyle(fontFamily = mono, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    val counterSmall = TextStyle(fontFamily = mono, fontSize = 12.sp)
}

@Composable
fun isDarkMode(mode: Int): Boolean = when (mode) {
    1 -> false
    2 -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun TocataTheme(paletteIndex: Int, mode: Int, content: @Composable () -> Unit) {
    val dark = isDarkMode(mode)
    val def = Palettes[paletteIndex.coerceIn(0, Palettes.lastIndex)]
    val pal = if (dark) def.dark else def.light
    val scheme = if (dark) {
        darkColorScheme(
            primary = pal.accent, onPrimary = pal.onAccent, background = pal.bg, onBackground = pal.ink,
            surface = pal.surface, onSurface = pal.ink, surfaceVariant = pal.line, onSurfaceVariant = pal.muted,
            outline = pal.line,
            surfaceContainer = pal.surface, surfaceContainerHigh = pal.surface,
            surfaceContainerHighest = pal.surface, surfaceContainerLow = pal.surface,
            surfaceContainerLowest = pal.surface
        )
    } else {
        lightColorScheme(
            primary = pal.accent, onPrimary = pal.onAccent, background = pal.bg, onBackground = pal.ink,
            surface = pal.surface, onSurface = pal.ink, surfaceVariant = pal.line, onSurfaceVariant = pal.muted,
            outline = pal.line,
            surfaceContainer = pal.surface, surfaceContainerHigh = pal.surface,
            surfaceContainerHighest = pal.surface, surfaceContainerLow = pal.surface,
            surfaceContainerLowest = pal.surface
        )
    }
    CompositionLocalProvider(LocalPal provides pal) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
