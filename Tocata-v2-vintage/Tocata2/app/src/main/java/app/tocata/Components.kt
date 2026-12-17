package app.tocata

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Carátula del álbum; si no hay imagen muestra un disco minimalista. */
@Composable
fun Cover(song: Song?, modifier: Modifier = Modifier, px: Int = 200, corner: Dp = 4.dp) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val bmp by produceState<android.graphics.Bitmap?>(ArtLoader.cached(song, px), song?.key, px) {
        value = ArtLoader.cached(song, px)
            ?: if (song == null) null else withContext(Dispatchers.IO) { ArtLoader.load(ctx, song, px) }
    }
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(pal.line),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            val img: ImageBitmap = remember(b) { b.asImageBitmap() }
            Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            val ring = pal.muted.copy(alpha = 0.55f)
            val dot = pal.accent
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize(0.6f)) {
                val r = size.minDimension / 2f
                drawCircle(ring, r, style = Stroke(width = r * 0.06f))
                drawCircle(ring, r * 0.58f, style = Stroke(width = r * 0.04f))
                drawCircle(dot, r * 0.18f)
            }
        }
    }
}

/** Botón rectangular de esquinas casi rectas; relleno (acento) o con borde. */
@Composable
fun Btn(text: String, icon: ImageVector? = null, filled: Boolean = false, onClick: () -> Unit) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(4.dp)
    val fg = if (filled) pal.onAccent else pal.ink
    Row(
        Modifier
            .clip(shape)
            .then(if (filled) Modifier.background(pal.accent) else Modifier.border(1.dp, pal.line, shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = Ty.btn, color = fg)
    }
}

/** Botón de texto para los diálogos (usa la tinta, no el acento, para que siempre se lea). */
@Composable
fun TBtn(text: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = LocalPal.current.ink)
    ) { Text(text, style = Ty.btn) }
}

@Composable
fun Line(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(LocalPal.current.line))
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = Ty.label, color = LocalPal.current.muted, modifier = modifier)
}

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    val pal = LocalPal.current
    Column {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Volver", tint = pal.ink)
            }
            Text(
                title, style = Ty.h2, color = pal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            trailing?.invoke()
        }
        Line()
    }
}

/** Fila de canción: carátula, título, artista, duración y menú. */
@Composable
fun SongRow(
    song: Song,
    current: Boolean,
    onClick: () -> Unit,
    menu: @Composable (dismiss: () -> Unit) -> Unit
) {
    val pal = LocalPal.current
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(38.dp)
                .background(if (current) pal.accent else Color.Transparent)
        )
        Spacer(Modifier.width(10.dp))
        Cover(song, Modifier.size(46.dp), px = 120)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                style = Ty.row.copy(fontWeight = if (current) FontWeight.Bold else FontWeight.Medium),
                color = pal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(song.artist, style = Ty.sub, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text(formatTime(song.durationMs), style = Ty.counterSmall, color = pal.muted)
        Box {
            IconButton(onClick = { open = true }) {
                Icon(Icons.Outlined.MoreVert, "Más opciones", tint = pal.muted)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                menu { open = false }
            }
        }
    }
}

@Composable
fun MenuItem(text: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text, style = Ty.body, color = LocalPal.current.ink) }, onClick = onClick)
}

/** Barra de progreso fina con marcador rectangular. Arrastra o toca para buscar. */
@Composable
fun SeekBar(progress: Float, onSeek: (Float) -> Unit, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    var drag by remember { mutableStateOf<Float?>(null) }
    val seek by rememberUpdatedState(onSeek)
    val shown = (drag ?: progress).coerceIn(0f, 1f)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(32.dp)
            .pointerInput(Unit) {
                detectTapGestures { off -> seek((off.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { off -> drag = (off.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = {
                        drag?.let { seek(it) }
                        drag = null
                    },
                    onDragCancel = { drag = null },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        drag = (change.position.x / size.width).coerceIn(0f, 1f)
                    }
                )
            }
    ) {
        val cy = size.height / 2f
        drawLine(pal.line, Offset(0f, cy), Offset(size.width, cy), 3.dp.toPx())
        drawLine(pal.ink, Offset(0f, cy), Offset(size.width * shown, cy), 3.dp.toPx())
        val tw = 6.dp.toPx()
        val x = (size.width * shown).coerceIn(tw / 2f, size.width - tw / 2f)
        drawRect(pal.ink, Offset(x - tw / 2f, cy - 9.dp.toPx()), Size(tw, 18.dp.toPx()))
    }
}
