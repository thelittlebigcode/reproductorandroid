package app.tocata

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlaying(vm: PlayerViewModel, ui: Ui, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val s = vm.current
    var showQueue by remember { mutableStateOf(false) }
    var showEq by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    val frac = if (vm.durationMs > 0) (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f) else 0f
    val timerActive = vm.sleepEnd > System.currentTimeMillis()

    Column(
        Modifier.fillMaxSize().background(scheme.background)
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.KeyboardArrowDown, "Cerrar", tint = scheme.onBackground) }
            Spacer(Modifier.weight(1f))
            if (vm.queue.isNotEmpty()) {
                Text("${vm.queueIndex + 1} de ${vm.queue.size}", style = Ty.lcdSmall, color = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Cover(s, Modifier.fillMaxWidth().aspectRatio(1f), px = 720, corner = 6.dp)
        }

        Spacer(Modifier.height(16.dp))
        Text(
            s?.title ?: "Nada en reproducción", style = Ty.h2, color = scheme.onBackground,
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        Text(
            s?.artist ?: "", style = Ty.body, color = scheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(16.dp))

        // Pantalla tipo LCD
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(LcdBg).padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(formatTime(vm.positionMs), style = Ty.lcdBig, color = LcdText)
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text("-${formatTime(vm.durationMs - vm.positionMs)}", style = Ty.lcd, color = LcdDim)
                    Text("${trimSpeed(vm.speed)}x", style = Ty.lcdSmall, color = LcdDim)
                }
            }
            Spacer(Modifier.height(6.dp))
            SeekBar(frac, LcdDim.copy(alpha = 0.35f), Amber, onSeek = { vm.seekTo(it) })
        }

        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.toggleShuffle() }) {
                Icon(Icons.Filled.Shuffle, "Aleatorio", tint = if (vm.shuffle) Amber else scheme.onSurfaceVariant)
            }
            IconButton(onClick = { vm.previous() }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.SkipPrevious, "Anterior", tint = scheme.onBackground, modifier = Modifier.size(34.dp))
            }
            Box(
                Modifier.size(68.dp).clip(RoundedCornerShape(6.dp)).background(Amber).clickable { vm.togglePlay() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (vm.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (vm.isPlaying) "Pausar" else "Reproducir",
                    tint = OnAmber, modifier = Modifier.size(40.dp)
                )
            }
            IconButton(onClick = { vm.next() }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.SkipNext, "Siguiente", tint = scheme.onBackground, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = { vm.cycleRepeat() }) {
                Icon(
                    if (vm.repeat == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    "Repetir",
                    tint = if (vm.repeat == Player.REPEAT_MODE_OFF) scheme.onSurfaceVariant else Amber
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val fav = s != null && vm.isFav(s.key)
            IconButton(onClick = { s?.let { vm.toggleFav(it.key) } }) {
                Icon(
                    if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favorito",
                    tint = if (fav) Amber else scheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { s?.let { ui.addToList(listOf(it)) } }) {
                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, "Añadir a una lista", tint = scheme.onSurfaceVariant)
            }
            IconButton(onClick = { showQueue = true }) {
                Icon(Icons.AutoMirrored.Filled.QueueMusic, "Cola", tint = scheme.onSurfaceVariant)
            }
            IconButton(onClick = { showEq = true }) {
                Icon(Icons.Filled.Equalizer, "Ecualizador", tint = scheme.onSurfaceVariant)
            }
            IconButton(onClick = { showSpeed = true }) {
                Icon(Icons.Filled.Speed, "Velocidad", tint = if (vm.speed != 1f) Amber else scheme.onSurfaceVariant)
            }
            IconButton(onClick = { vm.refreshState(); showTimer = true }) {
                Icon(Icons.Filled.Timer, "Temporizador", tint = if (timerActive) Amber else scheme.onSurfaceVariant)
            }
        }
    }

    val sheetShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)

    if (showQueue) {
        ModalBottomSheet(
            onDismissRequest = { showQueue = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = scheme.surface, shape = sheetShape
        ) {
            Text("Cola de reproducción", style = Ty.h2, color = scheme.onSurface, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            val state = rememberLazyListState(initialFirstVisibleItemIndex = (vm.queueIndex - 2).coerceAtLeast(0))
            LazyColumn(state = state, modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
                itemsIndexed(vm.queue) { i, q ->
                    val cur = i == vm.queueIndex
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.jumpTo(i) }.padding(start = 20.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Cover(q, Modifier.size(40.dp), px = 100)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                q.title, style = Ty.row, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = if (cur) Amber else scheme.onSurface
                            )
                            Text(q.artist, style = Ty.sub, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { vm.removeFromQueue(i) }) {
                            Icon(Icons.Filled.Close, "Quitar de la cola", tint = scheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(8.dp))
        }
    }

    if (showEq) {
        LaunchedEffect(Unit) { vm.refreshState() }
        ModalBottomSheet(
            onDismissRequest = { showEq = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = scheme.surface, shape = sheetShape
        ) {
            EqualizerPanel(vm)
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }

    if (showSpeed) {
        AlertDialog(
            onDismissRequest = { showSpeed = false },
            title = { Text("Velocidad", style = Ty.h2) },
            text = {
                Column {
                    listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { v ->
                        TextButton(onClick = { vm.setSpeed(v); showSpeed = false }) {
                            Text("${trimSpeed(v)}x", color = if (vm.speed == v) Amber else scheme.onSurface, style = Ty.body)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSpeed = false }) { Text("Cerrar") } },
            containerColor = scheme.surface, shape = RoundedCornerShape(6.dp)
        )
    }

    if (showTimer) {
        AlertDialog(
            onDismissRequest = { showTimer = false },
            title = { Text("Temporizador de apagado", style = Ty.h2) },
            text = {
                Column {
                    if (timerActive) {
                        val min = ((vm.sleepEnd - System.currentTimeMillis()) / 60000L) + 1
                        Text("Se detendrá en $min min.", style = Ty.sub, color = scheme.onSurfaceVariant)
                    }
                    listOf(15, 30, 45, 60, 90).forEach { m ->
                        TextButton(onClick = { vm.setSleepTimer(m); showTimer = false }) { Text("$m minutos", style = Ty.body) }
                    }
                    if (timerActive) {
                        TextButton(onClick = { vm.setSleepTimer(0); showTimer = false }) { Text("Desactivar", style = Ty.body) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTimer = false }) { Text("Cerrar") } },
            containerColor = scheme.surface, shape = RoundedCornerShape(6.dp)
        )
    }
}

private fun trimSpeed(v: Float): String = if (v == v.toInt().toFloat()) "${v.toInt()}.0" else "$v"

private val presets: List<Pair<String, FloatArray>> = listOf(
    "Plano" to floatArrayOf(0f, 0f, 0f, 0f, 0f),
    "Graves" to floatArrayOf(0.8f, 0.5f, 0f, 0f, 0f),
    "Agudos" to floatArrayOf(0f, 0f, 0f, 0.5f, 0.8f),
    "Voz" to floatArrayOf(-0.3f, 0.2f, 0.6f, 0.4f, -0.1f),
    "Rock" to floatArrayOf(0.6f, 0.3f, -0.3f, 0.3f, 0.6f),
    "Pop" to floatArrayOf(-0.2f, 0.3f, 0.5f, 0.3f, -0.2f)
)

private fun presetLevels(e: EqState, curve: FloatArray): List<Int> {
    val n = e.levels.size
    return List(n) { i ->
        val idx = if (n <= 1) 0 else Math.round(i * (curve.size - 1).toFloat() / (n - 1))
        val f = curve[idx]
        val v = if (f >= 0f) f * e.max else -f * e.min
        v.toInt().coerceIn(e.min, e.max)
    }
}

private fun freqLabel(hz: Int): String =
    if (hz >= 1000) "%.1fk".format(hz / 1000f).replace(".0k", "k") else "$hz"

@Composable
private fun EqualizerPanel(vm: PlayerViewModel) {
    val scheme = MaterialTheme.colorScheme
    val e = vm.eq
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ecualizador", style = Ty.h2, color = scheme.onSurface, modifier = Modifier.weight(1f))
            if (e != null) {
                Switch(checked = e.enabled, onCheckedChange = { vm.setEq(e.levels, it) })
            }
        }
        if (e == null || e.levels.isEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                "El ecualizador aparece cuando empieza a sonar una canción. Si no aparece, tu dispositivo no lo permite.",
                style = Ty.body, color = scheme.onSurfaceVariant
            )
            return@Column
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { (name, curve) ->
                Btn(name) { vm.setEq(presetLevels(e, curve), true) }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            e.levels.forEachIndexed { i, level ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    VBand(
                        frac = (level - e.min).toFloat() / (e.max - e.min).coerceAtLeast(1),
                        onFrac = { f -> vm.setEqBand(i, (e.min + f * (e.max - e.min)).toInt()) },
                        modifier = Modifier.width(44.dp).height(170.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(freqLabel(e.freqs.getOrElse(i) { 0 }), style = Ty.lcdSmall, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}
