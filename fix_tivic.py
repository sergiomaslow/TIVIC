import glob, re, os

os.chdir("app/src/main/java/mx/carrusel/sonoro")

# 1. Renombrar el paquete
for p in glob.glob("*.kt"):
    s = open(p).read()
    s = re.sub(r"carrusel sonoro", "TIVIC", s, flags=re.I)
    open(p, "w").write(s)

# 2. Ajustes al CoverFlow
if os.path.exists("CoverFlow.kt"):
    s = open("CoverFlow.kt").read()
    s = s.replace("floor(p).toInt() - 4", "floor(p).toInt() - 10").replace("ceil(p).toInt() + 4", "ceil(p).toInt() + 10")
    s = s.replace("d * 0.78f", "d * 0.85f").replace("0.78f + (a - 1f) * 0.20f", "0.85f + (a - 1f) * 0.28f")
    s = s.replace("(a - 3f).coerceIn(0f, 1f)", "(a - 8.5f).coerceIn(0f, 1f)").replace("0.01f", "0.15f")
    s = s.replace("val song = items[i]", "val song = items[i]\n                androidx.compose.runtime.key(song.id) {")
    s = s.replace("// Encabezado", "}\n\n            // Encabezado")
    open("CoverFlow.kt", "w").write(s)

# 3. Ajustes del Controlador (Controller.kt)
if os.path.exists("Controller.kt"):
    cs = open("Controller.kt").read()
    if "restoreLastSongIfNeeded" not in cs:
        cs = cs.replace(
            "index = if (c.mediaItemCount == 0) -1 else c.currentMediaItemIndex\n    }",
            """index = if (c.mediaItemCount == 0) -1 else c.currentMediaItemIndex
        current?.let {
            app.getSharedPreferences("carrusel", Context.MODE_PRIVATE).edit().putLong("last_song_id", it.id).apply()
        }
        restoreLastSongIfNeeded()
    }

    private var restoredLastSong = false
    private fun restoreLastSongIfNeeded() {
        if (restoredLastSong) return
        val c = mc ?: return
        if (c.mediaItemCount > 0 || songs.isEmpty()) return
        val prefs = app.getSharedPreferences("carrusel", Context.MODE_PRIVATE)
        if (!prefs.contains("last_song_id")) return
        val lastId = prefs.getLong("last_song_id", -1L)
        if (lastId == -1L) return
        val idx = songs.indexOfFirst { it.id == lastId }
        if (idx >= 0) {
            restoredLastSong = true
            c.setMediaItems(songs.map { it.toMediaItem() }, idx, 0L)
            c.prepare()
            syncQueue()
        }
    }"""
        )
        cs = cs.replace(
            "songs = list\n                folders = fl\n                scanning = false",
            """songs = list
                folders = fl
                scanning = false
                restoreLastSongIfNeeded()"""
        )
        open("Controller.kt", "w").write(cs)

# 4. MainActivity (Mantener superposición fluida)
if os.path.exists("MainActivity.kt"):
    ma = open("MainActivity.kt").read()
    if "import androidx.compose.foundation.layout.fillMaxSize" not in ma:
        ma = ma.replace("import androidx.compose.runtime.DisposableEffect", "import androidx.compose.foundation.layout.fillMaxSize\nimport androidx.compose.runtime.DisposableEffect")
    
    old_block = re.search(r"when \{\s*landscape -> CoverFlowScreen\(controller\)\s*showPlayer -> PlayerScreen\(controller\) \{ showPlayer = false \}\s*else -> HomeScreen\(controller\) \{ showPlayer = true \}\s*\}", ma, re.S)
    if old_block:
        new_block = """if (landscape) {
                    CoverFlowScreen(controller)
                } else {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                        HomeScreen(controller) { showPlayer = true }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showPlayer,
                            enter = androidx.compose.animation.slideInVertically(initialOffsetY = { it }),
                            exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { it }),
                            modifier = androidx.compose.ui.Modifier.fillMaxSize()
                        ) {
                            PlayerScreen(controller) { showPlayer = false }
                        }
                    }
                }"""
        ma = ma.replace(old_block.group(0), new_block)
        open("MainActivity.kt", "w").write(ma)

# 5. Screens.kt (Menú de 3 puntos, scroll sin recargas y traducciones)
if os.path.exists("Screens.kt"):
    ss = open("Screens.kt").read()
    if "topMenuOpen" not in ss:
        ss = ss.replace("import androidx.compose.material3.AlertDialog", "import androidx.compose.material3.AlertDialog\nimport androidx.compose.material3.DropdownMenu\nimport androidx.compose.material3.DropdownMenuItem\nimport androidx.compose.ui.platform.LocalContext")
        old_h = re.search(r"// Encabezado.*?Row\(.*?\n        \}", ss, re.S)
        if old_h:
            new_h = """val appCtx = LocalContext.current
        var topMenuOpen by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column { Label(AppPrefs.tr("biblioteca", "library")); Text("TIVIC", style = thin(34.sp)) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Label(if (c.scanning) AppPrefs.tr("buscando…", "scanning…") else "${c.songs.size} ${AppPrefs.tr("pistas", "tracks")}")
                Box {
                    Column(Modifier.clickable { topMenuOpen = true }.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(3) { Box(Modifier.width(20.dp).height(2.dp).background(Palette.Text)) }
                    }
                    DropdownMenu(expanded = topMenuOpen, onDismissRequest = { topMenuOpen = false }, modifier = Modifier.background(Palette.Surface)) {
                        DropdownMenuItem(text = { Text(if (AppPrefs.dark) AppPrefs.tr("☀ Modo Claro", "☀ Light Mode") else AppPrefs.tr("🌙 Modo Oscuro", "🌙 Dark Mode"), color = Palette.Text) }, onClick = { AppPrefs.setDark(appCtx, !AppPrefs.dark); topMenuOpen = false })
                        DropdownMenuItem(text = { Text(if (AppPrefs.lang == "es") "🌐 Idioma: Español → English" else "🌐 Language: English → Español", color = Palette.Text) }, onClick = { AppPrefs.setLang(appCtx, if (AppPrefs.lang == "es") "en" else "es"); topMenuOpen = false })
                    }
                }
            }
        }"""
            ss = ss.replace(old_h.group(0), new_h).replace('Text("BUSCAR", style = mono(12.sp))', 'Text(AppPrefs.tr("BUSCAR", "SEARCH"), style = mono(12.sp))')
            ss = ss.replace('listOf("Canciones", "Playlists", "Carpetas")', 'listOf(AppPrefs.tr("Canciones", "Songs"), AppPrefs.tr("Playlists", "Playlists"), AppPrefs.tr("Carpetas", "Folders"))')
        open("Screens.kt", "w").write(ss)

    ss = open("Screens.kt").read()
    if "songListState" not in ss:
        if "import androidx.compose.runtime.LaunchedEffect" not in ss:
            ss = ss.replace("import androidx.compose.runtime.getValue", "import androidx.compose.runtime.LaunchedEffect\nimport androidx.compose.runtime.getValue")
        if "import androidx.compose.foundation.lazy.rememberLazyListState" not in ss:
            ss = ss.replace("import androidx.compose.foundation.lazy.itemsIndexed", "import androidx.compose.foundation.lazy.itemsIndexed\nimport androidx.compose.foundation.lazy.rememberLazyListState")
        
        ss = ss.replace(
            """private fun SongList(c: PlayerController, list: List<Song>, onMore: (Song) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {""",
            """private fun SongList(c: PlayerController, list: List<Song>, onMore: (Song) -> Unit) {
    val songListState = androidx.compose.runtime.saveable.rememberSaveable(saver = androidx.compose.foundation.lazy.LazyListState.Saver) { androidx.compose.foundation.lazy.LazyListState() }
    LazyColumn(state = songListState, modifier = Modifier.fillMaxSize()) {"""
        )
        open("Screens.kt", "w").write(ss)

# 6. Panels.kt (Traducciones y letras inteligentes)
if os.path.exists("Panels.kt"):
    pans = open("Panels.kt").read()
    pans = pans.replace('Chip("Vaciar")', 'Chip(AppPrefs.tr("Vaciar", "Clear"))')
    pans = pans.replace('"La cola está vacía. Toca una canción de la biblioteca o usa ⋯ para agregarla."', 'AppPrefs.tr("La cola está vacía. Toca una canción de la biblioteca o usa ⋯ para agregarla.", "Queue is empty. Tap a song in the library or use ⋯ to add it.")')
    pans = pans.replace('Chip(if (searching) "Buscando…" else "Buscar")', 'Chip(if (searching) AppPrefs.tr("Buscando…", "Searching…") else AppPrefs.tr("Buscar", "Search"))')
    pans = pans.replace('Chip("Importar")', 'Chip(AppPrefs.tr("Importar", "Import"))')
    pans = pans.replace('Chip(if (text == null) "Escribir" else "Editar")', 'Chip(if (text == null) AppPrefs.tr("Escribir", "Write") else AppPrefs.tr("Editar", "Edit"))')
    pans = pans.replace('Chip("Borrar")', 'Chip(AppPrefs.tr("Borrar", "Delete"))')
    pans = pans.replace('"Guardada sin conexión"', 'AppPrefs.tr("Guardada sin conexión", "Saved offline")')
    pans = pans.replace('"Sin letra en línea (sin red o no encontrada)"', 'AppPrefs.tr("Sin letra en línea (sin red o no encontrada)", "No lyrics online (no network or not found)")')
    pans = pans.replace(
        'style = thin(if (i == current) 20.sp else 16.sp, if (i == current) Palette.Accent else Palette.Muted),',
        'style = TextStyle(color = if (i == current) Palette.Accent else Palette.Muted, fontSize = if (i == current) 20.sp else 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),'
    )
    if "private suspend fun fetchLyricsOnline(song: Song): String? = withContext(Dispatchers.IO) {" in pans:
        pans = pans.replace(
            """private suspend fun fetchLyricsOnline(song: Song): String? = withContext(Dispatchers.IO) {
    try {
        val title = URLEncoder.encode(song.title.trim(), "UTF-8")""",
            """private suspend fun fetchLyricsOnline(song: Song): String? = withContext(Dispatchers.IO) {
    try {
        var cleanTitle = song.title.replace(Regex("\\\\((?:feat\\\\.?|ft\\\\.?|con).*?\\\\)"), "")
        cleanTitle = cleanTitle.replace(Regex("\\\\[.*?\\\\]"), "")
        cleanTitle = cleanTitle.replace(Regex("(?i)\\\\b(feat\\\\.?|ft\\\\.?|con)\\\\b.*"), "")
        cleanTitle = cleanTitle.trim()
        val title = URLEncoder.encode(cleanTitle, "UTF-8")"""
        )
    open("Panels.kt", "w").write(pans)

# 7. Media.kt (Descarga de carátulas)
if os.path.exists("Media.kt"):
    media = open("Media.kt").read()
    if "import java.net.URL" not in media:
        media = media.replace("import java.io.File", "import java.io.File\nimport java.net.URL")
    if "import android.net.Uri" not in media:
        media = media.replace("import android.content.Context", "import android.content.Context\nimport android.net.Uri")
    if "downloadArt" not in media:
        media = media.replace(
            "object Art {",
            """object Art {
    private fun getFile(ctx: Context, id: Long): File {
        val dir = File(ctx.applicationContext.filesDir, "art")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$id.jpg")
    }

    private fun downloadArt(ctx: Context, song: Song): Bitmap? {
        try {
            val q = Uri.encode("${song.artist} ${song.title}")
            val url = URL("https://itunes.apple.com/search?term=$q&entity=song&limit=1")
            val conn = url.openConnection() as java.net.HttpURLConnection
            conn.connectTimeout = 4000
            conn.readTimeout = 4000
            val json = conn.inputStream.bufferedReader().use { it.readText() }
            val jsonObj = org.json.JSONObject(json)
            val results = jsonObj.getJSONArray("results")
            if (results.length() > 0) {
                val artUrl = results.getJSONObject(0).optString("artworkUrl100", "").replace("100x100", "600x600")
                if (artUrl.isNotEmpty()) {
                    val stream = URL(artUrl).openStream()
                    val bmp = BitmapFactory.decodeStream(stream)
                    if (bmp != null) {
                        java.io.FileOutputStream(getFile(ctx, song.id)).use { out ->
                            bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
                        }
                        return bmp
                    }
                }
            }
        } catch (_: Exception) {}
        return null
    }
    
    fun loadCached(ctx: Context, id: Long): Bitmap? {
        val f = getFile(ctx, id)
        return if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
    }
    """
        )
        media = media.replace(
            """val app = ctx.applicationContext
    var bmp: Bitmap? = null

    if (Build.VERSION.SDK_INT >= 29) {""",
            """val app = ctx.applicationContext
    var bmp: Bitmap? = null

    synchronized(this) {
        val diskBmp = loadCached(app, song.id)
        if (diskBmp != null) {
            cache.put(song.id, diskBmp)
            return diskBmp
        }
    }

    if (Build.VERSION.SDK_INT >= 29) {"""
        )
        media = media.replace(
            """synchronized(this) {
        if (bmp != null) cache.put(song.id, bmp) else missing.add(song.id)
    }
    return bmp""",
            """if (bmp == null) {
        bmp = downloadArt(app, song)
    }
    synchronized(this) {
        if (bmp != null) cache.put(song.id, bmp) else missing.add(song.id)
    }
    return bmp"""
        )
        open("Media.kt", "w").write(media)
