import glob, re, os

os.chdir("app/src/main/java/mx/carrusel/sonoro")

# 1. Renombrar el paquete
for p in glob.glob("*.kt"):
    s = open(p).read()
    s = re.sub(r"carrusel sonoro", "TIVIC", s, flags=re.I)
    open(p, "w").write(s)

# 2. Inyectar imports en Screens.kt (A la fuerza)
if os.path.exists("Screens.kt"):
    ss = open("Screens.kt").read()
    if "import androidx.compose.material.icons.filled.Pause" not in ss:
        ss = ss.replace("package mx.carrusel.sonoro", "package mx.carrusel.sonoro\nimport androidx.compose.material.icons.filled.Pause\nimport androidx.compose.material.icons.filled.SkipNext")
    open("Screens.kt", "w").write(ss)

# 3. REPARAR PlayerScreen.kt COMPLETO (Sobrescribir el bloque de las pestañas)
if os.path.exists("PlayerScreen.kt"):
    ps = open("PlayerScreen.kt").read()
    
    # Asegurar imports
    if "import androidx.compose.material.icons.filled.Lyrics" not in ps:
        ps = ps.replace("package mx.carrusel.sonoro", "package mx.carrusel.sonoro\nimport androidx.compose.material.icons.filled.Lyrics\nimport androidx.compose.material.icons.filled.Tune\nimport androidx.compose.material.icons.filled.Timer\nimport androidx.compose.material.icons.filled.FormatListBulleted")
    
    # Quitar cualquier bloque de "val tabs" o "forEach" anterior que esté roto
    ps = re.sub(r"val tabs = listOf\(.*?\)\n\s*tabs\.forEach \{.*?\n\s*\}\n", "", ps, flags=re.S)
    
    # Insertar un bloque de pestañas NUEVO Y LIMPIO justo antes del último Spacer o llave de cierre
    # Buscamos el final de la Row de botones de control para meter las pestañas ahí.
    new_tabs = """
            Spacer(Modifier.height(32.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                // Botón Cola
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { panel = if (panel == 1) 0 else 1 }) {
                    Box(Modifier.size(28.dp).background(if (panel == 1) Palette.Accent.copy(alpha = 0.2f) else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.FormatListBulleted, contentDescription = "Cola", tint = if (panel == 1) Palette.Accent else Palette.Muted, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("COLA", style = TextStyle(color = if (panel == 1) Palette.Accent else Palette.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold))
                }
                // Botón Letra
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { panel = if (panel == 2) 0 else 2 }) {
                    Box(Modifier.size(28.dp).background(if (panel == 2) Palette.Accent.copy(alpha = 0.2f) else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Lyrics, contentDescription = "Letra", tint = if (panel == 2) Palette.Accent else Palette.Muted, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("LETRA", style = TextStyle(color = if (panel == 2) Palette.Accent else Palette.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold))
                }
                // Botón EQ
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { panel = if (panel == 3) 0 else 3 }) {
                    Box(Modifier.size(28.dp).background(if (panel == 3) Palette.Accent.copy(alpha = 0.2f) else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Tune, contentDescription = "EQ", tint = if (panel == 3) Palette.Accent else Palette.Muted, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("EQ", style = TextStyle(color = if (panel == 3) Palette.Accent else Palette.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold))
                }
                // Botón Temporizador
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { panel = if (panel == 4) 0 else 4 }) {
                    Box(Modifier.size(28.dp).background(if (panel == 4) Palette.Accent.copy(alpha = 0.2f) else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Timer, contentDescription = "Temporizador", tint = if (panel == 4) Palette.Accent else Palette.Muted, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("TEMPORIZADOR", style = TextStyle(color = if (panel == 4) Palette.Accent else Palette.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold))
                }
            }
            Spacer(Modifier.height(16.dp))
"""

    # Insertamos este bloque antes del último cierre de la columna
    # Buscamos el cierre de los controles inferiores
    target_insert = """            Spacer(Modifier.height(32.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                val tabs = listOf("""
    if target_insert in ps:
        # Si encuentra el bloque roto, lo reemplaza entero por el nuevo
        ps = re.sub(r"Spacer\(Modifier\.height\(32\.dp\)\).*?Spacer\(Modifier\.height\(16\.dp\)\)", new_tabs, ps, flags=re.S)
    else:
        # Si no encuentra el bloque roto, se lo inyecta antes del último cierre
        ps = ps.replace("Spacer(Modifier.height(16.dp))\n        }\n    }\n}", "Spacer(Modifier.height(16.dp))\n" + new_tabs + "\n        }\n    }\n}")

    open("PlayerScreen.kt", "w").write(ps)

# 4. Ajustes al CoverFlow
if os.path.exists("CoverFlow.kt"):
    s = open("CoverFlow.kt").read()
    s = s.replace("floor(p).toInt() - 4", "floor(p).toInt() - 10").replace("ceil(p).toInt() + 4", "ceil(p).toInt() + 10")
    s = s.replace("d * 0.78f", "d * 0.85f").replace("0.78f + (a - 1f) * 0.20f", "0.85f + (a - 1f) * 0.28f")
    s = s.replace("(a - 3f).coerceIn(0f, 1f)", "(a - 8.5f).coerceIn(0f, 1f)").replace("0.01f", "0.15f")
    s = s.replace("val song = items[i]", "val song = items[i]\n                androidx.compose.runtime.key(song.id) {")
    s = s.replace("// Encabezado", "}\n\n            // Encabezado")
    open("CoverFlow.kt", "w").write(s)

# 5. Controller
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

# 6. Media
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
