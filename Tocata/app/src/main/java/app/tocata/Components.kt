package app.tocata

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Carátula del álbum; si no hay imagen muestra un disco minimalista. */
@Composable
fun Cover(song: Song?, modifier: Modifier = Modifier, px: Int = 200, corner: Dp = 4.dp) {
    val ctx = LocalContext.current
    val bmp by produceState<android.graphics.Bitmap?>(ArtLoader.cached(song, px), song?.key, px) {
        value = ArtLoader.cached(song, px)
            ?: if (song == null) null else withContext(Dispatchers.IO) { ArtLoader.load(ctx, song, px) }
    }
    val line = MaterialTheme.colorScheme.outline
    val shape = RoundedCornerShape(corner)
    Box(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            val img: ImageBitmap = remember(b) { b.asImageBitmap() }
            Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Canvas(Modifier.fillMaxSize(0.62f)) {
                val r = size.minDimension / 2f
                drawCircle(line, r, style = Stroke(width = r * 0.07f))
                drawCircle(line, r * 0.6f, style = Stroke(width = r * 0.045f))
                drawCircle(Amber, r * 0.18f)
            }
        }
    }
}

/** Botón rectangular de esquinas casi rectas; relleno ámbar (principal) o con borde. */
@Composable
fun Btn(text: String, icon: ImageVector? = null, filled: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(4.dp)
    val scheme = MaterialTheme.colorScheme
    val fg = if (filled) scheme.onPrimary else scheme.onBackground
    Row(
        Modifier
            .clip(shape)
            .then(if (filled) Modifier.background(scheme.primary) else Modifier.border(1.dp, scheme.outline, shape))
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

@Composable
fun Line(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
}

/** Fila de canción: carátula, título, artista, duración y menú. */
@Composable
fun SongRow(
    song: Song,
    current: Boolean,
    onClick: () -> Unit,
    menu: @Composable (dismiss: () -> Unit) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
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
                .background(if (current) scheme.primary else Color.Transparent)
        )
        Spacer(Modifier.width(10.dp))
        Cover(song, Modifier.size(46.dp), px = 120)
        Spacer(Modifier.width(12.dp))
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Text(
                song.title, style = Ty.row, color = scheme.onBackground,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                song.artist, style = Ty.sub, color = scheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(formatTime(song.durationMs), style = Ty.lcdSmall, color = scheme.onSurfaceVariant)
        Box {
            IconButton(onClick = { open = true }) {
                Icon(Icons.Filled.MoreVert, "Más opciones", tint = scheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                menu { open = false }
            }
        }
    }
}

@Composable
fun MenuItem(text: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text, style = Ty.body) }, onClick = onClick)
}

/** Barra de progreso. Arrastra o toca para buscar. */
@Composable
fun SeekBar(
    progress: Float,
    trackColor: Color,
    fillColor: Color,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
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
        val stroke = 3.dp.toPx()
        drawLine(trackColor, Offset(0f, cy), Offset(size.width, cy), stroke)
        drawLine(fillColor, Offset(0f, cy), Offset(size.width * shown, cy), stroke, StrokeCap.Butt)
        val tw = 6.dp.toPx()
        val x = (size.width * shown).coerceIn(tw / 2f, size.width - tw / 2f)
        drawRect(fillColor, Offset(x - tw / 2f, cy - 9.dp.toPx()), Size(tw, 18.dp.toPx()))
    }
}

/** Control deslizante vertical, usado para cada banda del ecualizador. */
@Composable
fun VBand(frac: Float, onFrac: (Float) -> Unit, modifier: Modifier = Modifier) {
    val cb by rememberUpdatedState(onFrac)
    val track = MaterialTheme.colorScheme.outline
    Canvas(
        modifier
            .pointerInput(Unit) {
                detectTapGestures { off -> cb(1f - (off.y / size.height).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        cb(1f - (change.position.y / size.height).coerceIn(0f, 1f))
                    }
                )
            }
    ) {
        val cx = size.width / 2f
        val stroke = 3.dp.toPx()
        val y = size.height * (1f - frac.coerceIn(0f, 1f))
        drawLine(track, Offset(cx, 0f), Offset(cx, size.height), stroke)
        drawLine(Amber, Offset(cx, y), Offset(cx, size.height), stroke)
        drawRect(Amber, Offset(cx - 13.dp.toPx(), y - 4.dp.toPx()), Size(26.dp.toPx(), 8.dp.toPx()))
    }
}
