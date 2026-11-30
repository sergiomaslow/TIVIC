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

# 3. Ajustes de Tema (Theme.kt)
if os.path.exists("Theme.kt"):
    ts = open("Theme.kt").read()
    ts = ts.replace('fontWeight = FontWeight.Light,', 'fontWeight = FontWeight.Bold,')
    ts = ts.replace('fun mono(size: TextUnit = 10.sp, color: Color = Palette.Muted) = TextStyle(\n    fontFamily = FontFamily.Monospace,', 'fun mono(size: TextUnit = 10.sp, color: Color = Palette.Muted) = TextStyle(\n    fontFamily = FontFamily.Monospace,\n    fontWeight = FontWeight.SemiBold,')

    if "AppPrefs" not in ts:
        ts = ts.replace("import androidx.compose.material3.darkColorScheme", "import android.content.Context\nimport androidx.compose.material3.darkColorScheme\nimport androidx.compose.material3.lightColorScheme\nimport androidx.compose.runtime.LaunchedEffect\nimport androidx.compose.runtime.mutableStateOf\nimport androidx.compose.runtime.setValue")
        old_p = re.search(r"object Palette \{.*?\n\}\n\n@Composable\nfun AppTheme.*?\n\}", ts, re.S)
        if old_p:
            new_p = """object AppPrefs {
    var dark by mutableStateOf(true)
    var lang by mutableStateOf("es")
    fun load(ctx: Context) { val p = ctx.applicationContext.getSharedPreferences("carrusel", 0); dark = p.getBoolean("dark_theme", true); lang = p.getString("app_lang", "es") ?: "es" }
    fun setDark(ctx: Context, v: Boolean) { dark = v; ctx.applicationContext.getSharedPreferences("carrusel", 0).edit().putBoolean("dark_theme", v).apply() }
    fun setLang(ctx: Context, v: String) { lang = v; ctx.applicationContext.getSharedPreferences("carrusel", 0).edit().putString("app_lang", v).apply() }
    fun tr(es: String, en: String) = if (lang == "en") en else es
}
object Palette {
    val Bg get() = if (AppPrefs.dark) Color(0xFF06070B) else Color(0xFFF4F6FA)
    val Surface get() = if (AppPrefs.dark) Color(0xFF0E1118) else Color(0xFFFFFFFF)
    val Line get() = if (AppPrefs.dark) Color(0xFF1D2430) else Color(0xFFD5DCE6)
    val Text get() = if (AppPrefs.dark) Color(0xFFECF0F6) else Color(0xFF10141D)
    val Muted get() = if (AppPrefs.dark) Color(0xFF7A8699) else Color(0xFF5C6678)
    val Accent get() = if (AppPrefs.dark) Color(0xFF5CF2FF) else Color(0xFF0077CC)
    val Accent2 get() = if (AppPrefs.dark) Color(0xFF9B7BFF) else Color(0xFF6B4EFF)
}
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { AppPrefs.load(ctx) }
    val cs = if (AppPrefs.dark) darkColorScheme(primary=Palette.Accent, onPrimary=Palette.Bg, background=Palette.Bg, onBackground=Palette.Text, surface=Palette.Surface, onSurface=Palette.Text, surfaceVariant=Palette.Surface, onSurfaceVariant=Palette.Muted, outline=Palette.Line)
             else lightColorScheme(primary=Palette.Accent, onPrimary=Palette.Bg, background=Palette.Bg, onBackground=Palette.Text, surface=Palette.Surface, onSurface=Palette.Text, surfaceVariant=Palette.Surface, onSurfaceVariant=Palette.Muted, outline=Palette.Line)
    MaterialTheme(colorScheme = cs, content = content)
}"""
            ts = ts.replace(old_p.group(0), new_p)
            open("Theme.kt", "w").write(ts)

# 4. Ajustes del Controlador (Controller.kt)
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

# 5. MainActivity
if os.path.exists("MainActivity.kt"):
    ma = open("MainActivity.kt").read()
    if "Box(androidx.compose.ui.Modifier.fillMaxSize())" in ma:
        old_block = """if (landscape) {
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
        new_block = """when {
                    landscape -> CoverFlowScreen(controller)
                    showPlayer -> PlayerScreen(controller) { showPlayer = false }
                    else -> HomeScreen(controller) { showPlayer = true }
                }"""
        ma = ma.replace(old_block, new_block)
        open("MainActivity.kt", "w").write(ma)

# 6. Screens.kt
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

# 7. PlayerScreen.kt
if os.path.exists("PlayerScreen.kt"):
    ps = open("PlayerScreen.kt").read()
    if 'Chip("Azar"' in ps:
        ps = ps.replace("import androidx.compose.foundation.background", "import androidx.compose.foundation.Canvas\nimport androidx.compose.foundation.background\nimport androidx.compose.foundation.border\nimport androidx.compose.foundation.layout.size\nimport androidx.compose.foundation.shape.CircleShape\nimport androidx.compose.ui.draw.clip\nimport androidx.compose.ui.geometry.Offset\nimport androidx.compose.ui.graphics.Path\nimport androidx.compose.ui.graphics.StrokeCap\nimport androidx.compose.ui.graphics.StrokeJoin\nimport androidx.compose.ui.graphics.drawscope.Stroke")
        ps = ps.replace('Chip("Azar", active = c.shuffle) { c.toggleShuffle() }', """Box(Modifier.size(40.dp).clip(CircleShape).border(1.dp, if (c.shuffle) Palette.Accent else Palette.Line, CircleShape).clickable { c.toggleShuffle() }, contentAlignment = Alignment.Center) {
                    val tint = if (c.shuffle) Palette.Accent else Palette.Muted
                    Canvas(Modifier.size(18.dp)) {
                        val w = size.width; val h = size.height; val st = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        drawPath(Path().apply { moveTo(w*0.15f, h*0.3f); lineTo(w*0.4f, h*0.3f); lineTo(w*0.6f, h*0.7f); lineTo(w*0.85f, h*0.7f) }, tint, style = st)
                        drawPath(Path().apply { moveTo(w*0.15f, h*0.7f); lineTo(w*0.4f, h*0.7f); lineTo(w*0.6f, h*0.3f); lineTo(w*0.85f, h*0.3f) }, tint, style = st)
                        drawLine(tint, Offset(w*0.75f, h*0.2f), Offset(w*0.85f, h*0.3f), st.width, StrokeCap.Round); drawLine(tint, Offset(w*0.75f, h*0.4f), Offset(w*0.85f, h*0.3f), st.width, StrokeCap.Round)
                        drawLine(tint, Offset(w*0.75f, h*0.6f), Offset(w*0.85f, h*0.7f), st.width, StrokeCap.Round); drawLine(tint, Offset(w*0.75f, h*0.8f), Offset(w*0.85f, h*0.7f), st.width, StrokeCap.Round)
                    }
                }""")
        ps = re.sub(r"Chip\(\s*when \(c\.repeat\).*?\{ c\.cycleRepeat\(\) \}", """val repOn = c.repeat != Player.REPEAT_MODE_OFF
                Box(Modifier.size(40.dp).clip(CircleShape).border(1.dp, if (repOn) Palette.Accent else Palette.Line, CircleShape).clickable { c.cycleRepeat() }, contentAlignment = Alignment.Center) {
                    val tint = if (repOn) Palette.Accent else Palette.Muted
                    Canvas(Modifier.size(18.dp)) {
                        val w = size.width; val h = size.height; val st = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        drawPath(Path().apply { moveTo(w*0.2f, h*0.45f); lineTo(w*0.2f, h*0.3f); lineTo(w*0.8f, h*0.3f) }, tint, style = st)
                        drawPath(Path().apply { moveTo(w*0.8f, h*0.55f); lineTo(w*0.8f, h*0.7f); lineTo(w*0.2f, h*0.7f) }, tint, style = st)
                        drawLine(tint, Offset(w*0.7f, h*0.2f), Offset(w*0.8f, h*0.3f), st.width, StrokeCap.Round); drawLine(tint, Offset(w*0.7f, h*0.4f), Offset(w*0.8f, h*0.3f), st.width, StrokeCap.Round)
                        drawLine(tint, Offset(w*0.3f, h*0.6f), Offset(w*0.2f, h*0.7f), st.width, StrokeCap.Round); drawLine(tint, Offset(w*0.3f, h*0.8f), Offset(w*0.2f, h*0.7f), st.width, StrokeCap.Round)
                        if (c.repeat == Player.REPEAT_MODE_ONE) drawCircle(tint, 2.2.dp.toPx(), Offset(w*0.5f, h*0.5f))
                    }
                }""", ps, flags=re.S)
        open("PlayerScreen.kt", "w").write(ps)

    ps = open("PlayerScreen.kt").read()
    if "dragDown" not in ps and "detectVerticalDragGestures" not in ps:
        ps = ps.replace(
            "fun PlayerScreen(c: PlayerController, onClose: () -> Unit) {",
            "fun PlayerScreen(c: PlayerController, onClose: () -> Unit) {\n    var dragDown by remember { mutableFloatStateOf(0f) }"
        )
        ps = ps.replace(
            "import androidx.compose.foundation.layout.WindowInsets",
            "import androidx.compose.foundation.layout.WindowInsets\nimport androidx.compose.foundation.gestures.detectVerticalDragGestures\nimport androidx.compose.ui.input.pointer.pointerInput"
        )
        old_header = """Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Chip(AppPrefs.tr("‹ Biblioteca", "‹ Library"), onClick = onClose)"""
        new_header = """Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragDown > 100f) onClose()
                        dragDown = 0f
                    },
                    onDragCancel = { dragDown = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        if (dragAmount > 0f) dragDown += dragAmount
                    }
                )
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Chip(AppPrefs.tr("‹ Biblioteca", "‹ Library"), onClick = onClose)"""
        if old_header in ps:
            ps = ps.replace(old_header, new_header)
        open("PlayerScreen.kt", "w").write(ps)

    ps = open("PlayerScreen.kt").read()
    ps = ps.replace('Chip("‹ Biblioteca", onClick = onClose)', 'Chip(AppPrefs.tr("‹ Biblioteca", "‹ Library"), onClick = onClose)')
    ps = ps.replace('Label("reproduciendo")', 'Label(AppPrefs.tr("reproduciendo", "now playing"))')
    ps = ps.replace('val names = listOf("Cola", "Letra", "EQ", "Temporizador")', 'val names = listOf(AppPrefs.tr("Cola", "Queue"), AppPrefs.tr("Letra", "Lyrics"), "EQ", AppPrefs.tr("Temporizador", "Sleep Timer"))')
    ps = ps.replace('s?.title ?: "Nada en reproducción"', 's?.title ?: AppPrefs.tr("Nada en reproducción", "Nothing playing")')
    ps = ps.replace('(s?.artist ?: "Elige una canción").uppercase()', '(s?.artist ?: AppPrefs.tr("Elige una canción", "Choose a song")).uppercase()')
    open("PlayerScreen.kt", "w").write(ps)

# 8. Panels.kt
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

# 9. Media.kt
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

    // 1. Revisar si ya la descargamos antes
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