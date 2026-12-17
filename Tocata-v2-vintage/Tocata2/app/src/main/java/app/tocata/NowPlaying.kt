package app.tocata

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player

/** Reproductor completo: el casete gira mientras suena la canción. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlaying(vm: PlayerViewModel, ui: Ui, onClose: () -> Unit) {
    val pal = LocalPal.current
    val s = vm.current
    var showQueue by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    val frac = if (vm.durationMs > 0) (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f) else 0f
    val timerActive = vm.sleepEnd > System.currentTimeMillis()

    Column(
        Modifier
            .fillMaxSize()
            .background(pal.bg)
            .pointerInput(Unit) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Outlined.KeyboardArrowDown, "Cerrar", tint = pal.ink) }
            Spacer(Modifier.weight(1f))
            if (vm.queue.isNotEmpty()) {
                Text("${vm.queueIndex + 1} / ${vm.queue.size}", style = Ty.counterSmall, color = pal.muted)
            }
            Spacer(Modifier.width(12.dp))
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            CassetteView(vm.isPlaying, frac, s, Modifier.fillMaxWidth())
        }

        Spacer(Modifier.height(18.dp))
        Text(
            s?.title ?: "Nada en reproducción", style = Ty.h2, color = pal.ink,
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        Text(s?.artist ?: "", style = Ty.body, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)

        Spacer(Modifier.height(12.dp))
        SeekBar(frac, onSeek = { vm.seekTo(it) })
        Row(Modifier.fillMaxWidth()) {
            Text(formatTime(vm.positionMs), style = Ty.counter, color = pal.ink)
            Spacer(Modifier.weight(1f))
            Text("-${formatTime(vm.durationMs - vm.positionMs)}", style = Ty.counter, color = pal.muted)
        }

        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.toggleShuffle() }) {
                Icon(Icons.Outlined.Shuffle, "Aleatorio", tint = if (vm.shuffle) pal.ink else pal.muted.copy(alpha = 0.6f))
            }
            IconButton(onClick = { vm.previous() }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Outlined.SkipPrevious, "Anterior", tint = pal.ink, modifier = Modifier.size(34.dp))
            }
            Box(
                Modifier.size(68.dp).clip(RoundedCornerShape(6.dp)).background(pal.accent).clickable { vm.togglePlay() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (vm.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    if (vm.isPlaying) "Pausar" else "Reproducir",
                    tint = pal.onAccent, modifier = Modifier.size(40.dp)
                )
            }
            IconButton(onClick = { vm.next() }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Outlined.SkipNext, "Siguiente", tint = pal.ink, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = { vm.cycleRepeat() }) {
                Icon(
                    if (vm.repeat == Player.REPEAT_MODE_ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                    "Repetir",
                    tint = if (vm.repeat == Player.REPEAT_MODE_OFF) pal.muted.copy(alpha = 0.6f) else pal.ink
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
                    if (fav) Icons.Filled.Favorite else Icons.Outlined.Favorite, "Favorito",
                    tint = if (fav) pal.ink else pal.muted
                )
            }
            IconButton(onClick = { s?.let { ui.addToList(listOf(it)) } }) {
                Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, "Añadir a una lista", tint = pal.muted)
            }
            IconButton(onClick = { showQueue = true }) {
                Icon(Icons.AutoMirrored.Outlined.QueueMusic, "Cola", tint = pal.muted)
            }
            IconButton(onClick = { showSpeed = true }) {
                Icon(Icons.Outlined.Speed, "Velocidad", tint = if (vm.speed != 1f) pal.ink else pal.muted)
            }
            IconButton(onClick = { vm.refreshState(); showTimer = true }) {
                Icon(Icons.Outlined.Timer, "Temporizador", tint = if (timerActive) pal.ink else pal.muted)
            }
        }
    }

    if (showQueue) {
        ModalBottomSheet(
            onDismissRequest = { showQueue = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = pal.surface,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
        ) {
            Text(
                "Cola de reproducción", style = Ty.h2, color = pal.ink,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            val state = rememberLazyListState(initialFirstVisibleItemIndex = (vm.queueIndex - 2).coerceAtLeast(0))
            LazyColumn(state = state, modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
                itemsIndexed(vm.queue) { i, q ->
                    val cur = i == vm.queueIndex
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.jumpTo(i) }
                            .padding(start = 20.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Cover(q, Modifier.size(40.dp), px = 100)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                q.title,
                                style = Ty.row.copy(fontWeight = if (cur) FontWeight.Bold else FontWeight.Medium),
                                color = pal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(q.artist, style = Ty.sub, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { vm.removeFromQueue(i) }) {
                            Icon(Icons.Outlined.Close, "Quitar de la cola", tint = pal.muted)
                        }
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(8.dp))
        }
    }

    if (showSpeed) {
        AlertDialog(
            onDismissRequest = { showSpeed = false },
            title = { Text("Velocidad", style = Ty.h2) },
            text = {
                Column {
                    listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { v ->
                        val sel = vm.speed == v
                        TextButton(onClick = { vm.setSpeed(v); showSpeed = false }) {
                            Text(
                                (if (sel) "• " else "") + "${trimSpeed(v)}x",
                                style = Ty.body.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal),
                                color = pal.ink
                            )
                        }
                    }
                }
            },
            confirmButton = { TBtn("Cerrar") { showSpeed = false } },
            containerColor = pal.surface, shape = RoundedCornerShape(6.dp)
        )
    }

    if (showTimer) {
        AlertDialog(
            onDismissRequest = { showTimer = false },
            title = { Text("Apagar en…", style = Ty.h2) },
            text = {
                Column {
                    if (timerActive) {
                        val min = ((vm.sleepEnd - System.currentTimeMillis()) / 60000L) + 1
                        Text("Se detendrá en $min min.", style = Ty.sub, color = pal.muted)
                    }
                    listOf(15, 30, 45, 60, 90).forEach { m ->
                        TBtn("$m minutos") { vm.setSleepTimer(m); showTimer = false }
                    }
                    if (timerActive) TBtn("Desactivar") { vm.setSleepTimer(0); showTimer = false }
                }
            },
            confirmButton = { TBtn("Cerrar") { showTimer = false } },
            containerColor = pal.surface, shape = RoundedCornerShape(6.dp)
        )
    }
}

private fun trimSpeed(v: Float): String = if (v == v.toInt().toFloat()) "${v.toInt()}.0" else "$v"
