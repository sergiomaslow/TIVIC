package mx.carrusel.sonoro

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class SongMenu(val song: Song, val playlistIndex: Int?)

/** Pantalla vertical: lista de canciones, playlists y carpetas. */
@Composable
fun HomeScreen(c: PlayerController, onOpenPlayer: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var openList by remember { mutableStateOf<Int?>(null) }
    var menu by remember { mutableStateOf<SongMenu?>(null) }
    var addTo by remember { mutableStateOf<Song?>(null) }
    var newList by remember { mutableStateOf<Song?>(null) }
    var newListOpen by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<Song?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Encabezado
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Label("biblioteca")
                Text("Carrusel", style = thin(34.sp))
            }
            Label(if (c.scanning) "buscando…" else "${c.songs.size} pistas")
        }

        // Búsqueda
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(color = Palette.Text, fontSize = 15.sp),
            cursorBrush = SolidColor(Palette.Accent),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            decorationBox = { inner ->
                Column {
                    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        if (query.isEmpty()) Text("BUSCAR", style = mono(12.sp))
                        inner()
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Line))
                }
            },
        )

        // Pestañas
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            val names = listOf("Canciones", "Playlists", "Carpetas")
            names.forEachIndexed { i, name ->
                Column(
                    Modifier.clickable {
                        tab = i
                        openList = null
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(name.uppercase(), style = mono(11.sp, if (tab == i) Palette.Accent else Palette.Muted))
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier
                            .width(20.dp)
                            .height(2.dp)
                            .background(if (tab == i) Palette.Accent else Color0)
                    )
                }
            }
        }

        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> {
                    val q = query.trim().lowercase()
                    val list = remember(c.songs, q) {
                        if (q.isEmpty()) c.songs
                        else c.songs.filter {
                            it.title.lowercase().contains(q) ||
                                it.artist.lowercase().contains(q) ||
                                it.album.lowercase().contains(q)
                        }
                    }
                    if (list.isEmpty()) {
                        EmptyLibrary(c)
                    } else {
                        SongList(c, list, onMore = { menu = SongMenu(it, null) })
                    }
                }

                1 -> {
                    val index = openList
                    val pl = if (index != null) c.playlists.getOrNull(index) else null
                    if (pl == null) {
                        Column(Modifier.fillMaxSize()) {
                            Row(
                                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Chip("Nueva playlist") {
                                    newList = null
                                    newListOpen = true
                                }
                            }
                            if (c.playlists.isEmpty()) {
                                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        "Aún no tienes playlists. Crea una y agrégale canciones desde el botón ⋯ de cada una.",
                                        style = thin(15.sp, Palette.Muted),
                                    )
                                }
                            } else {
                                LazyColumn(Modifier.fillMaxSize()) {
                                    itemsIndexed(c.playlists) { i, p ->
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .clickable { openList = i }
                                                .padding(horizontal = 20.dp, vertical = 14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(p.name, style = thin(18.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                            Label("${p.ids.size} pistas")
                                        }
                                        Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Line))
                                    }
                                }
                            }
                        }
                    } else {
                        val songs = c.songsOf(pl)
                        Column(Modifier.fillMaxSize()) {
                            Row(
                                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Chip("‹ Volver") { openList = null }
                                Chip("Reproducir") { c.play(songs, 0) }
                                Chip("Borrar") {
                                    c.deletePlaylist(index!!)
                                    openList = null
                                }
                            }
                            Text(
                                pl.name,
                                style = thin(24.sp),
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                            )
                            if (songs.isEmpty()) {
                                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                                    Text("Esta playlist está vacía.", style = thin(15.sp, Palette.Muted))
                                }
                            } else {
                                SongList(c, songs, onMore = { menu = SongMenu(it, index) })
                            }
                        }
                    }
                }

                else -> {
                    Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Label("Carpetas con música")
                            Chip("Buscar de nuevo") { c.reload() }
                        }
                        LazyColumn(Modifier.fillMaxSize()) {
                            itemsIndexed(c.folders) { _, f ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(f.first, style = TextStyle(color = Palette.Text, fontSize = 14.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Label("${f.second} canciones")
                                    }
                                    Switch(
                                        checked = c.isFolderIncluded(f.first),
                                        onCheckedChange = { c.setFolderIncluded(f.first, it) },
                                    )
                                }
                                Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Line))
                            }
                        }
                    }
                }
            }
        }

        MiniPlayer(c, onOpenPlayer)
    }

    // ---- Diálogos ----
    val m = menu
    if (m != null) {
        AlertDialog(
            onDismissRequest = { menu = null },
            containerColor = Palette.Surface,
            title = { Text(m.song.title, style = thin(18.sp), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    MenuOption("Reproducir a continuación") {
                        c.playNext(m.song)
                        menu = null
                    }
                    MenuOption("Agregar a la cola") {
                        c.enqueue(m.song)
                        menu = null
                    }
                    MenuOption("Agregar a una playlist") {
                        addTo = m.song
                        menu = null
                    }
                    MenuOption("Editar título, artista y álbum") {
                        edit = m.song
                        menu = null
                    }
                    if (m.playlistIndex != null) {
                        MenuOption("Quitar de esta playlist") {
                            c.removeFromPlaylist(m.playlistIndex, m.song.id)
                            menu = null
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { menu = null }) { Text("CERRAR", style = mono(11.sp, Palette.Accent)) } },
        )
    }

    val target = addTo
    if (target != null) {
        AlertDialog(
            onDismissRequest = { addTo = null },
            containerColor = Palette.Surface,
            title = { Text("Agregar a playlist", style = thin(18.sp)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    c.playlists.forEachIndexed { i, p ->
                        MenuOption(p.name) {
                            c.addToPlaylist(i, target)
                            addTo = null
                        }
                    }
                    MenuOption("＋ Nueva playlist") {
                        newList = target
                        newListOpen = true
                        addTo = null
                    }
                }
            },
            confirmButton = { TextButton(onClick = { addTo = null }) { Text("CANCELAR", style = mono(11.sp, Palette.Accent)) } },
        )
    }

    if (newListOpen) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newListOpen = false },
            containerColor = Palette.Surface,
            title = { Text("Nueva playlist", style = thin(18.sp)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Nombre") },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    c.createPlaylist(name, newList)
                    newListOpen = false
                    newList = null
                }) { Text("CREAR", style = mono(11.sp, Palette.Accent)) }
            },
            dismissButton = { TextButton(onClick = { newListOpen = false }) { Text("CANCELAR", style = mono(11.sp)) } },
        )
    }

    val editing = edit
    if (editing != null) {
        EditMetaDialog(c, editing, onClose = { edit = null })
    }
}

@Composable
private fun MenuOption(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = TextStyle(color = Palette.Text, fontSize = 15.sp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
    )
}

/** Cambia título, artista y álbum. Se guarda dentro de la app y no modifica el archivo de música. */
@Composable
fun EditMetaDialog(c: PlayerController, song: Song, onClose: () -> Unit) {
    var title by remember(song.id) { mutableStateOf(song.title) }
    var artist by remember(song.id) { mutableStateOf(song.artist) }
    var album by remember(song.id) { mutableStateOf(song.album) }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Palette.Surface,
        title = { Text("Editar datos", style = thin(18.sp)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true, label = { Text("Título") })
                OutlinedTextField(value = artist, onValueChange = { artist = it }, singleLine = true, label = { Text("Artista") })
                OutlinedTextField(value = album, onValueChange = { album = it }, singleLine = true, label = { Text("Álbum") })
                Text(
                    "Los cambios se guardan en la app. El archivo de música no se modifica.",
                    style = mono(10.sp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                c.editMeta(song, title, artist, album)
                onClose()
            }) { Text("GUARDAR", style = mono(11.sp, Palette.Accent)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    c.restoreMeta(song)
                    onClose()
                }) { Text("RESTAURAR", style = mono(11.sp)) }
                TextButton(onClick = onClose) { Text("CANCELAR", style = mono(11.sp)) }
            }
        },
    )
}

private val Color0 = androidx.compose.ui.graphics.Color.Transparent

@Composable
private fun SongList(c: PlayerController, list: List<Song>, onMore: (Song) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(list, key = { _, s -> s.id }) { i, s ->
            val active = c.current?.id == s.id
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { c.play(list, i) }
                    .padding(start = 20.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(s, Modifier.size(46.dp), 4.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        s.title,
                        style = thin(16.sp, if (active) Palette.Accent else Palette.Text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${s.artist} · ${s.album}".uppercase(),
                        style = mono(10.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(formatTime(s.durationMs), style = mono(10.sp))
                Text(
                    "⋯",
                    style = TextStyle(color = Palette.Muted, fontSize = 22.sp),
                    modifier = Modifier
                        .clickable { onMore(s) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
fun MiniPlayer(c: PlayerController, onOpen: () -> Unit) {
    val s = c.current ?: return
    val frac = if (c.duration > 0) (c.position.toFloat() / c.duration.toFloat()).coerceIn(0f, 1f) else 0f
    Column(
        Modifier
            .fillMaxWidth()
            .background(Palette.Surface)
            .clickable(onClick = onOpen)
    ) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Line)) {
            Box(Modifier.fillMaxWidth(frac).height(2.dp).background(Palette.Accent))
        }
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(s, Modifier.size(44.dp), 4.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s.title, style = thin(15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(s.artist.uppercase(), style = mono(10.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RoundButton(if (c.playing) Glyph.Pause else Glyph.Play, 42.dp, accent = true) { c.toggle() }
            Spacer(Modifier.width(8.dp))
            RoundButton(Glyph.Next, 36.dp) { c.next() }
        }
    }
}
