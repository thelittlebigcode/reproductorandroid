package app.tocata

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Casete de los 80: los dos carretes giran mientras suena la música y la cinta pasa
 * de un carrete al otro según avanza la canción (progress de 0 a 1).
 */
@Composable
fun CassetteView(
    playing: Boolean,
    progress: Float,
    song: Song?,
    modifier: Modifier = Modifier,
    detailed: Boolean = true,
    title: String? = null
) {
    val pal = LocalPal.current
    var angle by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playing) {
        if (playing) {
            var last = withFrameNanosCompat()
            while (true) {
                val now = withFrameNanosCompat()
                angle = (angle + (now - last) / 1_000_000_000f * 150f) % 360f
                last = now
            }
        }
    }

    val tapeBrown = Color(0xFF3B2A20)
    val dark = Color(0xFF0B0B0B)
    val p = progress.coerceIn(0f, 1f)

    BoxWithConstraints(modifier.aspectRatio(1.6f)) {
        val w = maxWidth
        val h = maxHeight

        Canvas(Modifier.fillMaxSize()) {
            val bw = size.width
            val bh = size.height

            // cuerpo y marco
            drawRoundRect(pal.accent, size = size, cornerRadius = CornerRadius(bh * 0.06f))
            drawRoundRect(
                dark.copy(alpha = 0.18f), Offset(bw * 0.012f, bh * 0.02f), Size(bw * 0.976f, bh * 0.96f),
                CornerRadius(bh * 0.05f), style = Stroke(width = 1.dp.toPx())
            )

            // etiqueta de papel
            drawRoundRect(pal.label, Offset(bw * 0.07f, bh * 0.08f), Size(bw * 0.86f, bh * 0.42f), CornerRadius(bh * 0.02f))
            drawLine(pal.labelInk.copy(alpha = 0.35f), Offset(bw * 0.10f, bh * 0.44f), Offset(bw * 0.90f, bh * 0.44f), 1.dp.toPx())

            // placa inferior
            val plate = Path().apply {
                moveTo(bw * 0.22f, bh)
                lineTo(bw * 0.29f, bh * 0.87f)
                lineTo(bw * 0.71f, bh * 0.87f)
                lineTo(bw * 0.78f, bh)
                close()
            }
            drawPath(plate, dark.copy(alpha = 0.22f))

            // ventana de la cinta
            drawRoundRect(dark.copy(alpha = 0.5f), Offset(bw * 0.20f, bh * 0.54f), Size(bw * 0.60f, bh * 0.32f), CornerRadius(bh * 0.04f))

            val maxR = bw * 0.092f
            val minR = bw * 0.052f
            val hubR = bw * 0.045f
            val cl = Offset(bw * 0.36f, bh * 0.70f)
            val cr = Offset(bw * 0.64f, bh * 0.70f)
            val rl = maxR + (minR - maxR) * p
            val rr = minR + (maxR - minR) * p

            // recorrido de la cinta
            val run = Path().apply {
                moveTo(cl.x, cl.y + rl)
                lineTo(bw * 0.30f, bh * 0.93f)
                lineTo(bw * 0.70f, bh * 0.93f)
                lineTo(cr.x, cr.y + rr)
            }
            drawPath(run, tapeBrown, style = Stroke(width = 1.6.dp.toPx()))

            // carretes (rueda de cinta + engranaje con 6 dientes que gira)
            fun reel(center: Offset, tapeR: Float) {
                drawCircle(tapeBrown, tapeR, center)
                rotate(-angle, center) {
                    drawCircle(pal.label, hubR, center)
                    drawCircle(dark.copy(alpha = 0.85f), hubR * 0.68f, center)
                    for (k in 0 until 6) {
                        rotate(60f * k, center) {
                            drawRect(
                                pal.label,
                                Offset(center.x - hubR * 0.1f, center.y - hubR * 0.72f),
                                Size(hubR * 0.2f, hubR * 0.34f)
                            )
                        }
                    }
                }
            }
            reel(cl, rl)
            reel(cr, rr)

            // tornillos
            val sr = bw * 0.012f
            val screw = dark.copy(alpha = 0.35f)
            drawCircle(screw, sr, Offset(bw * 0.035f, bh * 0.07f))
            drawCircle(screw, sr, Offset(bw * 0.965f, bh * 0.07f))
            drawCircle(screw, sr, Offset(bw * 0.035f, bh * 0.93f))
            drawCircle(screw, sr, Offset(bw * 0.965f, bh * 0.93f))
        }

        if (detailed) {
            val fs = (w.value * 0.05f).sp
            val shownTitle = title ?: song?.title ?: ""
            Row(
                Modifier
                    .padding(start = w * 0.09f, top = h * 0.10f)
                    .width(w * 0.82f)
                    .height(h * 0.36f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (song != null) {
                    Cover(song, Modifier.fillMaxHeight().aspectRatio(1f), px = 200, corner = 2.dp)
                    Spacer(Modifier.width(w * 0.03f))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    Text(
                        "LADO A",
                        style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = fs * 0.72f),
                        color = pal.labelInk.copy(alpha = 0.6f)
                    )
                    Text(
                        shownTitle,
                        style = TextStyle(
                            fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.SemiBold, fontSize = fs * 1.2f
                        ),
                        color = pal.labelInk, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    if (song != null) {
                        Text(
                            song.artist,
                            style = TextStyle(fontSize = fs * 0.82f),
                            color = pal.labelInk.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private suspend fun withFrameNanosCompat(): Long = androidx.compose.runtime.withFrameNanos { it }
