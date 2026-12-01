package mx.carrusel.sonoro

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class SongMenu(val song: Song, val playlistIndex: Int?)

@Composable
fun HomeScreen(c: PlayerController, onOpenPlayer: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var openList by remember { mutableStateOf<Int?>(null) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf<SongMenu?>(null) }
    var addTo by remember { mutableStateOf<Song?>(null) }
    var newList by remember { mutableStateOf<Song?>(null) }
    var newListOpen by remember { mutableStateOf(false) }

    val appCtx = LocalContext.current
    var topMenuOpen by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "TIVIC",
                style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Palette.Accent)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("${c.songs.size} PISTAS", color = Palette.Muted)
                Spacer(Modifier.width(10.dp))
                Box {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Menu",
                        tint = Palette.Text,
                        modifier = Modifier.clickable { topMenuOpen = true }
                    )
                    DropdownMenu(
                        expanded = topMenuOpen,
                        onDismissRequest = { topMenuOpen = false },
                        modifier = Modifier.background(Palette.Surface)
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (AppPrefs.dark) "☀ Modo Claro" else "🌙 Modo Oscuro", color = Palette.Text) },
                            onClick = { AppPrefs.setDark(appCtx, !AppPrefs.dark); topMenuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text(if (AppPrefs.lang == "es") "🌐 Español → English" else "🌐 English → Español", color = Palette.Text) },
                            onClick = { AppPrefs.setLang(appCtx, if (AppPrefs.lang == "es") "en" else "es"); topMenuOpen = false }
                        )
                    }
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (AppPrefs.dark) Palette.Surface else Color(0xFFF0F0F0))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.Search,
                contentDescription = "Search",
                tint = Palette.Muted,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = Palette.Text, fontSize = 14.sp),
                cursorBrush = SolidColor(Palette.Accent),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("Buscar", color = Palette.Muted, fontSize = 14.sp)
                    inner()
                },
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val names = listOf("Canciones", "Playlists", "Carpetas")
            names.forEachIndexed { i, name ->
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (tab == i) Palette.Accent else Color.Transparent)
                        .clickable {
                            tab = i
                            openList = null
                            selectedFolder = null
                        }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        name.uppercase(),
                        style = TextStyle(
                            color = if (tab == i) Color.White else Palette.Muted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }

        if (tab == 0 && query.isEmpty() && c.songs.isNotEmpty()) {
            val recent = c.songs.take(4)
            Column(Modifier.padding(vertical = 4.dp)) {
                Text(
                    "Reproducido recientemente",
                    style = TextStyle(color = Palette.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(recent, key = { _, song -> song.id }) { idx, song ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(84.dp)
                                .clickable {
                                    c.play(recent, idx)
                                    onOpenPlayer()
                                }
                        ) {
                            CoverArt(song, Modifier.size(80.dp), 8.dp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                song.title,
                                style = TextStyle(color = Palette.Text, fontSize = 11.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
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
                            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
                        }
                    }
                    if (list.isEmpty()) EmptyLibrary(c)
                    else SongList(c, list, onMore = { menu = SongMenu(it, null) })
                }

                1 -> {
                    PlaylistsSection(
                        c = c,
                        openListIndex = openList,
                        onOpenList = { openList = it },
                        onNewPlaylist = { newList = null; newListOpen = true },
                        onSongMore = { song, pIdx -> menu = SongMenu(song, pIdx) }
                    )
                }

                2 -> {
                    FoldersSection(
                        c = c,
                        selectedFolder = selectedFolder,
                        onSelectFolder = { selectedFolder = it },
                        onSongMore = { song -> menu = SongMenu(song, null) }
                    )
                }
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            MiniPlayer(c, onOpenPlayer)
        }
    }

    if (newListOpen) {
        var nameInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newListOpen = false },
            containerColor = Palette.Surface,
            title = { Text("Nueva playlist", color = Palette.Text) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    placeholder = { Text("Nombre", color = Palette.Muted) }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (nameInput.isNotBlank()) {
                        c.createPlaylist(nameInput, newList)
                        newListOpen = false
                    }
                }) { Text("Crear", color = Palette.Accent) }
            },
            dismissButton = {
                TextButton(onClick = { newListOpen = false }) { Text("Cancelar", color = Palette.Muted) }
            }
        )
    }

    menu?.let { m ->
        AlertDialog(
            onDismissRequest = { menu = null },
            containerColor = Palette.Surface,
            title = { Text(m.song.title, color = Palette.Text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Reproducir siguiente",
                        color = Palette.Text,
                        modifier = Modifier.fillMaxWidth().clickable { c.playNext(m.song); menu = null }.padding(vertical = 6.dp)
                    )
                    Text(
                        "Agregar a la cola",
                        color = Palette.Text,
                        modifier = Modifier.fillMaxWidth().clickable { c.enqueue(m.song); menu = null }.padding(vertical = 6.dp)
                    )
                    Text(
                        "Agregar a playlist",
                        color = Palette.Text,
                        modifier = Modifier.fillMaxWidth().clickable { addTo = m.song; menu = null }.padding(vertical = 6.dp)
                    )
                    if (m.playlistIndex != null) {
                        Text(
                            "Quitar de esta playlist",
                            color = Palette.Accent,
                            modifier = Modifier.fillMaxWidth().clickable {
                                c.removeFromPlaylist(m.playlistIndex, m.song.id)
                                menu = null
                            }.padding(vertical = 6.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { menu = null }) { Text("Cerrar", color = Palette.Muted) }
            }
        )
    }

    addTo?.let { songToAdd ->
        AlertDialog(
            onDismissRequest = { addTo = null },
            containerColor = Palette.Surface,
            title = { Text("Agregar a playlist", color = Palette.Text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    c.playlists.forEachIndexed { idx, p ->
                        Text(
                            "${p.name} (${p.ids.size})",
                            color = Palette.Text,
                            modifier = Modifier.fillMaxWidth().clickable {
                                c.addToPlaylist(idx, songToAdd)
                                addTo = null
                            }.padding(vertical = 6.dp)
                        )
                    }
                    Text(
                        "+ Nueva playlist con esta canción",
                        color = Palette.Accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().clickable {
                            newList = songToAdd
                            addTo = null
                            newListOpen = true
                        }.padding(vertical = 6.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { addTo = null }) { Text("Cerrar", color = Palette.Muted) }
            }
        )
    }
}

@Composable
private fun PlaylistsSection(
    c: PlayerController,
    openListIndex: Int?,
    onOpenList: (Int?) -> Unit,
    onNewPlaylist: () -> Unit,
    onSongMore: (Song, Int) -> Unit,
) {
    if (openListIndex != null && openListIndex in c.playlists.indices) {
        val playlist = c.playlists[openListIndex]
        val tracks = c.songsOf(playlist)
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onOpenList(null) }
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Palette.Accent)
                    Spacer(Modifier.width(8.dp))
                    Text(playlist.name, color = Palette.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Borrar playlist",
                    tint = Palette.Muted,
                    modifier = Modifier.clickable {
                        c.deletePlaylist(openListIndex)
                        onOpenList(null)
                    }
                )
            }
            if (tracks.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Playlist vacía", color = Palette.Muted)
                }
            } else {
                SongList(c, tracks, onMore = { onSongMore(it, openListIndex) })
            }
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Playlists", color = Palette.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onNewPlaylist) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Nueva", color = Palette.Accent, fontWeight = FontWeight.Bold)
            }
        }

        if (c.playlists.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Sin playlists todavía", color = Palette.Muted)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(c.playlists) { idx, p ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpenList(idx) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.QueueMusic, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, color = Palette.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("${p.ids.size} canciones", color = Palette.Muted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoldersSection(
    c: PlayerController,
    selectedFolder: String?,
    onSelectFolder: (String?) -> Unit,
    onSongMore: (Song) -> Unit,
) {
    if (selectedFolder != null) {
        val folderSongs = remember(c.songs, selectedFolder) {
            c.songs.filter { it.folder == selectedFolder }
        }
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onSelectFolder(null) }
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Palette.Accent)
                Spacer(Modifier.width(8.dp))
                Text(
                    selectedFolder.substringAfterLast('/').ifEmpty { selectedFolder },
                    color = Palette.Text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (folderSongs.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Sin canciones en esta carpeta", color = Palette.Muted)
                }
            } else {
                SongList(c, folderSongs, onMore = onSongMore)
            }
        }
        return
    }

    val folderList: List<Pair<String, Int>> = c.folders
    if (folderList.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Sin carpetas", color = Palette.Muted)
        }
    } else {
        LazyColumn(Modifier.fillMaxSize()) {
            items(folderList, key = { pair -> pair.first }) { pair ->
                val folderPath: String = pair.first
                val count: Int = pair.second
                val folderName = folderPath.substringAfterLast('/').ifEmpty { folderPath }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onSelectFolder(folderPath) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Folder, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            folderName,
                            color = Palette.Text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("$count pistas", color = Palette.Muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SongList(c: PlayerController, list: List<Song>, onMore: (Song) -> Unit) {
    val listState = rememberLazyListState()
    val currentId = c.current?.id

    LaunchedEffect(currentId, list) {
        if (currentId != null && list.isNotEmpty()) {
            val idx = list.indexOfFirst { it.id == currentId }
            if (idx >= 0) {
                listState.scrollToItem(index = (idx - 1).coerceAtLeast(0))
            }
        }
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        itemsIndexed(list, key = { _, s -> s.id }) { i, s ->
            val active = c.current?.id == s.id
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { c.play(list, i) }
                    .padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(s, Modifier.size(44.dp), 6.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        s.title,
                        style = TextStyle(
                            color = if (active) Palette.Accent else Palette.Text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        s.artist,
                        style = TextStyle(color = Palette.Muted, fontSize = 12.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(formatTime(s.durationMs), style = mono(10.sp, Palette.Muted))
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = "More",
                    tint = Palette.Muted,
                    modifier = Modifier
                        .clickable { onMore(s) }
                        .padding(start = 8.dp)
                )
            }
        }
    }
}

@Composable
fun MiniPlayer(c: PlayerController, onOpen: () -> Unit) {
    val s = c.current ?: return
    val frac = if (c.duration > 0)
        (c.position.toFloat() / c.duration.toFloat()).coerceIn(0f, 1f) else 0f
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Palette.Accent)
            .clickable(onClick = onOpen)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(Color.White.copy(alpha = 0.3f))
        ) {
            Box(Modifier.fillMaxWidth(frac).height(2.dp).background(Color.White))
        }
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverArt(s, Modifier.size(42.dp), 6.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    s.title,
                    style = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    s.artist,
                    style = TextStyle(color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                if (c.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = "Play/Pause",
                tint = Color.White,
                modifier = Modifier
                    .clickable { c.toggle() }
                    .size(32.dp)
            )
            Spacer(Modifier.width(12.dp))
            Icon(
                Icons.Default.SkipNext,
                contentDescription = "Next",
                tint = Color.White,
                modifier = Modifier
                    .clickable { c.next() }
                    .size(32.dp)
            )
        }
    }
}
