package app.tocata

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(vm: PlayerViewModel, onBack: () -> Unit) {
    val pal = LocalPal.current
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Configuración", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionLabel("Paleta de colores")
            Palettes.forEachIndexed { i, def ->
                PaletteCard(def, selected = i == vm.paletteIndex) { vm.setPalette(i) }
            }

            Spacer(Modifier.height(10.dp))
            SectionLabel("Apariencia")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Auto", Icons.Outlined.BrightnessAuto, filled = vm.themeMode == 0) { vm.setThemeMode(0) }
                Btn("Claro", Icons.Outlined.LightMode, filled = vm.themeMode == 1) { vm.setThemeMode(1) }
                Btn("Oscuro", Icons.Outlined.DarkMode, filled = vm.themeMode == 2) { vm.setThemeMode(2) }
            }

            Spacer(Modifier.height(10.dp))
            SectionLabel("Biblioteca")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Incluir videos mp4", style = Ty.row, color = pal.ink)
                    Text("Reproduce el audio de tus videos", style = Ty.sub, color = pal.muted)
                }
                Switch(
                    checked = vm.includeVideo,
                    onCheckedChange = { vm.setIncludeVideo(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = pal.onAccent, checkedTrackColor = pal.accent,
                        checkedBorderColor = pal.line,
                        uncheckedThumbColor = pal.muted, uncheckedTrackColor = pal.surface,
                        uncheckedBorderColor = pal.line
                    )
                )
            }
            Row { Btn("Actualizar biblioteca", Icons.Outlined.Refresh) { vm.reload() } }

            Spacer(Modifier.height(16.dp))
            Text("Tocata 1.0", style = Ty.counterSmall, color = pal.muted)
        }
    }
}

@Composable
private fun PaletteCard(def: PaletteDef, selected: Boolean, onClick: () -> Unit) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(6.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(pal.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) pal.ink else pal.line, shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Swatch(def.swatchA)
        Spacer(Modifier.width(6.dp))
        Swatch(def.swatchB)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(def.name, style = Ty.row, color = pal.ink)
            Text(def.note, style = Ty.sub, color = pal.muted)
        }
        if (selected) Icon(Icons.Outlined.Check, "Seleccionada", tint = pal.ink)
    }
}

@Composable
private fun Swatch(color: androidx.compose.ui.graphics.Color) {
    Box(
        Modifier.size(30.dp).background(color, CircleShape).border(1.dp, LocalPal.current.muted.copy(alpha = 0.5f), CircleShape)
    )
}
