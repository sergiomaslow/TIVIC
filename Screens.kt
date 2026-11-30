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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class SongMenu(val song: Song, val playlistIndex: Int?)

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
        // Encabezado (TIVIC + Menú)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("TIVIC", style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Palette.Accent))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(if (c.scanning) "buscando…" else "${c.songs.size} PISTAS", color = Palette.Muted)
                Spacer(Modifier.width(12.dp))
                // Menú de 3 puntos (Tema e Idioma)
                Box {
                    var topMenuOpen by remember { mutableStateOf(false) }
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Menu",
                        tint = Palette.Text,
                        modifier = Modifier.clickable { topMenuOpen = true }
                    )
                    androidx.compose.material3.DropdownMenu(
                        expanded = topMenuOpen,
                        onDismissRequest = { topMenuOpen = false },
                        modifier = Modifier.background(Palette.Surface)
                    ) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(if (AppPrefs.dark) AppPrefs.tr("☀ Modo Claro", "☀ Light Mode") else AppPrefs.tr("🌙 Modo Oscuro", "🌙 Dark Mode"), color = Palette.Text) },
                            onClick = { AppPrefs.setDark(androidx.compose.ui.platform.LocalContext.current, !AppPrefs.dark); topMenuOpen = false }
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(if (AppPrefs.lang == "es") "🌐 Idioma: Español → English" else "🌐 Language: English → Español", color = Palette.Text) },
                            onClick = { AppPrefs.setLang(androidx.compose.ui.platform.LocalContext.current, if (AppPrefs.lang == "es") "en" else "es"); topMenuOpen = false }
                        )
                    }
                }
            }
        }

        // Barra de Búsqueda
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Palette.Surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Search, contentDescription = "Search", tint = Palette.Muted, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = Palette.Text, fontSize = 15.sp),
                cursorBrush = SolidColor(Palette.Accent),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("Buscar...", color = Palette.Muted, fontSize = 15.sp)
                    inner()
                },
            )
        }

        // Pestañas (Chips tipo píldora)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val names = listOf(
                AppPrefs.tr("Canciones", "Songs"),
                AppPrefs.tr("Playlists", "Playlists"),
                AppPrefs.tr("Carpetas", "Folders")
            )
            names.forEachIndexed { i, name ->
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (tab == i) Palette.Accent else Palette.Surface)
                        .clickable {
                            tab = i
                            openList = null
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        name.uppercase(),
                        style = TextStyle(
                            color = if (tab == i) Color.White else Palette.Muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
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
                                Chip(AppPrefs.tr("Nueva playlist", "New playlist")) {
                                    newList = null
                                    newListOpen = true
                                }
                            }
                            if (c.playlists.isEmpty()) {
                                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        AppPrefs.tr("Aún no tienes playlists. Crea una y agrégale canciones desde el botón ⋯ de cada una.", "No playlists yet. Create one and add songs from the ⋯ button."),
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
                                Chip(AppPrefs.tr("‹ Volver", "‹ Back")) { openList = null }
                                Chip(AppPrefs.tr("Reproducir", "Play")) { c.play(songs, 0) }
                                Chip(AppPrefs.tr("Borrar", "Delete")) {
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
                                    Text(AppPrefs.tr("Esta playlist está vacía.", "This playlist is empty."), style = thin(15.sp, Palette.Muted))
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
                            Label(AppPrefs.tr("Carpetas con música", "Music folders"))
                            Chip(AppPrefs.tr("Buscar de nuevo", "Scan again")) { c.reload() }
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
                                        Label("${f.second} ${AppPrefs.tr("canciones", "songs")}")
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
                    MenuOption(AppPrefs.tr("Reproducir a continuación", "Play next")) {
                        c.playNext(m.song)
                        menu = null
                    }
                    MenuOption(AppPrefs.tr("Agregar a la cola", "Add to queue")) {
                        c.enqueue(m.song)
                        menu = null
                    }
                    MenuOption(AppPrefs.tr("Agregar a una playlist", "Add to playlist")) {
                        addTo = m.song
                        menu = null
                    }
                    MenuOption(AppPrefs.tr("Editar título, artista y álbum", "Edit title, artist and album")) {
                        edit = m.song
                        menu = null
                    }
                    if (m.playlistIndex != null) {
                        MenuOption(AppPrefs.tr("Quitar de esta playlist", "Remove from this playlist")) {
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
            title = { Text(AppPrefs.tr("Agregar a playlist", "Add to playlist"), style = thin(18.sp)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    c.playlists.forEachIndexed { i, p ->
                        MenuOption(p.name) {
                            c.addToPlaylist(i, target)
                            addTo = null
                        }
                    }
                    MenuOption(AppPrefs.tr("＋ Nueva playlist", "＋ New playlist")) {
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
            title = { Text(AppPrefs.tr("Nueva playlist", "New playlist"), style = thin(18.sp)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(AppPrefs.tr("Nombre", "Name")) },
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

@Composable
fun EditMetaDialog(c: PlayerController, song: Song, onClose: () -> Unit) {
    var title by remember(song.id) { mutableStateOf(song.title) }
    var artist by remember(song.id) { mutableStateOf(song.artist) }
    var album by remember(song.id) { mutableStateOf(song.album) }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Palette.Surface,
        title = { Text(AppPrefs.tr("Editar datos", "Edit data"), style = thin(18.sp)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true, label = { Text(AppPrefs.tr("Título", "Title")) })
                OutlinedTextField(value = artist, onValueChange = { artist = it }, singleLine = true, label = { Text(AppPrefs.tr("Artista", "Artist")) })
                OutlinedTextField(value = album, onValueChange = { album = it }, singleLine = true, label = { Text(AppPrefs.tr("Álbum", "Album")) })
                Text(
                    AppPrefs.tr("Los cambios se guardan en la app. El archivo de música no se modifica.", "Changes are saved in the app. The music file is not modified."),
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

@Composable
private fun SongList(c: PlayerController, list: List<Song>, onMore: (Song) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(list, key = { _, s -> s.id }) { i, s ->
            val active = c.current?.id == s.id
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { c.play(list, i) }
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Tarjeta de la canción
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) Palette.Accent.copy(alpha = 0.1f) else Color.Transparent)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoverArt(s, Modifier.size(50.dp), 8.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            s.title,
                            style = TextStyle(
                                color = if (active) Palette.Accent else Palette.Text,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${s.artist} · ${s.album}",
                            style = TextStyle(color = Palette.Muted, fontSize = 12.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(formatTime(s.durationMs), style = mono(10.sp, Palette.Muted))
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "More",
                        tint = Palette.Muted,
                        modifier = Modifier
                            .clickable { onMore(s) }
                            .padding(horizontal = 8.dp)
                    )
                }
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
        Box(Modifier.fillMaxWidth().height(3.dp).background(Palette.Line)) {
            Box(Modifier.fillMaxWidth(frac).height(3.dp).background(Palette.Accent))
        }
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(s, Modifier.size(48.dp), 8.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s.title, style = TextStyle(color = Palette.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(s.artist, style = TextStyle(color = Palette.Muted, fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // Botón play/pause del miniplayer
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Palette.Accent).clickable { c.toggle() },
                contentAlignment = Alignment.Center
            ) {
                GlyphIcon(if (c.playing) Glyph.Pause else Glyph.Play, 20.dp, Palette.Bg)
            }
            Spacer(Modifier.width(12.dp))
            // Botón next
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { c.next() },
                contentAlignment = Alignment.Center
            ) {
                GlyphIcon(Glyph.Next, 20.dp, Palette.Text)
            }
        }
    }
}
