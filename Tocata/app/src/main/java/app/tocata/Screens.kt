package app.tocata

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.core.content.ContextCompat

/** Acciones compartidas por las listas. */
class Ui(val vm: PlayerViewModel, val addToList: (List<Song>) -> Unit)

private val tabLabels = listOf("Recientes", "Canciones", "Álbumes", "Carpetas", "Listas")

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
    val scheme = MaterialTheme.colorScheme
    var granted by remember { mutableStateOf(hasAudioPermission(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasAudioPermission(ctx)
        if (granted) vm.reload()
    }
    LaunchedEffect(Unit) {
        if (granted) vm.reload() else launcher.launch(requiredPermissions())
    }

    var tab by rememberSaveable { mutableIntStateOf(1) }
    var detail by remember { mutableStateOf<Detail?>(null) }
    var showNP by rememberSaveable { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var addTarget by remember { mutableStateOf<List<Song>?>(null) }
    val ui = remember(vm) { Ui(vm) { addTarget = it } }

    BackHandler(showNP) { showNP = false }
    BackHandler(!showNP && searching) {
        searching = false
        query = ""
    }
    BackHandler(!showNP && !searching && detail != null) { detail = null }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = scheme.background,
            topBar = {
                if (detail == null) {
                    TopBar(
                        vm = vm, tab = tab, onTab = { tab = it },
                        searching = searching, query = query,
                        onQuery = { query = it },
                        onSearching = {
                            searching = it
                            if (!it) query = ""
                        }
                    )
                } else {
                    Box(Modifier.statusBarsPadding())
                }
            },
            bottomBar = { MiniPlayer(vm) { showNP = true } }
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                val d = detail
                when {
                    !granted -> PermissionScreen { launcher.launch(requiredPermissions()) }
                    searching -> {
                        val results = remember(query, vm.songs) { vm.search(query) }
                        if (query.isBlank()) Empty("Busca en tu música", "Escribe un título, artista o álbum.")
                        else SongList(ui, results, emptyTitle = "Sin resultados", emptyBody = "Prueba con otra palabra.")
                    }
                    d != null -> DetailScreen(ui, d, onBack = { detail = null })
                    else -> when (tab) {
                        0 -> RecentsTab(ui)
                        1 -> SongsTab(ui)
                        2 -> AlbumsTab(vm) { detail = Detail.OfAlbum(it) }
                        3 -> FoldersTab(vm) { detail = Detail.OfFolder(it) }
                        else -> PlaylistsTab(vm) { detail = Detail.OfPlaylist(it) }
                    }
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
    }

    addTarget?.let { list ->
        AddToPlaylistDialog(vm, list) { addTarget = null }
    }
}

// ---------- Barra superior ----------

@Composable
private fun TopBar(
    vm: PlayerViewModel,
    tab: Int,
    onTab: (Int) -> Unit,
    searching: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    onSearching: (Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (searching) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    singleLine = true,
                    textStyle = Ty.body.copy(color = scheme.onBackground),
                    cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    decorationBox = { inner ->
                        Box {
                            if (query.isEmpty()) Text("Buscar canciones, artistas, álbumes", style = Ty.body, color = scheme.onSurfaceVariant)
                            inner()
                        }
                    }
                )
                IconButton(onClick = { onSearching(false) }) {
                    Icon(Icons.Filled.Close, "Cerrar búsqueda", tint = scheme.onBackground)
                }
            } else {
                Text("Tocata", style = Ty.h1, color = scheme.onBackground, modifier = Modifier.weight(1f))
                IconButton(onClick = { onSearching(true) }) {
                    Icon(Icons.Filled.Search, "Buscar", tint = scheme.onBackground)
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Filled.MoreVert, "Más opciones", tint = scheme.onBackground)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        MenuItem("Actualizar biblioteca") {
                            menu = false
                            vm.reload()
                        }
                        MenuItem(if (vm.includeVideo) "Videos mp4: incluidos" else "Videos mp4: ocultos") {
                            menu = false
                            vm.setIncludeVideo(!vm.includeVideo)
                        }
                    }
                }
            }
        }
        if (!searching) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                tabLabels.forEachIndexed { i, label ->
                    val sel = i == tab
                    Box(Modifier.clickable { onTab(i) }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(
                            label, style = Ty.tab,
                            color = if (sel) scheme.onBackground else scheme.onSurfaceVariant
                        )
                        if (sel) {
                            Box(Modifier.matchParentSize()) {
                                Box(
                                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp)
                                        .background(scheme.primary)
                                )
                            }
                        }
                    }
                }
            }
        }
        Line()
    }
}

// ---------- Mini reproductor ----------

@Composable
private fun MiniPlayer(vm: PlayerViewModel, onOpen: () -> Unit) {
    val s = vm.current ?: return
    val frac = if (vm.durationMs > 0) (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f) else 0f
    Column(Modifier.fillMaxWidth().background(LcdBg).clickable(onClick = onOpen).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(LcdDim.copy(alpha = 0.35f))) {
            Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(Amber))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(s, Modifier.size(44.dp), px = 120, corner = 2.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s.title, style = Ty.row, color = LcdText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${formatTime(vm.positionMs)} / ${formatTime(vm.durationMs)}", style = Ty.lcdSmall, color = LcdDim)
            }
            IconButton(onClick = { vm.previous() }) { Icon(Icons.Filled.SkipPrevious, "Anterior", tint = LcdText) }
            IconButton(onClick = { vm.togglePlay() }) {
                Icon(if (vm.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (vm.isPlaying) "Pausar" else "Reproducir", tint = Amber, modifier = Modifier.size(32.dp))
            }
            IconButton(onClick = { vm.next() }) { Icon(Icons.Filled.SkipNext, "Siguiente", tint = LcdText) }
        }
    }
}

// ---------- Listas de canciones ----------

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
        Btn("Reproducir", Icons.Filled.PlayArrow, filled = true) { ui.vm.playQueue(songs, 0) }
        Btn("Aleatorio", Icons.Filled.Shuffle) { ui.vm.playShuffled(songs) }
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
        if (showActions) item { ActionBar(ui, songs) }
        itemsIndexed(songs, key = { i, s -> "$i:${s.key}" }) { i, s ->
            SongRow(
                song = s,
                current = s.key == currentKey,
                onClick = { ui.vm.playQueue(songs, i) },
                menu = { dismiss -> SongMenu(ui, s, dismiss, extraMenu) }
            )
        }
    }
}

@Composable
private fun RecentsTab(ui: Ui) {
    val list = ui.vm.recentSongs()
    SongList(ui, list, "Aún no hay nada reciente", "Lo que escuches aparecerá aquí.")
}

@Composable
private fun SongsTab(ui: Ui) {
    val vm = ui.vm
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
            Btn("Actualizar biblioteca", Icons.Filled.Refresh, filled = true) { vm.reload() }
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
                    Btn(sort.label, Icons.AutoMirrored.Filled.Sort) {
                        sort = SortBy.values()[(sort.ordinal + 1) % SortBy.values().size]
                    }
                }
                Text(
                    "${sorted.size} canciones", style = Ty.sub, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, bottom = 4.dp)
                )
            }
        }
    )
}

@Composable
private fun AlbumsTab(vm: PlayerViewModel, onOpen: (Long) -> Unit) {
    val scheme = MaterialTheme.colorScheme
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
                Text(a.name, style = Ty.row, color = scheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(a.artist, style = Ty.sub, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun FoldersTab(vm: PlayerViewModel, onOpen: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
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
                Icon(Icons.Filled.Folder, null, tint = scheme.primary, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(f.name, style = Ty.row, color = scheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(f.path, style = Ty.sub, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("${f.songs.size}", style = Ty.lcd, color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PlaylistsTab(vm: PlayerViewModel, onOpen: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Playlist?>(null) }
    var deleting by remember { mutableStateOf<Playlist?>(null) }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(Modifier.padding(16.dp)) {
                Btn("Nueva lista", Icons.Filled.Add, filled = true) { creating = true }
            }
        }
        item {
            PlaylistRow("Favoritos", vm.favs.size, Icons.Filled.Favorite, onClick = { onOpen(FAV_ID) }, menu = null)
        }
        items(vm.playlists.size) { i ->
            val p = vm.playlists[i]
            PlaylistRow(p.name, p.keys.size, Icons.AutoMirrored.Filled.QueueMusic, onClick = { onOpen(p.id) }) { dismiss ->
                MenuItem("Cambiar nombre") { dismiss(); renaming = p }
                MenuItem("Eliminar lista") { dismiss(); deleting = p }
            }
        }
        if (vm.playlists.isEmpty()) {
            item {
                Text(
                    "Crea una lista y añade canciones desde el menú de cada una.",
                    style = Ty.sub, color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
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
            confirmButton = { TextButton(onClick = { vm.deletePlaylist(p.id); deleting = null }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } },
            containerColor = scheme.surface,
            shape = RoundedCornerShape(6.dp)
        )
    }
}

@Composable
private fun PlaylistRow(
    name: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    menu: (@Composable (dismiss: () -> Unit) -> Unit)?
) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(46.dp).background(scheme.surfaceVariant, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = scheme.primary) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = Ty.row, color = scheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (count == 1) "1 canción" else "$count canciones", style = Ty.sub, color = scheme.onSurfaceVariant)
        }
        if (menu != null) {
            Box {
                IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, "Más opciones", tint = scheme.onSurfaceVariant) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) { menu { open = false } }
            }
        } else Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun DetailScreen(ui: Ui, d: Detail, onBack: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val songs = ui.vm.songsOf(d)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = scheme.onBackground) }
            Column(Modifier.weight(1f)) {
                Text(ui.vm.titleOf(d), style = Ty.h2, color = scheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (songs.size == 1) "1 canción" else "${songs.size} canciones", style = Ty.sub, color = scheme.onSurfaceVariant)
            }
        }
        Line()
        val playlistId = (d as? Detail.OfPlaylist)?.id?.takeIf { it != FAV_ID }
        val removeItem: @Composable (Song, () -> Unit) -> Unit = { s, dismiss ->
            if (playlistId != null) {
                MenuItem("Quitar de la lista") { ui.vm.removeFromPlaylist(playlistId, s.key); dismiss() }
            } else {
                MenuItem("Quitar de favoritos") { ui.vm.toggleFav(s.key); dismiss() }
            }
        }
        val extra = if (d is Detail.OfPlaylist) removeItem else null
        SongList(
            ui, songs, emptyTitle = "Esta lista está vacía",
            emptyBody = "Añade canciones desde el menú de cada una.",
            showActions = true, extraMenu = extra
        )
    }
}

// ---------- Diálogos ----------

@Composable
fun NameDialog(title: String, initial: String, confirm: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = Ty.h2) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                placeholder = { Text("Nombre de la lista") }
            )
        },
        confirmButton = { TextButton(onClick = { if (text.isNotBlank()) onConfirm(text) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(6.dp)
    )
}

@Composable
fun AddToPlaylistDialog(vm: PlayerViewModel, songs: List<Song>, onDismiss: () -> Unit) {
    var creating by remember { mutableStateOf(false) }
    val keys = songs.map { it.key }
    if (creating) {
        NameDialog("Nueva lista", "", "Crear y añadir", {
            val id = vm.createPlaylist(it, keys)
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
                TextButton(onClick = { creating = true }) { Text("Nueva lista…") }
                vm.playlists.forEach { p ->
                    TextButton(onClick = { vm.addToPlaylist(p.id, keys); onDismiss() }) {
                        Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(6.dp)
    )
}

// ---------- Estados vacíos y permisos ----------

@Composable
private fun Empty(title: String, body: String, action: (@Composable () -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, style = Ty.h2, color = scheme.onBackground)
        if (body.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(body, style = Ty.body, color = scheme.onSurfaceVariant)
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
