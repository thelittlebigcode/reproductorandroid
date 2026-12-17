package app.tocata

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

/** Acciones compartidas por las listas. Al reproducir se abre el casete. */
class Ui(
    val vm: PlayerViewModel,
    val addToList: (List<Song>) -> Unit,
    val openPlayer: () -> Unit
) {
    fun play(list: List<Song>, index: Int) {
        vm.playQueue(list, index)
        openPlayer()
    }

    fun shuffle(list: List<Song>) {
        vm.playShuffled(list)
        openPlayer()
    }
}

sealed interface Nav {
    data class Section(val index: Int) : Nav
    data class Det(val detail: Detail) : Nav
    data object Settings : Nav
    data object Search : Nav
}

private enum class SortBy(val label: String) { Title("Título"), Artist("Artista"), Added("Añadidas") }

private fun requiredPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33)
        arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.POST_NOTIFICATIONS)
    else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

private fun hasAudioPermission(ctx: Context): Boolean {
    val p = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    return ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun App(vm: PlayerViewModel) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    var granted by remember { mutableStateOf(hasAudioPermission(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasAudioPermission(ctx)
        if (granted) vm.reload()
    }
    LaunchedEffect(Unit) {
        if (granted) vm.reload() else launcher.launch(requiredPermissions())
    }

    val stack = remember { mutableStateListOf<Nav>() }
    var showNP by remember { mutableStateOf(false) }
    var addTarget by remember { mutableStateOf<List<Song>?>(null) }
    var splash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(1800)
        splash = false
    }
    val ui = remember(vm) { Ui(vm, { addTarget = it }, { showNP = true }) }
    val back: () -> Unit = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }

    BackHandler(showNP) { showNP = false }
    BackHandler(!showNP && stack.isNotEmpty()) { back() }

    Box(Modifier.fillMaxSize().background(pal.bg)) {
        Scaffold(
            containerColor = pal.bg,
            bottomBar = { MiniPlayer(vm) { showNP = true } }
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                val top = stack.lastOrNull()
                when {
                    !granted -> PermissionScreen { launcher.launch(requiredPermissions()) }
                    top == null -> HomeScreen(
                        ui,
                        onSection = { stack.add(Nav.Section(it)) },
                        onSettings = { stack.add(Nav.Settings) },
                        onSearch = { stack.add(Nav.Search) }
                    )
                    top is Nav.Section -> SectionScreen(ui, top.index, back) { stack.add(Nav.Det(it)) }
                    top is Nav.Det -> DetailScreen(ui, top.detail, back)
                    top is Nav.Settings -> SettingsScreen(vm, back)
                    else -> SearchScreen(ui, back)
                }
            }
        }

        AnimatedVisibility(
            visible = showNP,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            NowPlaying(vm, ui) { showNP = false }
        }

        AnimatedVisibility(visible = splash, exit = fadeOut(tween(500))) {
            SplashScreen()
        }
    }

    addTarget?.let { list -> AddToPlaylistDialog(vm, list) { addTarget = null } }
}

// ---------- Splash ----------

@Composable
private fun SplashScreen() {
    val pal = LocalPal.current
    var target by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { target = 1f }
    val p by animateFloatAsState(target, tween(1700, easing = LinearEasing), label = "splash")
    Column(
        Modifier.fillMaxSize().background(pal.bg).pointerInput(Unit) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CassetteView(true, p, null, Modifier.fillMaxWidth(0.72f), title = "Tocata")
        Spacer(Modifier.height(24.dp))
        Text("Tocata", style = Ty.h1, color = pal.ink)
        Text("tu música, a la antigua", style = Ty.label, color = pal.muted)
    }
}

// ---------- Mini reproductor ----------

@Composable
private fun MiniPlayer(vm: PlayerViewModel, onOpen: () -> Unit) {
    val s = vm.current ?: return
    val pal = LocalPal.current
    val frac = if (vm.durationMs > 0) (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f) else 0f
    Column(Modifier.fillMaxWidth().background(pal.surface).clickable(onClick = onOpen).navigationBarsPadding()) {
        Line()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CassetteView(vm.isPlaying, frac, null, Modifier.width(76.dp), detailed = false)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s.title, style = Ty.row, color = pal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(s.artist, style = Ty.sub, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { vm.togglePlay() }) {
                Icon(
                    if (vm.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    if (vm.isPlaying) "Pausar" else "Reproducir",
                    tint = pal.ink, modifier = Modifier.size(30.dp)
                )
            }
            IconButton(onClick = { vm.next() }) { Icon(Icons.Outlined.SkipNext, "Siguiente", tint = pal.ink) }
        }
    }
}

// ---------- Secciones ----------

@Composable
private fun SectionScreen(ui: Ui, index: Int, onBack: () -> Unit, onOpen: (Detail) -> Unit) {
    val titles = listOf("Recientes", "Canciones", "Álbumes", "Carpetas", "Listas")
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(titles[index.coerceIn(0, titles.lastIndex)], onBack)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (index) {
                0 -> RecentsTab(ui)
                1 -> SongsTab(ui)
                2 -> AlbumsTab(ui.vm) { onOpen(Detail.OfAlbum(it)) }
                3 -> FoldersTab(ui.vm) { onOpen(Detail.OfFolder(it)) }
                else -> PlaylistsTab(ui.vm) { onOpen(Detail.OfPlaylist(it)) }
            }
        }
    }
}

@Composable
private fun SongMenu(
    ui: Ui,
    song: Song,
    dismiss: () -> Unit,
    extra: (@Composable (Song, () -> Unit) -> Unit)?
) {
    MenuItem("Reproducir a continuación") { ui.vm.playNext(song); dismiss() }
    MenuItem("Añadir a la cola") { ui.vm.addToQueue(song); dismiss() }
    MenuItem("Añadir a una lista") { ui.addToList(listOf(song)); dismiss() }
    MenuItem(if (ui.vm.isFav(song.key)) "Quitar de favoritos" else "Añadir a favoritos") {
        ui.vm.toggleFav(song.key); dismiss()
    }
    extra?.invoke(song, dismiss)
}

@Composable
private fun ActionBar(ui: Ui, songs: List<Song>, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Btn("Reproducir", Icons.Outlined.PlayArrow, filled = true) { ui.play(songs, 0) }
        Btn("Aleatorio", Icons.Outlined.Shuffle) { ui.shuffle(songs) }
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
private fun SongList(
    ui: Ui,
    songs: List<Song>,
    emptyTitle: String = "No hay canciones",
    emptyBody: String = "",
    showActions: Boolean = false,
    header: (@Composable () -> Unit)? = null,
    extraMenu: (@Composable (Song, () -> Unit) -> Unit)? = null
) {
    if (songs.isEmpty() && header == null) {
        Empty(emptyTitle, emptyBody)
        return
    }
    val currentKey = ui.vm.current?.key
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 8.dp)) {
        if (header != null) item { header() }
        if (showActions && songs.isNotEmpty()) item { ActionBar(ui, songs) }
        itemsIndexed(songs, key = { i, s -> "$i:${s.key}" }) { i, s ->
            SongRow(
                song = s,
                current = s.key == currentKey,
                onClick = { ui.play(songs, i) },
                menu = { dismiss -> SongMenu(ui, s, dismiss, extraMenu) }
            )
        }
    }
}

@Composable
private fun RecentsTab(ui: Ui) {
    SongList(ui, ui.vm.recentSongs(), "Aún no hay nada reciente", "Lo que escuches aparecerá aquí.")
}

@Composable
private fun SongsTab(ui: Ui) {
    val vm = ui.vm
    val pal = LocalPal.current
    var sort by remember { mutableStateOf(SortBy.Title) }
    val sorted = remember(vm.songs, sort) {
        when (sort) {
            SortBy.Title -> vm.songs
            SortBy.Artist -> vm.songs.sortedBy { it.artist.lowercase() }
            SortBy.Added -> vm.songs.sortedByDescending { it.addedSec }
        }
    }
    if (vm.loaded && vm.songs.isEmpty()) {
        Empty("No se encontró música", "Copia archivos mp3, wav, m4a o mp4 al teléfono y actualiza la biblioteca.") {
            Btn("Actualizar biblioteca", Icons.Outlined.Refresh, filled = true) { vm.reload() }
        }
        return
    }
    if (vm.loading && vm.songs.isEmpty()) {
        Empty("Leyendo tu música…", "")
        return
    }
    SongList(
        ui, sorted, header = {
            Column {
                ActionBar(ui, sorted) {
                    Btn(sort.label, Icons.AutoMirrored.Outlined.Sort) {
                        sort = SortBy.values()[(sort.ordinal + 1) % SortBy.values().size]
                    }
                }
                Text(
                    "${sorted.size} canciones", style = Ty.counterSmall, color = pal.muted,
                    modifier = Modifier.padding(start = 16.dp, bottom = 4.dp)
                )
            }
        }
    )
}

@Composable
private fun AlbumsTab(vm: PlayerViewModel, onOpen: (Long) -> Unit) {
    val pal = LocalPal.current
    if (vm.albums.isEmpty()) {
        Empty("Sin álbumes", "Los álbumes se forman con las etiquetas de tus archivos de audio.")
        return
    }
    LazyVerticalGrid(
        GridCells.Fixed(2),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        items(vm.albums, key = { it.id }) { a ->
            Column(Modifier.clickable { onOpen(a.id) }) {
                Cover(a.songs.first(), Modifier.fillMaxWidth().aspectRatio(1f), px = 400)
                Spacer(Modifier.height(8.dp))
                Text(a.name, style = Ty.row, color = pal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(a.artist, style = Ty.sub, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun FoldersTab(vm: PlayerViewModel, onOpen: (String) -> Unit) {
    val pal = LocalPal.current
    if (vm.folders.isEmpty()) {
        Empty("Sin carpetas", "")
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(vm.folders.size) { i ->
            val f = vm.folders[i]
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(f.path) }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Folder, null, tint = pal.ink, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(f.name, style = Ty.row, color = pal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(f.path, style = Ty.sub, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("${f.songs.size}", style = Ty.counter, color = pal.muted)
            }
        }
    }
}

@Composable
private fun PlaylistsTab(vm: PlayerViewModel, onOpen: (String) -> Unit) {
    val pal = LocalPal.current
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Playlist?>(null) }
    var deleting by remember { mutableStateOf<Playlist?>(null) }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(Modifier.padding(16.dp)) {
                Btn("Nueva lista", Icons.Outlined.Add, filled = true) { creating = true }
            }
        }
        item {
            PlaylistRow("Favoritos", vm.favs.size, Icons.Outlined.Favorite, onClick = { onOpen(FAV_ID) }, menu = null)
        }
        items(vm.playlists.size) { i ->
            val p = vm.playlists[i]
            PlaylistRow(p.name, p.keys.size, Icons.AutoMirrored.Outlined.QueueMusic, onClick = { onOpen(p.id) }) { dismiss ->
                MenuItem("Cambiar nombre") { dismiss(); renaming = p }
                MenuItem("Eliminar lista") { dismiss(); deleting = p }
            }
        }
        if (vm.playlists.isEmpty()) {
            item {
                Text(
                    "Crea una lista y añade canciones desde el menú de cada una.",
                    style = Ty.sub, color = pal.muted, modifier = Modifier.padding(16.dp)
                )
            }
        }
    }

    if (creating) NameDialog("Nueva lista", "", "Crear", { vm.createPlaylist(it); creating = false }) { creating = false }
    renaming?.let { p ->
        NameDialog("Cambiar nombre", p.name, "Guardar", { vm.renamePlaylist(p.id, it); renaming = null }) { renaming = null }
    }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("¿Eliminar \"${p.name}\"?", style = Ty.h2) },
            text = { Text("Las canciones no se borran del teléfono.", style = Ty.body) },
            confirmButton = { TBtn("Eliminar") { vm.deletePlaylist(p.id); deleting = null } },
            dismissButton = { TBtn("Cancelar") { deleting = null } },
            containerColor = pal.surface,
            shape = RoundedCornerShape(6.dp)
        )
    }
}

@Composable
private fun PlaylistRow(
    name: String,
    count: Int,
    icon: ImageVector,
    onClick: () -> Unit,
    menu: (@Composable (dismiss: () -> Unit) -> Unit)?
) {
    val pal = LocalPal.current
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(46.dp).background(pal.accent, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = pal.onAccent) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = Ty.row, color = pal.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (count == 1) "1 canción" else "$count canciones", style = Ty.sub, color = pal.muted)
        }
        if (menu != null) {
            Box {
                IconButton(onClick = { open = true }) { Icon(Icons.Outlined.MoreVert, "Más opciones", tint = pal.muted) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    menu { open = false }
                }
            }
        } else Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun DetailScreen(ui: Ui, d: Detail, onBack: () -> Unit) {
    val songs = ui.vm.songsOf(d)
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(ui.vm.titleOf(d), onBack)
        val playlistId = (d as? Detail.OfPlaylist)?.id?.takeIf { it != FAV_ID }
        val removeItem: @Composable (Song, () -> Unit) -> Unit = { s, dismiss ->
            if (playlistId != null) {
                MenuItem("Quitar de la lista") { ui.vm.removeFromPlaylist(playlistId, s.key); dismiss() }
            } else {
                MenuItem("Quitar de favoritos") { ui.vm.toggleFav(s.key); dismiss() }
            }
        }
        val extra = if (d is Detail.OfPlaylist) removeItem else null
        Box(Modifier.weight(1f).fillMaxWidth()) {
            SongList(
                ui, songs, emptyTitle = "Esta lista está vacía",
                emptyBody = "Añade canciones desde el menú de cada una.",
                showActions = true, extraMenu = extra
            )
        }
    }
}

@Composable
private fun SearchScreen(ui: Ui, onBack: () -> Unit) {
    val pal = LocalPal.current
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Volver", tint = pal.ink)
            }
            BasicTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                textStyle = Ty.body.copy(color = pal.ink),
                cursorBrush = SolidColor(pal.ink),
                modifier = Modifier.weight(1f).focusRequester(focus),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) Text("Buscar canciones, artistas, álbumes", style = Ty.body, color = pal.muted)
                        inner()
                    }
                }
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, "Borrar", tint = pal.muted) }
            }
        }
        Line()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val results = remember(query, ui.vm.songs) { ui.vm.search(query) }
            if (query.isBlank()) Empty("Busca en tu música", "Escribe un título, artista o álbum.")
            else SongList(ui, results, emptyTitle = "Sin resultados", emptyBody = "Prueba con otra palabra.")
        }
    }
}

// ---------- Diálogos ----------

@Composable
fun NameDialog(title: String, initial: String, confirm: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val pal = LocalPal.current
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = Ty.h2) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                placeholder = { Text("Nombre de la lista") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = pal.ink, unfocusedBorderColor = pal.line,
                    focusedTextColor = pal.ink, unfocusedTextColor = pal.ink, cursorColor = pal.ink
                )
            )
        },
        confirmButton = { TBtn(confirm) { if (text.isNotBlank()) onConfirm(text) } },
        dismissButton = { TBtn("Cancelar", onDismiss) },
        containerColor = pal.surface,
        shape = RoundedCornerShape(6.dp)
    )
}

@Composable
fun AddToPlaylistDialog(vm: PlayerViewModel, songs: List<Song>, onDismiss: () -> Unit) {
    val pal = LocalPal.current
    var creating by remember { mutableStateOf(false) }
    val keys = songs.map { it.key }
    if (creating) {
        NameDialog("Nueva lista", "", "Crear y añadir", {
            vm.createPlaylist(it, keys)
            Toast.makeText(vm.getApplication<android.app.Application>(), "Añadido a \"$it\"", Toast.LENGTH_SHORT).show()
            onDismiss()
        }) { creating = false }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir a una lista", style = Ty.h2) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                TBtn("Nueva lista…") { creating = true }
                vm.playlists.forEach { p ->
                    TBtn(p.name) { vm.addToPlaylist(p.id, keys); onDismiss() }
                }
            }
        },
        confirmButton = { TBtn("Cerrar", onDismiss) },
        containerColor = pal.surface,
        shape = RoundedCornerShape(6.dp)
    )
}

// ---------- Estados vacíos y permisos ----------

@Composable
fun Empty(title: String, body: String, action: (@Composable () -> Unit)? = null) {
    val pal = LocalPal.current
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, style = Ty.h2, color = pal.ink)
        if (body.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(body, style = Ty.body, color = pal.muted)
        }
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

@Composable
private fun PermissionScreen(onGrant: () -> Unit) {
    Empty(
        "Tocata necesita leer tu música",
        "Solo se leen los archivos de audio del teléfono. No se envía nada a internet."
    ) { Btn("Permitir acceso", filled = true, onClick = onGrant) }
}
