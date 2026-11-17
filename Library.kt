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

data class Song(val id: Long, val title: String, val artist: String, val album: String, val durationMs: Long, val folder: String, val uri: Uri)
data class Playlist(val name: String, val ids: List<Long>)

object Store {
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("carrusel", Context.MODE_PRIVATE)
    fun excluded(ctx: Context): Set<String> = prefs(ctx).getStringSet("excluded", emptySet()) ?: emptySet()
    fun setExcluded(ctx: Context, set: Set<String>) { prefs(ctx).edit().putStringSet("excluded", HashSet(set)).apply() }

    fun playlists(ctx: Context): List<Playlist> {
        val out = ArrayList<Playlist>()
        try {
            val arr = JSONArray(prefs(ctx).getString("playlists", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val ids = o.getJSONArray("ids")
                out.add(Playlist(o.getString("name"), List(ids.length()) { ids.getLong(it) }))
            }
        } catch (_: Exception) {}
        return out
    }

    fun savePlaylists(ctx: Context, list: List<Playlist>) {
        val arr = JSONArray()
        for (p in list) {
            val o = JSONObject().put("name", p.name)
            val ids = JSONArray()
            for (id in p.ids) ids.put(id)
            arr.put(o.put("ids", ids))
        }
        prefs(ctx).edit().putString("playlists", arr.toString()).apply()
    }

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
        } catch (_: Exception) {}
        return out
    }

    fun setMeta(ctx: Context, id: Long, title: String, artist: String, album: String) {
        val o = try { JSONObject(prefs(ctx).getString("meta", "{}")) } catch (_: Exception) { JSONObject() }
        o.put(id.toString(), JSONObject().put("t", title).put("a", artist).put("b", album))
        prefs(ctx).edit().putString("meta", o.toString()).apply()
    }

    fun clearMeta(ctx: Context, id: Long) {
        val o = try { JSONObject(prefs(ctx).getString("meta", "{}")) } catch (_: Exception) { JSONObject() }
        o.remove(id.toString())
        prefs(ctx).edit().putString("meta", o.toString()).apply()
    }

    fun eqEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean("eq_on", false)
    fun eqLevels(ctx: Context): List<Int> = (prefs(ctx).getString("eq_levels", "") ?: "").split(",").mapNotNull { it.trim().toIntOrNull() }
    fun saveEq(ctx: Context, on: Boolean, levels: List<Int>) { prefs(ctx).edit().putBoolean("eq_on", on).putString("eq_levels", levels.joinToString(",")).apply() }
}
object Library {
    @Volatile var songs: List<Song> = emptyList()
        private set
    @Volatile var folders: List<Pair<String, Int>> = emptyList()
        private set

    fun byId(id: Long): Song? = songs.firstOrNull { it.id == id }
    private fun clean(value: String?, fallback: String): String = value?.trim()?.takeIf { it.isNotEmpty() && it != "<unknown>" } ?: fallback

    fun loadCache(ctx: Context): List<Song> {
        if (songs.isNotEmpty()) return songs
        try {
            val raw = ctx.applicationContext.getSharedPreferences("carrusel", Context.MODE_PRIVATE).getString("song_cache", null) ?: return emptyList()
            val arr = JSONArray(raw)
            val list = ArrayList<Song>(arr.length())
            val counts = LinkedHashMap<String, Int>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val folder = o.getString("f")
                counts[folder] = (counts[folder] ?: 0) + 1
                list.add(Song(o.getLong("id"), o.getString("t"), o.getString("a"), o.getString("b"), o.getLong("d"), folder, Uri.parse(o.getString("u"))))
            }
            if (list.isNotEmpty()) {
                songs = list
                folders = counts.entries.map { it.key to it.value }.sortedBy { it.first.lowercase() }
            }
        } catch (_: Exception) {}
        return songs
    }

    private fun saveCache(ctx: Context, list: List<Song>) {
        try {
            val arr = JSONArray()
            for (s in list) {
                arr.put(JSONObject().put("id", s.id).put("t", s.title).put("a", s.artist).put("b", s.album).put("d", s.durationMs).put("f", s.folder).put("u", s.uri.toString()))
            }
            ctx.applicationContext.getSharedPreferences("carrusel", Context.MODE_PRIVATE).edit().putString("song_cache", arr.toString()).apply()
        } catch (_: Exception) {}
    }

    fun scan(ctx: Context): List<Song> {
        val app = ctx.applicationContext
        val cachedByUri = loadCache(app).associateBy { it.uri.toString() }
        val excluded = Store.excluded(app)
        val meta = Store.metaOverrides(app)
        val q29 = Build.VERSION.SDK_INT >= 29
        val pathCol = if (q29) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA
        val collection = if (q29) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL) else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, pathCol)
        val found = ArrayList<Song>()
        val counts = LinkedHashMap<String, Int>()

        try {
            app.contentResolver.query(collection, projection, null, null, "${MediaStore.Audio.Media.TITLE} COLLATE LOCALIZED ASC")?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val iPath = c.getColumnIndexOrThrow(pathCol)
                while (c.moveToNext()) {
                    val dur = c.getLong(iDur)
                    if (dur in 1..4999) continue
                    val id = c.getLong(iId)
                    val raw = c.getString(iPath) ?: ""
                    val folder = (if (q29) raw.trimEnd('/') else (File(raw).parent ?: "")).ifEmpty { "Sin carpeta" }
                    counts[folder] = (counts[folder] ?: 0) + 1
                    if (folder in excluded) continue
                    val o = meta[id]
                    found.add(Song(id, o?.first ?: clean(c.getString(iTitle), "Sin título"), o?.second ?: clean(c.getString(iArtist), "Artista desconocido"), o?.third ?: clean(c.getString(iAlbum), "Álbum desconocido"), dur, folder, ContentUris.withAppendedId(collection, id)))
                }
            }
        } catch (_: Exception) {}

        val exts = setOf("mp3", "m4a", "flac", "wav", "ogg", "aac", "opus")
        val seenTitles = found.map { it.title.lowercase() }.toHashSet()
        val seenPaths = HashSet<String>()
        val newPaths = ArrayList<String>()

        fun walk(d: File, depth: Int) {
            if (depth > 5 || !d.exists() || !d.canRead() || d.name == "Android") return
            d.listFiles()?.forEach { f ->
                if (f.isDirectory) walk(f, depth + 1)
                else if (f.isFile && f.extension.lowercase() in exts && f.length() > 30_000 && seenPaths.add(f.absolutePath)) {
                    val uri = Uri.fromFile(f)
                    val folder = f.parentFile?.name?.removePrefix(".") ?: "Música"
                    val prev = cachedByUri[uri.toString()]
                    var title = prev?.title ?: f.nameWithoutExtension
                    var artist = prev?.artist ?: "Artista desconocido"
                    var album = prev?.album ?: folder
                    var dur = prev?.durationMs ?: 0L
                    if (prev == null) {
                        newPaths.add(f.absolutePath)
                        try {
                            val mmr = MediaMetadataRetriever()
                            mmr.setDataSource(f.absolutePath)
                            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it.trim() }
                            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it.trim() }
                            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let { album = it.trim() }
                            dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                            mmr.release()
                        } catch (_: Exception) {}
                    }
                    if (seenTitles.add(title.lowercase())) {
                        counts[folder] = (counts[folder] ?: 0) + 1
                        if (folder !in excluded) {
                            val id = f.absolutePath.hashCode().toLong()
                            val o = meta[id]
                            found.add(Song(id, o?.first ?: title, o?.second ?: artist, o?.third ?: album, dur, folder, uri))
                        }
                    }
                }
            }
        }

        try {
            walk(Environment.getExternalStorageDirectory(), 0)
            if (newPaths.isNotEmpty()) MediaScannerConnection.scanFile(app, newPaths.toTypedArray(), null, null)
        } catch (_: Exception) {}

        songs = found
        folders = counts.entries.map { it.key to it.value }.sortedBy { it.first.lowercase() }
        saveCache(app, found)
        return found
    }
}
