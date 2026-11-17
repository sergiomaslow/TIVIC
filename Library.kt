package mx.carrusel.sonoro

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val folder: String,
    val uri: Uri,
)

data class Playlist(val name: String, val ids: List<Long>)

/** Datos que la app guarda en el teléfono: carpetas, playlists, metadatos editados y ecualizador. */
object Store {
    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("carrusel", Context.MODE_PRIVATE)

    // ---- Carpetas excluidas del escaneo ----
    fun excluded(ctx: Context): Set<String> =
        prefs(ctx).getStringSet("excluded", emptySet()) ?: emptySet()

    fun setExcluded(ctx: Context, set: Set<String>) {
        prefs(ctx).edit().putStringSet("excluded", HashSet(set)).apply()
    }

    // ---- Playlists ----
    fun playlists(ctx: Context): List<Playlist> {
        val out = ArrayList<Playlist>()
        try {
            val arr = JSONArray(prefs(ctx).getString("playlists", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val ids = o.getJSONArray("ids")
                out.add(Playlist(o.getString("name"), List(ids.length()) { ids.getLong(it) }))
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun savePlaylists(ctx: Context, list: List<Playlist>) {
        val arr = JSONArray()
        for (p in list) {
            val o = JSONObject()
            o.put("name", p.name)
            val ids = JSONArray()
            for (id in p.ids) ids.put(id)
            o.put("ids", ids)
            arr.put(o)
        }
        prefs(ctx).edit().putString("playlists", arr.toString()).apply()
    }

    // ---- Metadatos editados (se guardan dentro de la app, no en el archivo) ----
    fun metaOverrides(ctx: Context): Map<Long, Triple<String, String, String>> {
        val out = HashMap<Long, Triple<String, String, String>>()
        try {
            val o = JSONObject(prefs(ctx).getString("meta", "{}"))
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = o.getJSONObject(k)
                out[k.toLong()] = Triple(v.getString("t"), v.getString("a"), v.getString("b"))
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun setMeta(ctx: Context, id: Long, title: String, artist: String, album: String) {
        val o = try {
            JSONObject(prefs(ctx).getString("meta", "{}"))
        } catch (_: Exception) {
            JSONObject()
        }
        val v = JSONObject()
        v.put("t", title)
        v.put("a", artist)
        v.put("b", album)
        o.put(id.toString(), v)
        prefs(ctx).edit().putString("meta", o.toString()).apply()
    }

    fun clearMeta(ctx: Context, id: Long) {
        val o = try {
            JSONObject(prefs(ctx).getString("meta", "{}"))
        } catch (_: Exception) {
            JSONObject()
        }
        o.remove(id.toString())
        prefs(ctx).edit().putString("meta", o.toString()).apply()
    }

    // ---- Ecualizador ----
    fun eqEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean("eq_on", false)

    fun eqLevels(ctx: Context): List<Int> =
        (prefs(ctx).getString("eq_levels", "") ?: "")
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }

    fun saveEq(ctx: Context, on: Boolean, levels: List<Int>) {
        prefs(ctx).edit()
            .putBoolean("eq_on", on)
            .putString("eq_levels", levels.joinToString(","))
            .apply()
    }
}

/** Lista de canciones del teléfono, leída del almacén de medios de Android y carpetas locales. */
object Library {
    @Volatile
    var songs: List<Song> = emptyList()
        private set

    /** Todas las carpetas con música (incluidas las excluidas) y cuántas canciones tienen. */
    @Volatile
    var folders: List<Pair<String, Int>> = emptyList()
        private set

    fun byId(id: Long): Song? = songs.firstOrNull { it.id == id }

    fun scan(ctx: Context): List<Song> {
        val app = ctx.applicationContext
        val excluded = Store.excluded(app)
        val meta = Store.metaOverrides(app)
        val q29 = Build.VERSION.SDK_INT >= 29
        val pathCol = if (q29) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA
        val collection = if (q29) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            pathCol,
        )

        val found = ArrayList<Song>()
        val counts = LinkedHashMap<String, Int>()

        try {
            app.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Audio.Media.TITLE} COLLATE LOCALIZED ASC",
            )?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val iPath = c.getColumnIndexOrThrow(pathCol)

                while (c.moveToNext()) {
                    val dur = c.getLong(iDur)
                    if (dur in 1..4999) continue // Ignora sonidos cortos de notificación

                    val id = c.getLong(iId)
                    val raw = c.getString(iPath) ?: ""
                    val folderRaw = if (q29) raw.trimEnd('/') else (File(raw).parent ?: "")
                    val folder = if (folderRaw.isEmpty()) "Sin carpeta" else folderRaw
                    counts[folder] = (counts[folder] ?: 0) + 1
                    if (folder in excluded) continue

                    var title = clean(c.getString(iTitle), "Sin título")
                    var artist = clean(c.getString(iArtist), "Artista desconocido")
                    var album = clean(c.getString(iAlbum), "Álbum desconocido")
                    val o = meta[id]
                    if (o != null) {
                        title = o.first
                        artist = o.second
                        album = o.third
                    }
                    found.add(
                        Song(
                            id = id,
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = dur,
                            folder = folder,
                            uri = ContentUris.withAppendedId(collection, id),
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }

        // Respaldo: si MediaStore devuelve vacío, busca archivos de audio directamente en el teléfono
        if (found.isEmpty()) {
            scanDirectFiles(app, excluded, meta, found, counts)
        }

        songs = found
        folders = counts.entries.map { it.key to it.value }.sortedBy { it.first.lowercase() }
        return found
    }

    private fun scanDirectFiles(
        app: Context,
        excluded: Set<String>,
        meta: Map<Long, Triple<String, String, String>>,
        found: ArrayList<Song>,
        counts: LinkedHashMap<String, Int>,
    ) {
        val exts = setOf("mp3", "m4a", "flac", "wav", "ogg", "aac", "opus")
        val root = Environment.getExternalStorageDirectory()
        val pathsToIndex = ArrayList<String>()

        fun walk(dir: File, depth: Int) {
            if (depth > 5 || !dir.exists() || !dir.canRead()) return
            val name = dir.name
            if (name.startsWith(".") || name == "Android") return
            val files = dir.listFiles() ?: return
            for (f in files) {
                if (f.isDirectory) {
                    walk(f, depth + 1)
                } else if (f.isFile && f.extension.lowercase() in exts && f.length() > 30_000) {
                    pathsToIndex.add(f.absolutePath)
                    val folder = f.parentFile?.name ?: "Música"
                    counts[folder] = (counts[folder] ?: 0) + 1
                    if (folder in excluded) continue

                    val id = f.absolutePath.hashCode().toLong()
                    var title = f.nameWithoutExtension
                    var artist = "Artista desconocido"
                    var album = folder
                    var dur = 0L

                    try {
                        val mmr = MediaMetadataRetriever()
                        mmr.setDataSource(f.absolutePath)
                        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.let {
                            if (it.isNotBlank()) title = it.trim()
                        }
                        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.let {
                            if (it.isNotBlank()) artist = it.trim()
                        }
                        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.let {
                            if (it.isNotBlank()) album = it.trim()
                        }
                        val o = meta[id]
if (o != null) {
title = o.first
artist = o.second
album = o.third
}
found.add(
Song(
id = id,
title = title,
artist = artist,
album = album,
durationMs = dur,
folder = folder,
uri = Uri.fromFile(f),
)
)
}
}
}
try {
walk(root, 0)
if (pathsToIndex.isNotEmpty()) {
MediaScannerConnection.scanFile(app, pathsToIndex.toTypedArray(), null, null)
}
} catch (_: Exception) {
}
}
    }
